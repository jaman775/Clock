package com.clock.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Camera preview that decodes QR codes with zxing (fully offline) and has a flashlight button
 * for dark rooms. The caller must hold the CAMERA permission before calling [start].
 */
class QrScannerView(
    ctx: Context,
    private val owner: LifecycleOwner,
    private val onCode: (String) -> Unit,
    private val onError: (String) -> Unit = {},
) : FrameLayout(ctx) {
    private val preview = PreviewView(ctx)
    private val torchButton: TextView
    private val message = ctx.label("", 14f, C_ERROR).apply { gravity = Gravity.CENTER; setPadding(ctx.dp(16), ctx.dp(16), ctx.dp(16), ctx.dp(16)) }
    private var camera: Camera? = null
    private var provider: ProcessCameraProvider? = null
    private var torchOn = false
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val reader = QRCodeReader()
    private val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))

    init {
        background = ctx.rounded(0xFF000000.toInt(), 24)
        clipToOutline = true
        addView(preview, LayoutParams(MATCH, MATCH))
        addView(ScanFrame(ctx), LayoutParams(MATCH, MATCH))
        torchButton = ctx.button("Flashlight on", false) { toggleTorch() }.apply { visibility = GONE }
        addView(torchButton, LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = ctx.dp(12) })
        addView(message, LayoutParams(MATCH, WRAP, Gravity.CENTER))
    }

    private fun toggleTorch() {
        val cam = camera ?: return
        torchOn = !torchOn
        cam.cameraControl.enableTorch(torchOn)
        torchButton.text = if (torchOn) "Flashlight off" else "Flashlight on"
    }

    fun start() {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get()
                provider = p
                val prev = Preview.Builder().build().also { it.setSurfaceProvider(preview.surfaceProvider) }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(executor) { image -> analyze(image) }
                p.unbindAll()
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, prev, analysis)
                torchButton.visibility = if (camera?.cameraInfo?.hasFlashUnit() == true) VISIBLE else GONE
                // A ringing alarm at night (6 PM to 6 AM): light the code without being asked.
                val hour = java.time.LocalTime.now().hour
                val night = hour >= 18 || hour < 6
                if (night && AlarmService.ringingAlarmId != -1 && !torchOn && camera?.cameraInfo?.hasFlashUnit() == true) toggleTorch()
            } catch (e: Exception) {
                fail("The camera could not be started (${e.message ?: e.javaClass.simpleName}).")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun fail(msg: String) {
        message.text = msg
        onError(msg)
    }

    private fun analyze(image: ImageProxy) {
        try {
            val plane = image.planes[0]
            val buf = plane.buffer
            val data = ByteArray(buf.remaining())
            buf.get(data)
            val src = PlanarYUVLuminanceSource(data, plane.rowStride, image.height, 0, 0, image.width, image.height, false)
            var text: String? = null
            for (source in listOf(src, src.invert())) { // second pass reads light-on-dark codes
                try {
                    text = reader.decode(BinaryBitmap(HybridBinarizer(source)), hints).text
                    break
                } catch (e: NotFoundException) {
                    // no code in this frame
                } catch (e: Exception) {
                    // checksum / format errors: try the next frame
                } finally {
                    reader.reset()
                }
            }
            if (text != null) main.post { onCode(text) }
        } catch (e: Exception) {
            // ignore a bad frame
        } finally {
            image.close()
        }
    }

    fun stop() {
        try { provider?.unbindAll() } catch (e: Exception) { /* already released */ }
        executor.shutdown()
    }
}

/** Four rounded corner brackets that show the user where to hold the QR code. Purely visual. */
private class ScanFrame(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = ctx.dp(4).toFloat()
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = 0xFFFFFFFF.toInt()
    }
    private val path = Path()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: Canvas) {
        val side = minOf(width, height) * 0.64f
        val l = (width - side) / 2f
        val t = (height - side) / 2f
        val r = l + side
        val b = t + side
        val n = side * 0.16f
        path.reset()
        path.moveTo(l, t + n); path.lineTo(l, t); path.lineTo(l + n, t)
        path.moveTo(r - n, t); path.lineTo(r, t); path.lineTo(r, t + n)
        path.moveTo(r, b - n); path.lineTo(r, b); path.lineTo(r - n, b)
        path.moveTo(l + n, b); path.lineTo(l, b); path.lineTo(l, b - n)
        canvas.drawPath(path, paint)
    }
}
