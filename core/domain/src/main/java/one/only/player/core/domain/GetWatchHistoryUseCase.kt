package one.only.player.core.domain

import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import one.only.player.core.data.repository.MediaRepository
import one.only.player.core.model.Video

class GetWatchHistoryUseCase @Inject constructor(
    private val mediaRepository: MediaRepository,
) {

    operator fun invoke(): Flow<List<Video>> = mediaRepository.getWatchHistoryVideosFlow()
}
