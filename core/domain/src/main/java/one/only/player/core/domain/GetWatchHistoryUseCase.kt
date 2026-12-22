package one.only.player.core.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.model.Video

class GetWatchHistoryUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
) {

    // 本地与远程播放历史按上次播放时间合并；远程条目带 remoteInfo
    operator fun invoke(): Flow<List<Video>> = combine(
        mediaRepository.getWatchHistoryVideosFlow(),
        mediaRepository.getRemoteWatchHistoryVideosFlow(),
    ) { localVideos, remoteVideos ->
        (localVideos + remoteVideos).sortedByDescending { it.lastPlayedAt?.time ?: Long.MIN_VALUE }
    }
}
