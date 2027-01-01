package com.samratvsn.sankalpa.ui.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Writes a captured PNG into cacheDir/share_cards and hands a scoped FileProvider URI to the system share sheet.
 * Cache-path only; files are pruned so the cache cannot grow without bound.
 */
object ShareCardExporter {
    private const val SHARE_DIR = "share_cards"
    private const val MAX_CACHED_FILES = 20
    private val SAFE_PREFIX = Regex("[^a-zA-Z0-9_-]")

    suspend fun share(context: Context, image: ImageBitmap, fileNamePrefix: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
                prune(dir)
                val safePrefix = fileNamePrefix.replace(SAFE_PREFIX, "_").take(40).ifBlank { "sankalpa" }
                val file = File(dir, "${safePrefix}_${System.currentTimeMillis()}.png")
                FileOutputStream(file).use { out ->
                    check(image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        "PNG encoding failed"
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(send, "Share card").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }

    private fun prune(dir: File) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(MAX_CACHED_FILES).forEach { it.delete() }
    }
}
