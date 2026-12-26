package io.github.artcraftandroid.procraft.canvas

import android.graphics.Bitmap
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import io.github.artcraftandroid.procraft.core.ThumbnailImage
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Offline subject cutout using Google ML Kit Subject Segmentation.
 * Takes a layer's RGBA pixels, extracts the foreground subject with transparent background,
 * and returns a new [ThumbnailImage] ready to paste onto a layer.
 */
internal object SubjectCutout {
    private val options by lazy {
        SubjectSegmenterOptions.Builder()
            .enableForegroundBitmap()
            .build()
    }

    suspend fun removeBackground(image: ThumbnailImage): ThumbnailImage? = withContext(Dispatchers.Default) {
        val w = image.width.toInt()
        val h = image.height.toInt()
        if (w <= 0 || h <= 0 || image.rgba.size < w * h * 4) return@withContext null

        val inputBitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            inputBitmap.copyPixelsFromBuffer(ByteBuffer.wrap(image.rgba))
            val result = segmenter.process(InputImage.fromBitmap(inputBitmap, 0)).awaitResult()
            val fg = result.foregroundBitmap ?: return@withContext null
            try {
                val argb = if (fg.config == Bitmap.Config.ARGB_8888) fg else fg.copy(Bitmap.Config.ARGB_8888, false)
                try {
                    val out = ByteBuffer.allocate(argb.width * argb.height * 4)
                    argb.copyPixelsToBuffer(out)
                    ThumbnailImage(argb.width.toUInt(), argb.height.toUInt(), out.array())
                } finally {
                    if (argb !== fg) argb.recycle()
                }
            } finally {
                fg.recycle()
            }
        } finally {
            segmenter.close()
            inputBitmap.recycle()
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }
}
