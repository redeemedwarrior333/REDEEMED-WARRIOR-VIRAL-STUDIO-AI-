package com.example.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max

data class ExtractedVideoData(
    val uri: Uri,
    val displayName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrateKbps: Int,
    val frames: List<Bitmap>,
    val frameTimestampsSec: List<Double>
) {
    val formattedDuration: String
        get() {
            val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60
            val secs = totalSec % 60
            return String.format(Locale.US, "%d:%02d", mins, secs)
        }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"
}

object VideoProcessingHelper {

    suspend fun extractVideoFrames(
        context: Context,
        videoUri: Uri,
        frameCount: Int = 6,
        maxDimensionPx: Int = 640
    ): Result<ExtractedVideoData> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(500L) ?: 3000L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toLongOrNull() ?: 0L

            val durationUs = durationMs * 1000L
            val targetTimestampsUs = buildList {
                if (frameCount <= 1) {
                    add(0L)
                } else {
                    // Prioritize opening 3-second hook frames + evenly spaced body/CTA frames
                    val safeEnd = (durationUs - 150_000L).coerceAtLeast(500_000L)
                    if (durationMs >= 4000L && frameCount >= 5) {
                        add(100_000L) // 0.1s opening frame
                        add(1_500_000L) // 1.5s hook mid-point
                        add(3_000_000L) // 3.0s hook end
                        val remaining = frameCount - 3
                        val spanStart = 3_500_000L
                        val span = (safeEnd - spanStart).coerceAtLeast(500_000L)
                        for (i in 1..remaining) {
                            val t = spanStart + (span * i / remaining)
                            add(t.coerceAtMost(safeEnd))
                        }
                    } else {
                        for (i in 0 until frameCount) {
                            val t = (safeEnd * i) / (frameCount - 1)
                            add(t)
                        }
                    }
                }
            }

            val frames = mutableListOf<Bitmap>()
            val timestampsSec = mutableListOf<Double>()

            for (tsUs in targetTimestampsUs) {
                val raw = retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(tsUs, MediaMetadataRetriever.OPTION_CLOSEST)
                if (raw != null) {
                    val scaled = scaleBitmapDown(raw, maxDimensionPx)
                    if (scaled != raw) {
                        raw.recycle()
                    }
                    frames.add(scaled)
                    timestampsSec.add((tsUs / 1_000_000.0))
                }
            }

            if (frames.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Could not decode video frames from selected media.")
                )
            }

            val fileName = resolveDisplayName(context, videoUri)
            Result.success(
                ExtractedVideoData(
                    uri = videoUri,
                    displayName = fileName,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    bitrateKbps = (bitrateBps / 1000L).toInt(),
                    frames = frames,
                    frameTimestampsSec = timestampsSec
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: uri.lastPathSegment ?: "Selected Video"
        } catch (_: Exception) {
            uri.lastPathSegment ?: "Selected Video"
        }
    }

    suspend fun saveCoverBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filePrefix: String = "warrior_cover"
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val fileName = "${filePrefix}_${System.currentTimeMillis()}.jpg"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/WarriorStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext Result.failure(IllegalStateException("MediaStore insert failed."))
                resolver.openOutputStream(itemUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(itemUri, values, null, null)
                Result.success("Pictures/WarriorStudio/$fileName")
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                Result.success(outFile.absolutePath)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
