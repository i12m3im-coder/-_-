package com.dualwork.app.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dualwork.app.core.ProfileManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(120)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) {
        cache.put(key, bmp)
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    fromWorkProfile: Boolean,
    isFrozen: Boolean = false,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cacheKey = "${if (fromWorkProfile) "w" else "p"}:$packageName"
    val iconState = produceState<ImageBitmap?>(initialValue = AppIconCache.get(cacheKey), cacheKey) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) {
            loadAppIconBitmap(context, packageName, fromWorkProfile)
        }
        if (loaded != null) {
            AppIconCache.put(cacheKey, loaded)
            value = loaded
        }
    }

    val colorFilter = if (isFrozen) {
        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
    } else {
        null
    }

    val bmp = iconState.value
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = packageName,
            colorFilter = colorFilter,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .alpha(if (isFrozen) 0.55f else 1f)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun loadAppIconBitmap(
    context: Context,
    packageName: String,
    fromWorkProfile: Boolean
): ImageBitmap? {
    val drawable: Drawable? = runCatching {
        if (fromWorkProfile && !ProfileManager.isWorkProfileOwner(context)) {
            val other = ProfileManager.findOtherProfileHandle(context)
            if (other != null) {
                ProfileManager.launcherApps(context)
                    .getActivityList(packageName, other)
                    .firstOrNull()
                    ?.getBadgedIcon(0)
            } else null
        } else {
            val flags = if (ProfileManager.isWorkProfileOwner(context)) {
                PackageManager.MATCH_UNINSTALLED_PACKAGES
            } else {
                0
            }
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, flags)
            }
            context.packageManager.getApplicationIcon(appInfo)
        }
    }.getOrNull()

    drawable ?: return null
    val dim = 128
    val bitmap = Bitmap.createBitmap(dim, dim, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, dim, dim)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}
