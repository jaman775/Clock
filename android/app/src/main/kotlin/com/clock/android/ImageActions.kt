package com.clock.android

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Base64
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream

/** Render the QR credential as an image and save / share / print it (no extra libraries). */
object ImageActions {
    /** Black-on-white QR bitmap with a quiet zone, [size] pixels square. */
    fun renderQr(content: String, size: Int = 1024): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 4,
            EncodeHintType.CHARACTER_SET to "UTF-8", // Bengali text must not be encoded as ISO-8859-1
        )
        val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val px = IntArray(size * size)
        for (y in 0 until size) for (x in 0 until size) px[y * size + x] = if (m.get(x, y)) Color.BLACK else Color.WHITE
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
    }

    fun toPng(bmp: Bitmap): ByteArray = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    /** Saves to Pictures/Clock (no storage permission needed). Returns the content Uri or null. */
    fun save(ctx: Context, bmp: Bitmap, name: String = "clock-qr.png"): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Clock")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(toPng(bmp)) } ?: return null
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri
    }

    /** Saves the image (Pictures/Clock) and opens the share sheet for it. */
    fun share(ctx: Context, bmp: Bitmap): Boolean {
        val uri = save(ctx, bmp, "clock-qr-share.png") ?: return false
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    private var printView: WebView? = null

    /** Prints through the system print service using a WebView print adapter. */
    fun print(ctx: Context, bmp: Bitmap) {
        val b64 = Base64.encodeToString(toPng(bmp), Base64.NO_WRAP)
        val html = "<html><body style='text-align:center;font-family:sans-serif'>" +
            "<h2>Clock alarm QR code</h2><img style='width:80%' src='data:image/png;base64,$b64'/>" +
            "<p>Scan this code to stop your alarm.</p></body></html>"
        val web = WebView(ctx)
        printView = web // keep a reference until printing has started
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
                pm.print("Clock QR code", view.createPrintDocumentAdapter("Clock QR code"), null)
                printView = null
            }
        }
        web.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
