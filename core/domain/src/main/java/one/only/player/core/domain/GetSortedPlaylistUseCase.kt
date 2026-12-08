package one.only.player.core.domain

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import one.only.player.core.common.Dispatcher
import one.only.player.core.common.DispatcherType
import one.only.player.core.common.extensions.canonicalPathOrSelf
import one.only.player.core.common.extensions.getPath
import one.only.player.core.data.repository.PreferencesRepository
import one.only.player.core.model.MediaViewMode
import one.only.player.core.model.StoragePath
import one.only.player.core.model.Video

class GetSortedPlaylistUseCase @Inject constructor(
    private val getSortedVideosUseCase: GetSortedVideosUseCase,
    private val preferencesRepository: PreferencesRepository,
    @ApplicationContext private val context: Context,
    @Dispatcher(DispatcherType.IO) private val ioDispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(uri: Uri): List<Video> = withContext(ioDispatcher) {
        val path = context.getPath(uri)?.canonicalPathOrSelf() ?: return@withContext emptyList()
        val parent = File(StoragePath.of(path).value).parent.takeIf {
            preferencesRepository.applicationPreferences.first().mediaViewMode != MediaViewMode.VIDEOS
        }

        getSortedVideosUseCase.invoke(parent).first()
    }
}
