package one.only.player.core.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import one.only.player.core.data.mcp.HttpMcpClientRepository
import one.only.player.core.data.mcp.McpClientRepository
import one.only.player.core.data.repository.AndroidSubtitleFontFileValidator
import one.only.player.core.data.repository.AppUpdateDownloadRepository
import one.only.player.core.data.repository.FavoriteRepository
import one.only.player.core.data.repository.LocalFavoriteRepository
import one.only.player.core.data.repository.LocalMediaRepository
import one.only.player.core.data.repository.LocalPlaybackMarkRepository
import one.only.player.core.data.repository.LocalPlaylistRepository
import one.only.player.core.data.repository.LocalPreferencesRepository
import one.only.player.core.data.repository.LocalRemoteServerRepository
import one.only.player.core.data.repository.LocalSearchHistoryRepository
import one.only.player.core.data.repository.LocalSmartSkipRepository
import one.only.player.core.data.repository.LocalSubtitleDirectoryRepository
import one.only.player.core.data.repository.LocalSubtitleFontRepository
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.data.repository.PlaybackMarkRepository
import one.only.player.core.data.repository.PlaylistRepository
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.data.repository.RemoteServerRepository
import one.only.player.core.data.repository.RemoteSubtitleSearchRepository
import one.only.player.core.data.repository.SearchHistoryRepository
import one.only.player.core.data.repository.SmartSkipRepository
import one.only.player.core.data.repository.SubtitleDirectoryRepository
import one.only.player.core.data.repository.SubtitleFontFileValidator
import one.only.player.core.data.repository.SubtitleFontRepository
import one.only.player.core.data.repository.SubtitleSearchRepository
import one.only.player.core.data.repository.SystemAppUpdateDownloadRepository

@Module
@InstallIn(SingletonComponent::class)
interface DataModule {

    @Binds
    @Singleton
    fun bindsAppUpdateDownloadRepository(
        repository: SystemAppUpdateDownloadRepository,
    ): AppUpdateDownloadRepository

    @Binds
    fun bindsMediaRepository(
        videoRepository: LocalMediaRepository,
    ): MediaRepository

    @Binds
    @Singleton
    fun bindsPreferencesRepository(
        preferencesRepository: LocalPreferencesRepository,
    ): PreferencesRepository

    @Binds
    @Singleton
    fun bindsSearchHistoryRepository(
        searchHistoryRepository: LocalSearchHistoryRepository,
    ): SearchHistoryRepository

    @Binds
    @Singleton
    fun bindsRemoteServerRepository(
        remoteServerRepository: LocalRemoteServerRepository,
    ): RemoteServerRepository

    @Binds
    @Singleton
    fun bindsFavoriteRepository(
        favoriteRepository: LocalFavoriteRepository,
    ): FavoriteRepository

    @Binds
    @Singleton
    fun bindsPlaybackMarkRepository(
        playbackMarkRepository: LocalPlaybackMarkRepository,
    ): PlaybackMarkRepository

    @Binds
    @Singleton
    fun bindsSmartSkipRepository(
        smartSkipRepository: LocalSmartSkipRepository,
    ): SmartSkipRepository

    @Binds
    @Singleton
    fun bindsPlaylistRepository(
        playlistRepository: LocalPlaylistRepository,
    ): PlaylistRepository

    @Binds
    @Singleton
    fun bindsSubtitleFontRepository(
        subtitleFontRepository: LocalSubtitleFontRepository,
    ): SubtitleFontRepository

    @Binds
    @Singleton
    fun bindsSubtitleDirectoryRepository(
        repository: LocalSubtitleDirectoryRepository,
    ): SubtitleDirectoryRepository

    @Binds
    fun bindsSubtitleFontFileValidator(
        subtitleFontFileValidator: AndroidSubtitleFontFileValidator,
    ): SubtitleFontFileValidator

    @Binds
    @Singleton
    fun bindsSubtitleSearchRepository(
        subtitleSearchRepository: RemoteSubtitleSearchRepository,
    ): SubtitleSearchRepository

    @Binds
    @Singleton
    fun bindsMcpClientRepository(
        mcpClientRepository: HttpMcpClientRepository,
    ): McpClientRepository
}
