package one.only.player.feature.player.service.subtitle

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import one.only.player.core.common.Logger
import one.only.player.core.common.extensions.getFilenameFromUri
import one.only.player.core.common.extensions.getLocalSubtitles
import one.only.player.core.common.extensions.getPath
import one.only.player.core.common.extensions.matchesSubtitleBase
import one.only.player.core.common.extensions.toCanonicalLocalPath
import one.only.player.core.data.remote.FtpClient
import one.only.player.core.data.remote.SmbClient
import one.only.player.core.data.remote.WebDavClient
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.SubtitleDirectoryRepository
import one.only.player.core.model.RemoteFile
import one.only.player.core.model.RemoteServer
import one.only.player.core.model.ServerProtocol
import one.only.player.core.model.StoragePath
import one.only.player.core.ui.extensions.labelResource
import one.only.player.feature.player.extensions.getSubtitleMime
import one.only.player.feature.player.extensions.uriToSubtitleConfiguration
import one.only.player.feature.player.subtitle.OnlineSubtitleRepository

internal class ExternalSubtitleLoader(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    private val webDavClient: WebDavClient,
    private val smbClient: SmbClient,
    private val ftpClient: FtpClient,
    private val onlineSubtitleRepository: OnlineSubtitleRepository,
    private val subtitleDirectoryRepository: SubtitleDirectoryRepository,
    private val ioDispatcher: CoroutineDispatcher,
) {

    fun isDirectSubtitleUri(uri: Uri): Boolean = uri.scheme in DIRECT_SUBTITLE_URI_SCHEMES

    suspend fun buildConfiguration(
        uri: Uri,
        subtitleEncoding: String,
    ): MediaItem.SubtitleConfiguration = withContext(ioDispatcher) {
        if (isDirectSubtitleUri(uri)) return@withContext buildDirectSubtitleConfiguration(uri)
        val resolvedUri = onlineSubtitleRepository.resolveSubtitle(uri)
        if (resolvedUri.scheme == "file" || resolvedUri.scheme == "content") {
            val input = context.contentResolver.openInputStream(resolvedUri)
                ?: throw IOException("Unable to read external subtitle")
            input.close()
        }
        val metadata = onlineSubtitleRepository.getMetadata(resolvedUri)
        val label = metadata?.let {
            listOfNotNull(it.title, it.sourceName ?: it.provider?.let { provider -> context.getString(provider.labelResource) })
                .joinToString(" · ")
        }
        context.uriToSubtitleConfiguration(
            uri = resolvedUri,
            subtitleEncoding = subtitleEncoding,
            displayName = label,
            language = metadata?.languageCode?.takeIf { it.isNotEmpty() },
        )
    }

    suspend fun buildConfigurations(
        mediaId: String,
        requestHeaders: Map<String, String>,
        playbackStateUri: String,
        playbackStateCandidates: List<String>,
        subtitleEncoding: String,
    ): List<MediaItem.SubtitleConfiguration> {
        val uri = mediaId.toUri()
        val video = mediaRepository.getVideoByUri(uri = playbackStateUri)
        val videoState = mediaRepository.getVideoState(
            uris = playbackStateCandidates,
        )
        val dbExternalSubs = videoState?.externalSubs ?: emptyList()
        val localSubs = (video?.path ?: context.getPath(uri))?.let {
            File(it).getLocalSubtitles(
                context = context,
                excludeSubsList = dbExternalSubs,
            )
        } ?: emptyList()
        val remoteSubs = buildRemoteSubtitleUris(
            videoUri = uri,
            requestHeaders = requestHeaders,
            excludeSubsList = dbExternalSubs,
        )

        val directorySubs = try {
            subtitleDirectoryRepository.findMatchingSubtitles(video?.nameWithExtension ?: context.getFilenameFromUri(uri))
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            emptyList()
        }
        val allExternalSubs = (dbExternalSubs + localSubs + remoteSubs + directorySubs).distinctBy { subtitle ->
            subtitle.toCanonicalLocalPath(context)?.let { path ->
                if (path.startsWith("/storage/", ignoreCase = true)) StoragePath.of(path) else path
            } ?: subtitle.toString()
        }
        if (allExternalSubs.isEmpty()) return emptyList()

        return buildConfigurations(allExternalSubs, subtitleEncoding)
    }

    suspend fun buildConfigurations(
        subtitleUris: List<Uri>,
        subtitleEncoding: String,
    ): List<MediaItem.SubtitleConfiguration> {
        if (subtitleUris.isEmpty()) return emptyList()
        if (subtitleUris.size == 1) {
            return listOfNotNull(buildConfigurationOrNull(subtitleUris.first(), subtitleEncoding))
        }
        val concurrencyPermits = Semaphore(SUBTITLE_LOAD_CONCURRENCY)
        return coroutineScope {
            subtitleUris.map { subtitleUri ->
                async(ioDispatcher) {
                    concurrencyPermits.withPermit {
                        buildConfigurationOrNull(subtitleUri, subtitleEncoding)
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    private suspend fun buildConfigurationOrNull(
        subtitleUri: Uri,
        subtitleEncoding: String,
    ): MediaItem.SubtitleConfiguration? = try {
        buildConfiguration(
            uri = subtitleUri,
            subtitleEncoding = subtitleEncoding,
        )
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Logger.error("ExternalSubtitleLoader", "Failed to load external subtitle", exception)
        null
    }

    fun mergeConfigurations(
        existing: List<MediaItem.SubtitleConfiguration>,
        incoming: List<MediaItem.SubtitleConfiguration>,
    ): List<MediaItem.SubtitleConfiguration> {
        val mergedById = LinkedHashMap<String, MediaItem.SubtitleConfiguration>()
        existing.forEach { subtitleConfiguration ->
            mergedById[subtitleConfiguration.id ?: subtitleConfiguration.uri.toString()] = subtitleConfiguration
        }
        incoming.forEach { subtitleConfiguration ->
            mergedById[subtitleConfiguration.id ?: subtitleConfiguration.uri.toString()] = subtitleConfiguration
        }
        return mergedById.values.toList()
    }

    private suspend fun buildRemoteSubtitleUris(
        videoUri: Uri,
        requestHeaders: Map<String, String>,
        excludeSubsList: List<Uri>,
    ): List<Uri> {
        val fileName = context.getFilenameFromUri(videoUri)
        val videoName = fileName.substringBeforeLast('.', missingDelimiterValue = fileName)
        val excludedUris = excludeSubsList.map(Uri::toString).toSet()
        val subtitleFiles = when (videoUri.scheme) {
            "smb" -> listRemoteSmbDirectory(videoUri, requestHeaders)
            "ftp" -> listRemoteFtpDirectory(videoUri, requestHeaders)
            "http", "https" -> listRemoteWebDavDirectory(videoUri, requestHeaders)
            else -> emptyList()
        }

        return subtitleFiles
            .filter { !it.isDirectory }
            .filter { it.hasSubtitleExtension() }
            .filter { it.name.matchesSubtitleBase(videoName) }
            .map { remoteFile -> buildRemoteSubtitleUri(videoUri, remoteFile) }
            .filter { subtitleUri -> subtitleUri.toString() !in excludedUris }
    }

    private suspend fun listRemoteSmbDirectory(
        videoUri: Uri,
        requestHeaders: Map<String, String>,
    ): List<RemoteFile> {
        val host = videoUri.host ?: return emptyList()
        val shareName = videoUri.pathSegments.firstOrNull() ?: return emptyList()
        val directoryPath = "/${videoUri.pathSegments.dropLast(1).joinToString("/")}/"
        val server = RemoteServer(
            name = host,
            protocol = ServerProtocol.SMB,
            host = host,
            port = videoUri.port.takeIf { it > 0 } ?: 445,
            path = "/$shareName",
            username = requestHeaders["_smb_username"].orEmpty(),
            password = requestHeaders["_smb_password"].orEmpty(),
        )
        return smbClient.listDirectory(server, directoryPath).getOrElse { emptyList() }
    }

    private suspend fun listRemoteWebDavDirectory(
        videoUri: Uri,
        requestHeaders: Map<String, String>,
    ): List<RemoteFile> {
        val host = videoUri.host ?: return emptyList()
        val directoryPath = videoUri.path
            ?.substringBeforeLast('/', missingDelimiterValue = "")
            ?.takeIf { it.isNotBlank() }
            ?.let { "$it/" }
            ?: "/"
        val server = RemoteServer(
            name = host,
            protocol = ServerProtocol.WEBDAV,
            host = host,
            port = videoUri.port.takeIf { it > 0 },
            path = directoryPath,
            username = requestHeaders["_webdav_username"].orEmpty(),
            password = requestHeaders["_webdav_password"].orEmpty(),
        )
        return webDavClient.listDirectory(server, directoryPath).getOrElse { emptyList() }
    }

    private suspend fun listRemoteFtpDirectory(
        videoUri: Uri,
        requestHeaders: Map<String, String>,
    ): List<RemoteFile> {
        val host = videoUri.host ?: return emptyList()
        val directoryPath = videoUri.path
            ?.substringBeforeLast('/', missingDelimiterValue = "")
            ?.takeIf { it.isNotBlank() }
            ?.let { "$it/" }
            ?: "/"
        val server = RemoteServer(
            name = host,
            protocol = ServerProtocol.FTP,
            host = host,
            port = videoUri.port.takeIf { it > 0 },
            path = directoryPath,
            username = requestHeaders["_ftp_username"].orEmpty(),
            password = requestHeaders["_ftp_password"].orEmpty(),
        )
        return ftpClient.listDirectory(server, directoryPath).getOrElse { emptyList() }
    }

    private fun buildRemoteSubtitleUri(
        videoUri: Uri,
        remoteFile: RemoteFile,
    ): Uri = Uri.parse(
        "${videoUri.scheme}://${videoUri.authority}${remoteFile.path}",
    )

    private fun RemoteFile.hasSubtitleExtension(): Boolean {
        val extension = name.substringAfterLast('.', missingDelimiterValue = "")
        if (extension.isBlank()) return false
        return extension.lowercase() in REMOTE_SUBTITLE_EXTENSIONS
    }

    private fun buildDirectSubtitleConfiguration(uri: Uri): MediaItem.SubtitleConfiguration {
        val label = context.getFilenameFromUri(uri)
        return MediaItem.SubtitleConfiguration.Builder(uri).apply {
            setId(uri.toString())
            setMimeType(uri.getSubtitleMime(displayName = label))
            setLabel(label)
        }.build()
    }

    private companion object {
        private const val SUBTITLE_LOAD_CONCURRENCY = 4
        private val DIRECT_SUBTITLE_URI_SCHEMES = setOf("smb", "ftp")
        private val REMOTE_SUBTITLE_EXTENSIONS = setOf(
            "ass",
            "srt",
            "ssa",
            "ttml",
            "vtt",
            "webvtt",
        )
    }
}
