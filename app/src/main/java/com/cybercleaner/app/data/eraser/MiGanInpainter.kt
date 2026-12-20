package com.cybercleaner.app.data.eraser

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Borrado de objetos con IA 100 % local: modelo MI-GAN (Picsart AI Research, licencia MIT) ejecutado con ONNX Runtime.
 *
 * El modelo recibe imagen (uint8, 1×3×H×W) y máscara (uint8, 1×1×H×W; 0 = hueco, 255 = conservar) y devuelve la imagen rellena.
 * Para no gastar memoria ni perder detalle, se trabaja por zonas: se recorta alrededor de cada objeto con contexto,
 * se rellena y solo se pega de vuelta la parte pintada (con borde suave). El resto de la foto no se toca.
 */
@Singleton
class MiGanInpainter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private var session: OrtSession? = null

    private fun session(): OrtSession = synchronized(lock) {
        session ?: run {
            val env = OrtEnvironment.getEnvironment()
            val file = File(context.filesDir, "models/$ASSET")
            if (!file.exists() || file.length() != MODEL_BYTES) {
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, "$ASSET.tmp")
                context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                file.delete()
                check(tmp.renameTo(file)) { "No se pudo preparar el modelo de IA." }
            }
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
            env.createSession(file.absolutePath, options).also { session = it }
        }
    }

    /** Libera la memoria del modelo (se vuelve a cargar al siguiente uso). */
    fun release() = synchronized(lock) {
        session?.close()
        session = null
    }

    /**
     * @param mask 1 = borrar (mismo tamaño que [source])
     * @param dilatePx píxeles que se agrandan las zonas marcadas (cubre bordes y sombras)
     */
    suspend fun inpaint(source: Bitmap, mask: ByteArray, dilatePx: Int, onProgress: (Float, String) -> Unit): Bitmap =
        withContext(Dispatchers.Default) {
            val w = source.width
            val h = source.height
            require(mask.size == w * h) { "La máscara no coincide con la imagen." }
            val work = source.copy(Bitmap.Config.ARGB_8888, true)
            val pending = mask.copyOf()
            val boxes = EraserGeometry.clusters(
                pending, w, h,
                cell = max(4, max(w, h) / 256),
                mergeGap = max(32, (max(w, h) * 0.03f).roundToInt()),
            )
            if (boxes.isEmpty()) return@withContext work

            onProgress(0f, "Cargando la IA…")
            val s = session()
            boxes.forEachIndexed { index, box ->
                ensureActive()
                onProgress(index / boxes.size.toFloat(), "Rellenando zona ${index + 1} de ${boxes.size}…")
                processBox(work, w, h, pending, box, dilatePx, s)
            }
            onProgress(1f, "Listo")
            work
        }

    private fun processBox(
        work: Bitmap, w: Int, h: Int, mask: ByteArray,
        box: EraserGeometry.Box, dilatePx: Int, session: OrtSession,
    ) {
        val crop = EraserGeometry.contextCrop(box, w, h, minMargin = 64, ratio = 0.8f)
        val cw = crop.width
        val ch = crop.height

        // Máscara del recorte (solo esta zona), dilatada, y alfa de mezcla con borde suave
        val cropMask = EraserGeometry.extract(mask, w, crop, box)
        val dilated = EraserGeometry.dilate(cropMask, cw, ch, dilatePx)
        val alpha = EraserGeometry.feather(dilated, cw, ch, (dilatePx / 2).coerceIn(2, 8))

        val srcPixels = IntArray(cw * ch)
        work.getPixels(srcPixels, 0, cw, crop.left, crop.top, cw, ch)

        // Entrada del modelo (reducida si el recorte es muy grande)
        val scale = min(1f, MAX_MODEL_SIDE / max(cw, ch).toFloat())
        val mw = if (scale < 1f) max(8, (cw * scale).roundToInt()) else cw
        val mh = if (scale < 1f) max(8, (ch * scale).roundToInt()) else ch
        val modelPixels: IntArray
        val modelMask: ByteArray
        if (scale < 1f) {
            val full = Bitmap.createBitmap(srcPixels, cw, ch, Bitmap.Config.ARGB_8888)
            val small = Bitmap.createScaledBitmap(full, mw, mh, true)
            modelPixels = IntArray(mw * mh).also { small.getPixels(it, 0, mw, 0, 0, mw, mh) }
            full.recycle(); small.recycle()
            modelMask = EraserGeometry.downscaleMax(dilated, cw, ch, mw, mh)
        } else {
            modelPixels = srcPixels
            modelMask = dilated
        }

        val n = mw * mh
        val imageBuf = ByteBuffer.allocateDirect(3 * n).order(ByteOrder.nativeOrder())
        val maskBuf = ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder())
        for (i in 0 until n) {
            val p = modelPixels[i]
            imageBuf.put(i, ((p shr 16) and 0xFF).toByte())
            imageBuf.put(n + i, ((p shr 8) and 0xFF).toByte())
            imageBuf.put(2 * n + i, (p and 0xFF).toByte())
            maskBuf.put(i, if (modelMask[i].toInt() != 0) 0 else 0xFF.toByte())
        }

        val env = OrtEnvironment.getEnvironment()
        val shapeImage = longArrayOf(1, 3, mh.toLong(), mw.toLong())
        val shapeMask = longArrayOf(1, 1, mh.toLong(), mw.toLong())
        var outPixels = IntArray(n)
        OnnxTensor.createTensor(env, imageBuf, shapeImage, OnnxJavaType.UINT8).use { imageTensor ->
            OnnxTensor.createTensor(env, maskBuf, shapeMask, OnnxJavaType.UINT8).use { maskTensor ->
                session.run(mapOf("image" to imageTensor, "mask" to maskTensor)).use { result ->
                    val out = result.iterator().next().value as OnnxTensor
                    val shape = out.info.shape
                    check(shape.size == 4 && shape[2].toInt() == mh && shape[3].toInt() == mw) { "Respuesta inesperada de la IA." }
                    val bytes = out.byteBuffer
                    bytes.rewind()
                    for (i in 0 until n) {
                        val r = bytes.get(i).toInt() and 0xFF
                        val g = bytes.get(n + i).toInt() and 0xFF
                        val b = bytes.get(2 * n + i).toInt() and 0xFF
                        outPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                    }
                }
            }
        }

        if (scale < 1f) {
            val small = Bitmap.createBitmap(outPixels, mw, mh, Bitmap.Config.ARGB_8888)
            val big = Bitmap.createScaledBitmap(small, cw, ch, true)
            outPixels = IntArray(cw * ch).also { big.getPixels(it, 0, cw, 0, 0, cw, ch) }
            small.recycle(); big.recycle()
        }

        // Mezcla: solo cambian los píxeles con alfa > 0 (zona pintada + borde suave)
        for (i in 0 until cw * ch) {
            val a = alpha[i]
            if (a == 0) continue
            val s = srcPixels[i]
            val o = outPixels[i]
            val inv = 255 - a
            val r = (((s shr 16) and 0xFF) * inv + ((o shr 16) and 0xFF) * a) / 255
            val g = (((s shr 8) and 0xFF) * inv + ((o shr 8) and 0xFF) * a) / 255
            val b = ((s and 0xFF) * inv + (o and 0xFF) * a) / 255
            srcPixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        work.setPixels(srcPixels, 0, cw, crop.left, crop.top, cw, ch)
        EraserGeometry.clear(mask, w, box)
    }

    private companion object {
        const val ASSET = "migan_pipeline_v2.onnx"
        const val MODEL_BYTES = 28_079_181L
        const val MAX_MODEL_SIDE = 1536f
    }
}
