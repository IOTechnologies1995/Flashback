package com.example.ui.components

import android.graphics.Bitmap
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.ObsidianVoid

private const val TAG = "CameraPreview"

class CameraFrameCapturer {
    internal var previewViewRef: PreviewView? = null

    fun captureScaledBitmap(maxDimension: Int = 960): Bitmap? {
        val raw = try {
            previewViewRef?.bitmap
        } catch (e: Exception) {
            Log.w(TAG, "Unable to capture preview bitmap: ${e.message}")
            null
        } ?: return null

        val maxSide = maxOf(raw.width, raw.height)
        if (maxSide <= maxDimension) return raw

        val scale = maxDimension.toFloat() / maxSide.toFloat()
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(raw, targetW, targetH, true)
    }
}

@Composable
fun LiveCameraBackdrop(
    cameraPermissionGranted: Boolean,
    frameCapturer: CameraFrameCapturer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraAvailable by remember { mutableStateOf(true) }

    if (!cameraPermissionGranted || !cameraAvailable) {
        Box(modifier = modifier.fillMaxSize().background(ObsidianVoid)) {
            Image(
                painter = painterResource(id = R.drawable.img_temporal_portal_hero_1795577922624),
                contentDescription = stringResource(id = R.string.cd_camera_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianVoid.copy(alpha = 0.65f),
                                Color.Transparent,
                                ObsidianVoid.copy(alpha = 0.78f)
                            )
                        )
                    )
            )
        }
        return
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        frameCapturer.previewViewRef = previewView
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener(
            {
                try {
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }

                    if (selector == null) {
                        cameraAvailable = false
                    } else {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview)
                        cameraAvailable = true
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "CameraX binding failed", e)
                    cameraAvailable = false
                }
            },
            executor
        )

        onDispose {
            frameCapturer.previewViewRef = null
            try {
                cameraProviderFuture.get().unbindAll()
            } catch (_: Exception) {
                // Ignore if provider wasn't ready
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.fillMaxSize()
    )
}
