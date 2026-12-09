package com.example.sypayy.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.LruCache
import com.example.sypayy.domain.MediaAsset
import com.example.sypayy.domain.MediaType
import com.example.sypayy.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaInspector(private val context: Context) {

    suspend fun inspectUri(uri: Uri): MediaAsset? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri) ?: guessMimeFromUri(uri)
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
            var fileSize = 0L

            if (uri.scheme == "file") {
                val f = File(uri.path.orEmpty())
                if (f.exists()) {
                    displayName = f.name
                    fileSize = f.length()
                }
            } else {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (nameIdx >= 0) {
                                displayName = cursor.getString(nameIdx) ?: displayName
                            }
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                fileSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }
            }

            val mediaType = classifyMediaType(mimeType, displayName)
            when (mediaType) {
                MediaType.IMAGE -> inspectImage(uri, displayName, mimeType, fileSize)
                MediaType.AUDIO -> inspectAudio(uri, displayName, mimeType, fileSize)
                MediaType.VIDEO -> inspectVideo(uri, displayName, mimeType, fileSize)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun inspectImage(
        uri: Uri,
        displayName: String,
        mimeType: String,
        fileSize: Long
    ): MediaAsset {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        return MediaAsset(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            mediaType = MediaType.IMAGE,
            durationMs = 4000L,
            width = opts.outWidth.coerceAtLeast(0),
            height = opts.outHeight.coerceAtLeast(0),
            fileSizeBytes = fileSize
        )
    }

    private fun inspectAudio(
        uri: Uri,
        displayName: String,
        mimeType: String,
        fileSize: Long
    ): MediaAsset {
        var durationMs = 0L
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file") {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        if (durationMs <= 0L) {
            durationMs = extractDurationViaExtractor(uri)
        }

        return MediaAsset(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            mediaType = MediaType.AUDIO,
            durationMs = durationMs.coerceAtLeast(500L),
            fileSizeBytes = fileSize,
            hasAudio = true
        )
    }

    private fun inspectVideo(
        uri: Uri,
        displayName: String,
        mimeType: String,
        fileSize: Long
    ): MediaAsset {
        var durationMs = 0L
        var width = 0
        var height = 0
        var hasAudio = false
        var fps = 30

        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file") {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val tmp = width
                width = height
                height = tmp
            }
            hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val extractor = MediaExtractor()
        try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (trackMime.startsWith("video/")) {
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = format.getInteger(MediaFormat.KEY_FRAME_RATE).coerceIn(15, 120)
                    }
                    if (durationMs <= 0L && format.containsKey(MediaFormat.KEY_DURATION)) {
                        durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                    }
                    if (width == 0 && format.containsKey(MediaFormat.KEY_WIDTH)) {
                        width = format.getInteger(MediaFormat.KEY_WIDTH)
                    }
                    if (height == 0 && format.containsKey(MediaFormat.KEY_HEIGHT)) {
                        height = format.getInteger(MediaFormat.KEY_HEIGHT)
                    }
                } else if (trackMime.startsWith("audio/")) {
                    hasAudio = true
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { extractor.release() }
        }

        return MediaAsset(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            mediaType = MediaType.VIDEO,
            durationMs = durationMs.coerceAtLeast(500L),
            width = width.coerceAtLeast(0),
            height = height.coerceAtLeast(0),
            fileSizeBytes = fileSize,
            frameRate = fps,
            hasAudio = hasAudio
        )
    }

    private fun extractDurationViaExtractor(uri: Uri): Long {
        val extractor = MediaExtractor()
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                extractor.setDataSource(uri.path!!)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var maxUs = 0L
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                    maxUs = maxOf(maxUs, fmt.getLong(MediaFormat.KEY_DURATION))
                }
            }
            maxUs / 1000L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun classifyMediaType(mimeType: String, name: String): MediaType {
        val lowerMime = mimeType.lowercase()
        val lowerName = name.lowercase()
        return when {
            lowerMime.startsWith("image/") ||
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".webp") -> MediaType.IMAGE
            lowerMime.startsWith("audio/") ||
                lowerName.endsWith(".mp3") || lowerName.endsWith(".wav") ||
                lowerName.endsWith(".m4a") || lowerName.endsWith(".aac") -> MediaType.AUDIO
            else -> MediaType.VIDEO
        }
    }

    private fun guessMimeFromUri(uri: Uri): String {
        val ext = uri.toString().substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "aac" -> "audio/aac"
            else -> "video/mp4"
        }
    }
}

class ThumbnailRepository(private val context: Context) {
    private val memoryCache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    suspend fun getThumbnail(
        uriString: String,
        timeMs: Long = 0L,
        isImage: Boolean = false,
        targetWidth: Int = 180,
        targetHeight: Int = 180
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${uriString.hashCode()}_${timeMs / 250L}_${targetWidth}x$targetHeight"
        memoryCache.get(cacheKey)?.let { return@withContext it }

        val diskFile = File(StorageUtils.getThumbnailsDir(context), "$cacheKey.jpg")
        if (diskFile.exists()) {
            val cached = BitmapFactory.decodeFile(diskFile.absolutePath)
            if (cached != null) {
                memoryCache.put(cacheKey, cached)
                return@withContext cached
            }
        }

        val bitmap = if (isImage) {
            decodeSampledImage(Uri.parse(uriString), targetWidth, targetHeight)
        } else {
            extractVideoFrame(Uri.parse(uriString), timeMs, targetWidth, targetHeight)
        }

        if (bitmap != null) {
            memoryCache.put(cacheKey, bitmap)
            runCatching {
                FileOutputStream(diskFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
                }
            }
        }
        bitmap
    }

    suspend fun saveProjectThumbnail(projectId: String, uriString: String, isImage: Boolean): String? =
        withContext(Dispatchers.IO) {
            val bmp = getThumbnail(uriString, 300L, isImage, 360, 360) ?: return@withContext null
            val outFile = File(StorageUtils.getThumbnailsDir(context), "project_$projectId.jpg")
            runCatching {
                FileOutputStream(outFile).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                outFile.absolutePath
            }.getOrNull()
        }

    private fun extractVideoFrame(
        uri: Uri,
        timeMs: Long,
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "file") {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(context, uri)
            }
            val timeUs = (timeMs * 1000L).coerceAtLeast(0L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                retriever.getScaledFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                    targetWidth,
                    targetHeight
                )
            } else {
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                raw?.let {
                    val scaled = Bitmap.createScaledBitmap(it, targetWidth, targetHeight, true)
                    if (scaled != it) it.recycle()
                    scaled
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledImage(uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
            opts.inSampleSize = calculateInSampleSize(opts, reqWidth, reqHeight)
            opts.inJustDecodeBounds = false
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val height = options.outHeight
        val width = options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    fun clearMemoryCache() {
        memoryCache.evictAll()
    }
}
