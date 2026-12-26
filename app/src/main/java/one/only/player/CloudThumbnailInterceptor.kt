package one.only.player

import android.net.Uri
import coil3.disk.DiskCache
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.request.ImageResult
import coil3.toAndroidUri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import one.only.player.feature.player.ui.ChapterThumbnailPositionMsExtra

internal class CloudThumbnailInterceptor(
    private val memoryCache: MemoryCache,
    private val diskCache: DiskCache,
    private val thumbnailStrategy: () -> ThumbnailStrategy,
    private val ioDispatcher: CoroutineDispatcher,
    private val scheduler: CloudThumbnailScheduler,
) : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val uri = when (val data = request.data) {
            is Uri -> data
            is coil3.Uri -> data.toAndroidUri()
            is String -> Uri.parse(data)
            else -> null
        }
        if (uri?.scheme != "content" || uri.authority != "${request.context.packageName}.documents") {
            return chain.proceed()
        }

        // 先查内存缓存，滚动命中直接返回内存结果，省去切 IO 线程打开磁盘快照。
        if (request.memoryCachePolicy.readEnabled) {
            val memoryKey = request.memoryCacheKey ?: uri.toString()
            if (memoryCache[MemoryCache.Key(memoryKey)] != null) {
                return chain.proceed()
            }
        }

        return withContext(ioDispatcher) {
            val strategy = request.extras[ChapterThumbnailPositionMsExtra]
                ?.let(ThumbnailStrategy::FrameAtTime)
                ?: thumbnailStrategy()
            val cacheKey = videoThumbnailDiskCacheKey(
                sourceCacheKey = request.diskCacheKey ?: uri.toString(),
                strategy = strategy,
                isCloudDocument = true,
            )
            // 缓存命中时直接加载内存图片，连接服务器与占用远程取图名额都可以省去。
            if (request.diskCachePolicy.readEnabled) {
                diskCache.openSnapshot(cacheKey)?.use { snapshot ->
                    return@withContext chain.withRequest(
                        request.newBuilder()
                            .data(snapshot.data)
                            .memoryCacheKey(request.memoryCacheKey ?: uri.toString())
                            .build(),
                    ).proceed()
                }
            }

            val serverKey = "${uri.lastPathSegment?.substringBefore('|')}#${uri.getQueryParameter("remoteKey").orEmpty()}"
            scheduler.load(serverKey) { chain.proceed() }
        }
    }
}
