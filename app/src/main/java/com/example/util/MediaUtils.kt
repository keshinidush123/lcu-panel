package com.example.util

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
)

object MediaUtils {

    private fun clipsDir(context: Context): File {
        val dir = File(context.filesDir, "clips")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun saveBitmapInternal(
        context: Context,
        bitmap: Bitmap,
        prefix: String = "clip",
    ): File = withContext(Dispatchers.IO) {
        val safe = ensureOpaqueSoftwareBitmap(bitmap)
        val file = File(clipsDir(context), "${prefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            safe.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        if (safe !== bitmap) safe.recycle()
        file
    }

    suspend fun saveBytesInternal(
        context: Context,
        bytes: ByteArray,
        extension: String,
        prefix: String = "edge",
    ): File = withContext(Dispatchers.IO) {
        val file = File(clipsDir(context), "${prefix}_${System.currentTimeMillis()}.$extension")
        FileOutputStream(file).use { out -> out.write(bytes) }
        file
    }

    suspend fun copyUriToInternal(
        context: Context,
        uri: Uri,
        prefix: String = "backdrop",
    ): File? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(clipsDir(context), "${prefix}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(file).use { output -> input.copyTo(output) }
            } ?: return@runCatching null
            file
        }.getOrNull()
    }

    suspend fun loadBitmapFromFile(path: String, maxSize: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeFile(path, opts)
            }.getOrNull()
        }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxSize: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            }.getOrNull()
        }

    suspend fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "EdgeFlow_${System.currentTimeMillis()}.png",
    ): Boolean = withContext(Dispatchers.IO) {
        val safe = ensureOpaqueSoftwareBitmap(bitmap)
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        try {
            val nowMs = System.currentTimeMillis()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.WIDTH, safe.width)
                put(MediaStore.Images.Media.HEIGHT, safe.height)
                put(MediaStore.Images.Media.DATE_TAKEN, nowMs)
                put(MediaStore.Images.Media.DATE_MODIFIED, nowMs / 1000L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EdgeFlow")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri
            val ok = resolver.openOutputStream(uri)?.use { out ->
                val compressed = safe.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
                compressed
            } ?: false
            if (!ok) {
                runCatching { resolver.delete(uri, null, null) }
                return@withContext false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            } else {
                @Suppress("DEPRECATION")
                val path = resolver.query(uri, arrayOf(MediaStore.Images.Media.DATA), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
                if (path != null) {
                    MediaScannerConnection.scanFile(context, arrayOf(path), arrayOf("image/png"), null)
                }
            }
            true
        } catch (_: Throwable) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        } finally {
            if (safe !== bitmap) safe.recycle()
        }
    }

    suspend fun saveGifToGallery(
        context: Context,
        gifBytes: ByteArray,
        displayName: String = "EdgeFlow_${System.currentTimeMillis()}.gif",
    ): Boolean = withContext(Dispatchers.IO) {
        if (gifBytes.isEmpty()) return@withContext false
        val resolver = context.contentResolver
        var insertedUri: Uri? = null
        try {
            val nowMs = System.currentTimeMillis()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                put(MediaStore.Images.Media.DATE_TAKEN, nowMs)
                put(MediaStore.Images.Media.DATE_MODIFIED, nowMs / 1000L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EdgeFlow")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri
            val wrote = resolver.openOutputStream(uri)?.use { out ->
                out.write(gifBytes)
                out.flush()
                true
            } ?: false
            if (!wrote) {
                runCatching { resolver.delete(uri, null, null) }
                return@withContext false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, done, null, null)
            }
            true
        } catch (_: Throwable) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        }
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun copyImageToClipboard(context: Context, file: File, label: String = "EdgeFlow Clip"): Boolean {
        return runCatching {
            if (!file.exists() || file.length() == 0L) return@runCatching false
            val uri = uriForFile(context, file)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val desc = android.content.ClipDescription(label, arrayOf("image/png"))
            val clip = ClipData(desc, ClipData.Item(uri))
            clipboard.setPrimaryClip(clip)
            true
        }.getOrDefault(false)
    }

    fun copyTextToClipboard(context: Context, text: String, label: String = "EdgeFlow Text") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = uriForFile(context, file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share via")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    suspend fun setDeviceWallpaper(
        context: Context,
        bitmap: Bitmap,
        targetFlags: Int = WallpaperManager.FLAG_SYSTEM,
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                wm.setBitmap(bitmap, null, true, targetFlags)
            } else {
                wm.setBitmap(bitmap)
            }
            true
        }.getOrDefault(false)
    }

    fun readBatteryPercent(context: Context): Int {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val intent = context.registerReceiver(null, filter) ?: return 100
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (level >= 0 && scale > 0) (level * 100 / scale) else 100
    }

    suspend fun loadLaunchableApps(context: Context): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            resolved
                .filter { it.activityInfo.packageName != context.packageName }
                .distinctBy { it.activityInfo.packageName }
                .map { info ->
                    InstalledAppInfo(
                        packageName = info.activityInfo.packageName,
                        label = info.loadLabel(pm).toString(),
                        icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                    )
                }
                .sortedBy { it.label.lowercase() }
        }

    fun launchApp(context: Context, packageName: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * Converts any HARDWARE / transparent / unnormalized bitmap into a crisp software
     * ARGB_8888 bitmap with every pixel forced opaque (alpha = 255) so saved PNGs and
     * clipboard images NEVER turn black or transparent in Gallery or messaging apps.
     */
    fun ensureOpaqueSoftwareBitmap(source: Bitmap): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val sw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setHasAlpha(false)
        val pixels = IntArray(w * h)
        sw.getPixels(pixels, 0, w, 0, 0, w, h)
        for (i in pixels.indices) {
            pixels[i] = pixels[i] or 0xFF000000.toInt()
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (sw !== source) sw.recycle()
        return out
    }

    /**
     * Samples a grid of pixels across the RAW bitmap (before forcing alpha opaque) to detect
     * unrendered transparent (`alpha == 0`) or pure-black frames from VirtualDisplay / GraphicsLayer.
     */
    fun isUnrenderedOrBlack(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return true
        val sw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && bitmap.config == Bitmap.Config.HARDWARE) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: return true
        } else {
            bitmap
        }
        try {
            val cols = 14
            val rows = 14
            var total = 0
            var badCount = 0
            for (ry in 0 until rows) {
                val y = ((ry + 0.5f) / rows * h).toInt().coerceIn(0, h - 1)
                for (cx in 0 until cols) {
                    val x = ((cx + 0.5f) / cols * w).toInt().coerceIn(0, w - 1)
                    val p = sw.getPixel(x, y)
                    val a = (p ushr 24) and 0xFF
                    val r = (p ushr 16) and 0xFF
                    val g = (p ushr 8) and 0xFF
                    val b = p and 0xFF
                    total++
                    if (a < 16 || (r <= 3 && g <= 3 && b <= 3)) {
                        badCount++
                    }
                }
            }
            return total > 0 && badCount >= (total * 0.96f).toInt()
        } finally {
            if (sw !== bitmap) sw.recycle()
        }
    }

    fun isMostlyBlack(bitmap: Bitmap): Boolean = isUnrenderedOrBlack(bitmap)

    fun cropBitmapSafely(
        source: Bitmap,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
    ): Bitmap {
        val safeSrc = ensureOpaqueSoftwareBitmap(source)
        val left = (normLeft.coerceIn(0f, 0.95f) * safeSrc.width).toInt()
        val top = (normTop.coerceIn(0f, 0.95f) * safeSrc.height).toInt()
        val right = (normRight.coerceIn(normLeft + 0.05f, 1f) * safeSrc.width).toInt()
        val bottom = (normBottom.coerceIn(normTop + 0.05f, 1f) * safeSrc.height).toInt()
        val w = (right - left).coerceAtLeast(16).coerceAtMost(safeSrc.width)
        val h = (bottom - top).coerceAtLeast(16).coerceAtMost(safeSrc.height)
        val safeLeft = left.coerceIn(0, (safeSrc.width - w).coerceAtLeast(0))
        val safeTop = top.coerceIn(0, (safeSrc.height - h).coerceAtLeast(0))
        val cropped = Bitmap.createBitmap(safeSrc, safeLeft, safeTop, w, h)
        cropped.setHasAlpha(false)
        if (safeSrc !== source) safeSrc.recycle()
        return cropped
    }

    /**
     * Maps normalized selection coordinates from a ContentScale.Crop preview container
     * back onto the actual source bitmap pixels so picked photos with different aspect
     * ratios crop the exact text and colors shown inside the frame.
     */
    fun cropBitmapMatchingCenterCrop(
        source: Bitmap,
        containerWidth: Float,
        containerHeight: Float,
        normLeft: Float,
        normTop: Float,
        normRight: Float,
        normBottom: Float,
    ): Bitmap {
        if (containerWidth <= 1f || containerHeight <= 1f || source.width <= 0 || source.height <= 0) {
            return cropBitmapSafely(source, normLeft, normTop, normRight, normBottom)
        }
        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val scale = maxOf(containerWidth / srcW, containerHeight / srcH)
        val drawnW = srcW * scale
        val drawnH = srcH * scale
        val offsetX = (drawnW - containerWidth) * 0.5f
        val offsetY = (drawnH - containerHeight) * 0.5f

        val realL = ((normLeft * containerWidth + offsetX) / drawnW).coerceIn(0f, 0.95f)
        val realT = ((normTop * containerHeight + offsetY) / drawnH).coerceIn(0f, 0.95f)
        val realR = ((normRight * containerWidth + offsetX) / drawnW).coerceIn(realL + 0.05f, 1f)
        val realB = ((normBottom * containerHeight + offsetY) / drawnH).coerceIn(realT + 0.05f, 1f)
        return cropBitmapSafely(source, realL, realT, realR, realB)
    }
}
