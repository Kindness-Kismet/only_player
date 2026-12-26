package one.only.player.core.datastore.serializer

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import one.only.player.core.model.AppUpdateDownloadState

object AppUpdateDownloadSerializer : Serializer<AppUpdateDownloadState> {
    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue = AppUpdateDownloadState()

    override suspend fun readFrom(input: InputStream): AppUpdateDownloadState = try {
        json.decodeFromString(AppUpdateDownloadState.serializer(), input.readBytes().decodeToString())
    } catch (exception: SerializationException) {
        throw CorruptionException("Cannot read update download state", exception)
    }

    override suspend fun writeTo(t: AppUpdateDownloadState, output: OutputStream) {
        output.write(json.encodeToString(AppUpdateDownloadState.serializer(), t).encodeToByteArray())
    }
}
