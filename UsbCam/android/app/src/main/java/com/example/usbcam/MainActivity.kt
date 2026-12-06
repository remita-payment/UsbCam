package com.example.usbcam

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Bundle
import android.util.Size
import android.view.Gravity
import android.view.OrientationEventListener
import android.view.Surface
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.ServerSocket
import java.util.concurrent.Executors

/**
 * Streams the camera as length-prefixed JPEG frames over TCP port 8554.
 * The PC reaches it through `adb forward tcp:8554 tcp:8554` (USB cable).
 * Packet: int32 rotationDegrees | int32 jpegLength | jpeg bytes
 */
class MainActivity : AppCompatActivity() {
    private lateinit var preview: PreviewView
    private lateinit var status: TextView
    private lateinit var resBtn: Button
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private val exec = Executors.newSingleThreadExecutor()
    @Volatile private var out: DataOutputStream? = null
    private var useBack = true
    private var hd1080 = true
    private lateinit var orient: OrientationEventListener

    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) startCamera() else status.text = "Camera permission denied"
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        preview = PreviewView(this)
        status = TextView(this).apply { setTextColor(Color.WHITE); setPadding(24, 24, 24, 24); text = "Waiting for PC..." }
        resBtn = Button(this).apply { text = "1080p"; setOnClickListener {
            hd1080 = !hd1080; text = if (hd1080) "1080p" else "720p"; bindCamera() } }
        val flip = Button(this).apply { text = "Flip camera"; setOnClickListener { useBack = !useBack; bindCamera() } }
        val bar = LinearLayout(this).apply {
            gravity = Gravity.CENTER; setBackgroundColor(0x88000000.toInt()); addView(resBtn); addView(flip)
        }
        setContentView(FrameLayout(this).apply {
            addView(preview, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(status, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, Gravity.TOP))
            addView(bar, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
        })

        orient = object : OrientationEventListener(this) {
            override fun onOrientationChanged(o: Int) {
                if (o == ORIENTATION_UNKNOWN) return
                analysis?.targetRotation = when (o) {
                    in 45..134 -> Surface.ROTATION_270
                    in 135..224 -> Surface.ROTATION_180
                    in 225..314 -> Surface.ROTATION_90
                    else -> Surface.ROTATION_0
                }
            }
        }
        startServer()
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else permission.launch(Manifest.permission.CAMERA)
    }

    private fun startServer() = Thread {
        val server = ServerSocket(8554)
        while (!isFinishing) {
            try {
                val s = server.accept()
                s.tcpNoDelay = true
                out = DataOutputStream(s.getOutputStream().buffered(1 shl 20))
                runOnUiThread { status.text = "PC connected - streaming" }
            } catch (_: Exception) { out = null }
        }
    }.apply { isDaemon = true; start() }

    private fun startCamera() {
        ProcessCameraProvider.getInstance(this).also { f ->
            f.addListener({ provider = f.get(); bindCamera() }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun bindCamera() {
        val p = provider ?: return
        val size = if (hd1080) Size(1920, 1080) else Size(1280, 720)
        val sel = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(size, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val prev = Preview.Builder().setResolutionSelector(sel).build().also { it.setSurfaceProvider(preview.surfaceProvider) }
        val an = ImageAnalysis.Builder().setResolutionSelector(sel)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        an.setAnalyzer(exec) { img -> sendFrame(img) }
        analysis = an
        p.unbindAll()
        p.bindToLifecycle(this,
            if (useBack) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA, prev, an)
    }

    private fun sendFrame(img: ImageProxy) {
        try {
            val o = out ?: return
            val bmp: Bitmap = img.toBitmap()
            val bos = ByteArrayOutputStream(1 shl 18)
            bmp.compress(Bitmap.CompressFormat.JPEG, 88, bos)
            val bytes = bos.toByteArray()
            o.writeInt(img.imageInfo.rotationDegrees)
            o.writeInt(bytes.size)
            o.write(bytes)
            o.flush()
        } catch (e: Exception) {
            out = null
            runOnUiThread { status.text = "PC disconnected - waiting..." }
        } finally { img.close() }
    }

    override fun onResume() { super.onResume(); orient.enable() }
    override fun onPause() { super.onPause(); orient.disable() }
}
