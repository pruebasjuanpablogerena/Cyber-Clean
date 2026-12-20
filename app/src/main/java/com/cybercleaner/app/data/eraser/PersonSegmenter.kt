package com.cybercleaner.app.data.eraser

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/** Rejilla con una etiqueta por persona detectada (0 = fondo). Coordenadas normalizadas: x/w, y/h. */
class PersonMap(val w: Int, val h: Int, val labels: IntArray, val count: Int)

/** Detecta personas en la foto (ML Kit, modelo incluido en la app, sin Internet) para seleccionarlas con un toque. */
@Singleton
class PersonSegmenter @Inject constructor() {

    private val segmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build()
        )
    }

    suspend fun detect(bitmap: Bitmap): PersonMap? = withContext(Dispatchers.Default) {
        val scale = minOf(1f, 640f / max(bitmap.width, bitmap.height))
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).roundToInt(), (bitmap.height * scale).roundToInt(), true)
        } else bitmap
        try {
            val mask = segmenter.process(InputImage.fromBitmap(small, 0)).await()
            val w = mask.width
            val h = mask.height
            val buffer = mask.buffer
            buffer.rewind()
            val binary = BooleanArray(w * h) { buffer.get(it) > 0.5f }
            val (labels, count) = EraserGeometry.label(binary, w, h, minArea = max(30, (w * h * 0.002f).toInt()))
            if (count == 0) null else PersonMap(w, h, labels, count)
        } finally {
            if (small !== bitmap) small.recycle()
        }
    }
}
