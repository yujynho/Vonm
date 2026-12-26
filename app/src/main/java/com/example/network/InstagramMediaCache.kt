package com.example.network

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.ui.components.OkHttpMediaDataSource
import java.io.File
import java.util.Locale

/**
 * Shared media caching & request-optimization helpers for the Instagram client.
 *
 * - Dedicated 200 MB LRU [SimpleCache] (`instagram_exo_cache`) so video/story loops,
 *   replays, and re-opens never re-download bytes already fetched.
 * - Balanced [DefaultLoadControl] (12s / 16 MB max ahead instead of ExoPlayer's 50s default)
 *   to preserve smooth max-quality playback without wasting data on skipped clips.
 * - Stable CDN cache keys that strip rotating Instagram signature query params (`oh`, `oe`, `_nc_*`)
 *   while keeping resolution/segment identifiers (`stp`, `ig_cache_key`, `efg`, `bytestart`, `byteend`).
 */
@OptIn(UnstableApi::class)
object InstagramMediaCache {
    private const val VIDEO_CACHE_DIR = "instagram_exo_cache"
    private const val VIDEO_CACHE_MAX_BYTES = 200L * 1024L * 1024L
    private const val VIDEO_TARGET_BUFFER_BYTES = 16 * 1024 * 1024

    private val VOLATILE_CDN_PARAMS = setOf(
        "oh",
        "oe",
        "_nc_ohc",
        "_nc_ht",
        "_nc_gid",
        "_nc_sid",
        "_nc_zt",
        "_nc_oc",
        "_nc_cat",
        "_nc_ad",
        "_nc_cid",
        "_nc_tp",
        "_nc_vs",
        "ccb",
        "ecb",
        "edm",
        "vs",
        "nc_ht",
        "nc_ohc",
        "nc_cat",
        "nc_sid",
        "dl"
    )

    @Volatile
    private var videoCache: SimpleCache? = null

    @Synchronized
    fun getVideoCache(context: Context): SimpleCache? {
        videoCache?.let { return it }
        return runCatching {
            val appCtx = context.applicationContext
            val dir = File(appCtx.cacheDir, VIDEO_CACHE_DIR)
            if (!dir.exists()) dir.mkdirs()
            val evictor = LeastRecentlyUsedCacheEvictor(VIDEO_CACHE_MAX_BYTES)
            val dbProvider = StandaloneDatabaseProvider(appCtx)
            SimpleCache(dir, evictor, dbProvider).also { videoCache = it }
        }.getOrNull()
    }

    @Synchronized
    fun clearVideoCache(context: Context) {
        runCatching {
            videoCache?.release()
        }
        videoCache = null
        runCatching {
            val dir = File(context.applicationContext.cacheDir, VIDEO_CACHE_DIR)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    fun createVideoLoadControl(): DefaultLoadControl {
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 4_000,
                /* maxBufferMs = */ 12_000,
                /* bufferForPlaybackMs = */ 1_000,
                /* bufferForPlaybackAfterRebufferMs = */ 2_000
            )
            .setTargetBufferBytes(VIDEO_TARGET_BUFFER_BYTES)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
    }

    fun createCachedHttpDataSourceFactory(
        context: Context,
        userAgent: String
    ): DataSource.Factory {
        val upstream = OkHttpMediaDataSource.Factory(NetworkClient.mediaHttpClient)
            .setUserAgent(userAgent.ifBlank { InstagramSession.DEFAULT_WEB_USER_AGENT })
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "${InstagramClient.BASE_URL}/",
                    "Origin" to InstagramClient.BASE_URL
                )
            )
        val cache = getVideoCache(context) ?: return upstream
        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory(CacheKeyFactory { dataSpec ->
                val uri = dataSpec.uri
                val base = stableVideoCacheKey(uri.toString())
                if (dataSpec.position > 0L || dataSpec.length != androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                    // Range requests are handled natively by SimpleCache per resource key;
                    // keep the canonical resource key so byte spans coalesce smoothly.
                    base
                } else {
                    base
                }
            })
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun stableVideoCacheKey(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return runCatching {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            val path = uri.encodedPath.orEmpty()
            if (host.isBlank() || path.isBlank()) return@runCatching trimmed
            if (!isInstagramCdnHost(host)) return@runCatching trimmed
            val kept = ArrayList<String>(4)
            for (name in listOf("efg", "bytestart", "byteend")) {
                val value = uri.getQueryParameter(name)?.takeIf { it.isNotBlank() }
                if (value != null) kept.add("$name=$value")
            }
            val sb = StringBuilder("igv://").append(host).append(path)
            if (kept.isNotEmpty()) {
                sb.append('?').append(kept.joinToString("&"))
            }
            sb.toString()
        }.getOrDefault(trimmed)
    }

    fun stableImageCacheKey(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return runCatching {
            val uri = Uri.parse(trimmed)
            val host = uri.host?.lowercase(Locale.US).orEmpty()
            val path = uri.encodedPath.orEmpty()
            if (host.isBlank() || path.isBlank()) return@runCatching trimmed
            if (!isInstagramCdnHost(host)) return@runCatching trimmed
            val kept = ArrayList<String>(4)
            val names = uri.queryParameterNames.orEmpty().sorted()
            for (name in names) {
                val lower = name.lowercase(Locale.US)
                if (lower in VOLATILE_CDN_PARAMS || lower.startsWith("_nc_")) continue
                val value = uri.getQueryParameter(name)?.takeIf { it.isNotBlank() } ?: continue
                kept.add("$name=$value")
            }
            val sb = StringBuilder("igi://").append(path)
            if (kept.isNotEmpty()) {
                sb.append('?').append(kept.joinToString("&"))
            }
            sb.toString()
        }.getOrDefault(trimmed)
    }

    fun buildImageRequest(
        context: Context,
        url: String,
        sizePx: Int? = null,
        crossfadeMs: Int = 160
    ): ImageRequest {
        val stableKey = stableImageCacheKey(url)
        val memKey = if (sizePx != null && sizePx > 0) "${stableKey}#sz=$sizePx" else stableKey
        return ImageRequest.Builder(context)
            .data(url)
            .apply {
                if (stableKey.isNotBlank()) {
                    diskCacheKey(stableKey)
                    memoryCacheKey(memKey)
                }
                if (sizePx != null && sizePx > 0) {
                    size(sizePx)
                }
                if (crossfadeMs > 0) {
                    crossfade(crossfadeMs)
                }
            }
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    private fun isInstagramCdnHost(hostLower: String): Boolean {
        return hostLower.contains("cdninstagram.com") ||
            hostLower.contains("fbcdn.net") ||
            hostLower.contains("instagram.com")
    }
}
