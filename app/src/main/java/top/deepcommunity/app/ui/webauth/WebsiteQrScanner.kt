package top.deepcommunity.app.ui.webauth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

private fun qrScanner(): BarcodeScanner = BarcodeScanning.getClient(
    BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
)

@Composable
internal fun WebsiteQrCamera(
    onDecoded: (List<String>) -> Unit,
    onUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val decoded by rememberUpdatedState(onDecoded)
    val unavailable by rememberUpdatedState(onUnavailable)
    val view = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    AndroidView(factory = { view }, modifier = modifier)
    DisposableEffect(view, owner) {
        val disposed = AtomicBoolean(false)
        val handled = AtomicBoolean(false)
        val main = ContextCompat.getMainExecutor(context)
        val analysisThread = Executors.newSingleThreadExecutor()
        val scanner = runCatching { qrScanner() }.getOrNull()
        var provider: ProcessCameraProvider? = null
        var preview: Preview? = null
        var analysis: ImageAnalysis? = null
        fun unavailableOnce() {
            if (!disposed.get() && handled.compareAndSet(false, true)) unavailable()
        }
        if (scanner == null) {
            main.execute(::unavailableOnce)
        } else {
            val future = ProcessCameraProvider.getInstance(context.applicationContext)
            future.addListener({
                if (disposed.get()) return@addListener
                try {
                    val cameraProvider = future.get().also { provider = it }
                    val camera = when {
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> return@addListener unavailableOnce()
                    }
                    val livePreview = Preview.Builder().build().also {
                        preview = it
                        it.setSurfaceProvider(view.surfaceProvider)
                    }
                    val imageStream = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build().also { analysis = it }
                    var lastFrame = -200L
                    imageStream.setAnalyzer(analysisThread) { frame ->
                        val time = SystemClock.elapsedRealtime()
                        if (disposed.get() || handled.get() || time - lastFrame < 150L) {
                            frame.close()
                        } else {
                            lastFrame = time
                            analyzeQrFrame(frame, scanner, main) { values ->
                                if (disposed.get()) return@analyzeQrFrame
                                if (values == null) unavailableOnce()
                                else if (values.isNotEmpty() && handled.compareAndSet(false, true)) decoded(values)
                            }
                        }
                    }
                    cameraProvider.bindToLifecycle(owner, camera, livePreview, imageStream)
                } catch (_: Exception) {
                    unavailableOnce()
                }
            }, main)
        }
        onDispose {
            disposed.set(true)
            analysis?.clearAnalyzer()
            val ownUseCases = listOfNotNull(preview, analysis).toTypedArray()
            if (ownUseCases.isNotEmpty()) runCatching { provider?.unbind(*ownUseCases) }
            scanner?.close()
            analysisThread.shutdown()
        }
    }
}

/** Close every CameraX frame, including tasks that finish after the preview closes. */
@OptIn(ExperimentalGetImage::class)
private fun analyzeQrFrame(frame: ImageProxy, scanner: BarcodeScanner, resultExecutor: Executor,
                           onResult: (List<String>?) -> Unit) {
    try {
        val source = frame.image
        if (source == null) {
            frame.close()
            return
        }
        val image = InputImage.fromMediaImage(source, frame.imageInfo.rotationDegrees)
        scanner.process(image).addOnCompleteListener(resultExecutor) { task ->
            val values = if (task.isSuccessful) task.result.mapNotNull { it.rawValue } else null
            frame.close()
            onResult(values)
        }
    } catch (_: Exception) {
        frame.close()
        resultExecutor.execute { onResult(null) }
    }
}

internal suspend fun readWebsiteQrPhoto(context: Context, uri: Uri): List<String> {
    if (uri.scheme != "content") throw IOException("Unsupported photo source")
    val bitmap = withContext(Dispatchers.IO) { decodeQrPhoto(context, uri) }
    return suspendCancellableCoroutine { continuation ->
        val scanner = try { qrScanner() } catch (failure: Exception) {
            bitmap.recycle()
            continuation.resumeWithException(failure)
            return@suspendCancellableCoroutine
        }
        try {
            scanner.process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener { task ->
                try {
                    if (continuation.isActive) {
                        if (task.isSuccessful) continuation.resume(task.result.mapNotNull { it.rawValue })
                        else continuation.resumeWithException(IOException("Photo could not be read"))
                    }
                } finally {
                    scanner.close()
                    bitmap.recycle()
                }
            }
        } catch (failure: Exception) {
            scanner.close()
            bitmap.recycle()
            if (continuation.isActive) continuation.resumeWithException(failure)
        }
    }
}

private fun decodeQrPhoto(context: Context, uri: Uri): Bitmap {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid photo dimensions")
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2560) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        ?: throw IOException("Photo unavailable")
}
