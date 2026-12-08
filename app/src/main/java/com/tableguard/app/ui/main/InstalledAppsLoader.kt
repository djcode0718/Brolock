package com.tableguard.app.ui.main

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

/**
 * Loads launchable apps and caches resized 72×72px bitmaps in an LruCache on Dispatchers.IO
 * so the blocked-apps LazyColumn stays locked at 60fps.
 */
class InstalledAppsLoader(
    private val context: Context
) {
    private val packageManager: PackageManager = context.packageManager

    private val iconCache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun loadLaunchableApps(): List<InstalledAppInfo> = withContext(Dispatchers.IO) {
        val selfPackage = context.packageName
        val launcherPackage = resolveDefaultLauncherPackage()
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = packageManager.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>(resolved.size)
        val result = ArrayList<InstalledAppInfo>(resolved.size)

        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (pkg == selfPackage || pkg == SYSTEM_UI_PACKAGE || pkg == launcherPackage) continue
            if (!seen.add(pkg)) continue

            val label = info.loadLabel(packageManager)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() } ?: pkg
            result.add(InstalledAppInfo(packageName = pkg, appName = label))
        }

        result.sortBy { it.appName.lowercase() }
        result
    }

    fun getCachedIcon(packageName: String): Bitmap? = iconCache.get(packageName)

    suspend fun loadIcon(packageName: String): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val drawable = packageManager.getApplicationIcon(packageName)
                val bitmap = drawableToScaledBitmap(drawable, ICON_SIZE_PX)
                iconCache.put(packageName, bitmap)
                bitmap
            } catch (_: Exception) {
                null
            }
        }
    }

    fun resolveAppName(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName
        }
    }

    private fun resolveDefaultLauncherPackage(): String? {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo
            ?.packageName
    }

    private fun drawableToScaledBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) return src
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_SIZE_PX = 72
        private const val MAX_CACHE_KB = 4 * 1024 // 4 MB cap for resized 72x72 icons
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    }
}
