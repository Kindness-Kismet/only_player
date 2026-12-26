package one.only.player.feature.videopicker.composables

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import one.only.player.core.media.extensions.storageRootLabels
import one.only.player.core.model.StoragePath

private data class CachedStorageRootLabels(
    val localeTag: String,
    val cachedAtMs: Long,
    val labels: Map<StoragePath, String>,
)

@Volatile
private var cachedStorageRootLabels: CachedStorageRootLabels? = null
private const val STORAGE_ROOT_LABELS_TTL_MS = 5_000L

// 列表滚动期间会高频查询存储根名称，按短 TTL 与语言缓存，主线程直接读缓存，省去重复的 StorageManager IPC 与 canonicalPath。
internal fun Context.cachedStorageRootLabels(): Map<StoragePath, String> {
    val now = SystemClock.elapsedRealtime()
    val localeTag = Locale.getDefault().toLanguageTag()
    cachedStorageRootLabels?.let { cached ->
        if (cached.localeTag == localeTag && now - cached.cachedAtMs <= STORAGE_ROOT_LABELS_TTL_MS) {
            return cached.labels
        }
    }
    val labels = applicationContext.storageRootLabels()
    cachedStorageRootLabels = CachedStorageRootLabels(
        localeTag = localeTag,
        cachedAtMs = now,
        labels = labels,
    )
    return labels
}

@Composable
internal fun rememberStorageRootLabels(): Map<StoragePath, String> {
    val context = LocalContext.current
    return remember(context) { context.cachedStorageRootLabels() }
}
