package com.wonderful.ishow.studio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ImageExportHelper {

    fun saveToGallery(context: Context, bitmap: Bitmap): Result<String> {
        return runCatching {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val filename = "PerfectShow_$timestamp.jpg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PerfectShow")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry")

                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                        error("Failed to compress JPEG")
                    }
                } ?: error("Failed to open MediaStore output stream")

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                "Pictures/PerfectShow/$filename"
            } else {
                val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val outDir = File(baseDir, "PerfectShow").apply { if (!exists()) mkdirs() }
                val outFile = File(outDir, filename)
                FileOutputStream(outFile).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) {
                        error("Failed to compress JPEG")
                    }
                }
                MediaScannerConnection.scanFile(context, arrayOf(outFile.absolutePath), arrayOf("image/jpeg"), null)
                outFile.name
            }
        }
    }

    fun createShareUri(context: Context, bitmap: Bitmap): Result<Uri> {
        return runCatching {
            val shareDir = File(context.cacheDir, "share").apply { if (!exists()) mkdirs() }
            // Clean old cached share files
            shareDir.listFiles()?.forEach { old ->
                if (System.currentTimeMillis() - old.lastModified() > 3600_000L) old.delete()
            }
            val file = File(shareDir, "PerfectShow_Look_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
    }

    fun writeTempBitmapForCrop(context: Context, bitmap: Bitmap): Pair<Uri, Uri> {
        val cropDir = File(context.cacheDir, "crop").apply { if (!exists()) mkdirs() }
        val srcFile = File(cropDir, "crop_src_${System.currentTimeMillis()}.jpg")
        val dstFile = File(cropDir, "crop_dst_${System.currentTimeMillis()}.png")
        FileOutputStream(srcFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 96, out)
        }
        return Uri.fromFile(srcFile) to Uri.fromFile(dstFile)
    }
}
