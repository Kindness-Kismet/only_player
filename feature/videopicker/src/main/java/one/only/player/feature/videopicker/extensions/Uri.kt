package one.only.player.feature.videopicker.extensions

import android.net.Uri

internal fun Uri.withRemoteThumbnailCacheIdentity(cacheIdentity: String): Uri = buildUpon()
    .appendQueryParameter("remoteKey", cacheIdentity)
    .build()
