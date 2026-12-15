package com.example.ui.components

import android.graphics.Bitmap
import android.util.Log
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.util.ImageProcessor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.hypot

private const val TAG = "CameraPreviewPane"

@Stable
class CameraCaptureController {
    internal var captureAction: (() -> Unit)? = null
    internal var setZoomRatioAction: ((Float) -> Unit)? = null
    internal var activeBindingToken: Any? = null
    internal var desiredZoomRatio: Float? = null
    internal var boundLensIsFront: Boolean? = null

    var isReady by mutableStateOf(false)
        internal set
    var zoomRatio by mutableFloatStateOf(1f)
        internal set
    var minZoomRatio by mutableFloatStateOf(1f)
        internal set
    var maxZoomRatio by mutableFloatStateOf(1f)
        internal set

    val canZoom: Boolean
        get() = isReady && maxZoomRatio > minZoomRatio + 0.01f

    fun capture() {
        captureAction?.invoke()
    }

    fun setZoomRatio(ratio: Float) {
        val clamped = ratio.coerceIn(minZoomRatio, maxZoomRatio)
        desiredZoomRatio = clamped
        setZoomRatioAction?.invoke(clamped)
    }

    fun zoomIn() {
        val next = when {
            zoomRatio < 0.99f -> 1f.coerceAtMost(maxZoomRatio)
            zoomRatio < 1.99f -> (zoomRatio + 0.5f).coerceAtMost(maxZoomRatio)
            else -> (zoomRatio + 1f).coerceAtMost(maxZoomRatio)
        }
        setZoomRatio(next)
    }

    fun zoomOut() {
        val next = when {
            zoomRatio > 2.01f -> (zoomRatio - 1f).coerceAtLeast(minZoomRatio)
            zoomRatio > 1.01f -> (zoomRatio - 0.5f).coerceAtLeast(1f.coerceAtLeast(minZoomRatio))
            else -> minZoomRatio
        }
        setZoomRatio(next)
    }

    fun resetZoom() {
        setZoomRatio(1f.coerceIn(minZoomRatio, maxZoomRatio))
    }
}

@Composable
fun rememberCameraCaptureController(): CameraCaptureController = remember {
    CameraCaptureController()
}

@Composable
fun CameraPreviewPane(
    controller: CameraCaptureController,
    isFlashEnabled: Boolean,
    isFrontCamera: Boolean,
    onPhotoCaptured: (Bitmap) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val currentOnPhotoCaptured by rememberUpdatedState(onPhotoCaptured)
    val currentOnCameraError by rememberUpdatedState(onCameraError)
    val currentIsFront by rememberUpdatedState(isFrontCamera)

    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var focusTriggerId by remember { mutableIntStateOf(0) }
    val bindingToken = remember { Any() }
    var boundProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var boundPreview by remember { mutableStateOf<Preview?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    LaunchedEffect(isFlashEnabled, isFrontCamera) {
        imageCapture.flashMode = if (isFlashEnabled && !isFrontCamera) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    DisposableEffect(activeCamera, lifecycleOwner) {
        val cam = activeCamera
        if (cam == null) {
            onDispose {}
        } else {
            val observer = Observer<ZoomState> { state ->
                controller.minZoomRatio = state.minZoomRatio
                controller.maxZoomRatio = state.maxZoomRatio
                controller.zoomRatio = state.zoomRatio
            }
            cam.cameraInfo.zoomState.observe(lifecycleOwner, observer)
            onDispose {
                cam.cameraInfo.zoomState.removeObserver(observer)
            }
        }
    }

    LaunchedEffect(lifecycleOwner, isFrontCamera) {
        controller.activeBindingToken = bindingToken
        controller.isReady = false
        controller.setZoomRatioAction = null
        activeCamera = null
        if (controller.boundLensIsFront != null && controller.boundLensIsFront != isFrontCamera) {
            controller.desiredZoomRatio = null
        }
        controller.boundLensIsFront = isFrontCamera
        try {
            val cameraProvider = suspendCancellableCoroutine<ProcessCameraProvider> { continuation ->
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener(
                    {
                        if (!continuation.isActive) return@addListener
                        try {
                            continuation.resume(future.get())
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to retrieve ProcessCameraProvider", e)
                            currentOnCameraError("无法初始化相机，请从相册选照片。")
                            continuation.cancel(e)
                        }
                    },
                    ContextCompat.getMainExecutor(context)
                )
            }

            val cameraSelector = if (isFrontCamera && cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            cameraProvider.unbindAll()
            val camera = cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture
            )
            boundProvider = cameraProvider
            boundPreview = preview
            activeCamera = camera

            controller.setZoomRatioAction = { targetZoom ->
                camera.cameraControl.setZoomRatio(targetZoom)
            }

            controller.desiredZoomRatio?.let { savedZoom ->
                val zoomState = camera.cameraInfo.zoomState.value
                val minZ = zoomState?.minZoomRatio ?: 1f
                val maxZ = zoomState?.maxZoomRatio ?: 1f
                val restored = savedZoom.coerceIn(minZ, maxZ)
                controller.desiredZoomRatio = restored
                if (restored != (zoomState?.zoomRatio ?: 1f)) {
                    camera.cameraControl.setZoomRatio(restored)
                }
            }

            val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
            var isPinching = false
            var downX = 0f
            var downY = 0f

            val scaleGestureDetector = ScaleGestureDetector(
                context,
                object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                        isPinching = true
                        return true
                    }

                    override fun onScale(detector: ScaleGestureDetector): Boolean {
                        val zoomState = camera.cameraInfo.zoomState.value
                        val currentZoom = zoomState?.zoomRatio ?: controller.zoomRatio
                        val minZoom = zoomState?.minZoomRatio ?: 1f
                        val maxZoom = zoomState?.maxZoomRatio ?: 1f
                        val targetZoom = (currentZoom * detector.scaleFactor).coerceIn(minZoom, maxZoom)
                        controller.desiredZoomRatio = targetZoom
                        camera.cameraControl.setZoomRatio(targetZoom)
                        return true
                    }
                }
            )

            previewView.setOnTouchListener { view, event ->
                scaleGestureDetector.onTouchEvent(event)
                if (event.pointerCount > 1) {
                    isPinching = true
                }

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        isPinching = false
                        downX = event.x
                        downY = event.y
                    }
                    MotionEvent.ACTION_UP -> {
                        val moved = hypot(event.x - downX, event.y - downY)
                        if (!isPinching && !scaleGestureDetector.isInProgress && moved <= touchSlop) {
                            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                            val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            camera.cameraControl.startFocusAndMetering(action)
                            focusPoint = Offset(event.x, event.y)
                            focusTriggerId += 1
                            view.performClick()
                        }
                        isPinching = false
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        isPinching = false
                    }
                }
                true
            }

            controller.captureAction = {
                imageCapture.takePicture(
                    ContextCompat.getMainExecutor(context),
                    object : ImageCapture.OnImageCapturedCallback() {
                        override fun onCaptureSuccess(image: ImageProxy) {
                            coroutineScope.launch {
                                try {
                                    val bitmap = ImageProcessor.imageProxyToBitmap(
                                        imageProxy = image,
                                        mirrorHorizontally = currentIsFront
                                    )
                                    currentOnPhotoCaptured(bitmap)
                                } catch (e: Exception) {
                                    Log.e(TAG, "Failed to process captured frame", e)
                                    currentOnCameraError("照片处理失败，请重试。")
                                } finally {
                                    image.close()
                                }
                            }
                        }

                        override fun onError(exception: ImageCaptureException) {
                            Log.e(TAG, "Image capture failed", exception)
                            currentOnCameraError("拍照失败，请重试。")
                        }
                    }
                )
            }
            controller.isReady = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Camera binding failed", e)
            if (controller.activeBindingToken === bindingToken) {
                controller.isReady = false
                controller.setZoomRatioAction = null
            }
            activeCamera = null
            currentOnCameraError("相机暂不可用，可从左下角相册选照片。")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (controller.activeBindingToken === bindingToken) {
                controller.captureAction = null
                controller.setZoomRatioAction = null
                controller.isReady = false
                controller.activeBindingToken = null
            }
            activeCamera = null
            val preview = boundPreview
            val provider = boundProvider
            if (provider != null && preview != null) {
                runCatching {
                    provider.unbind(preview, imageCapture)
                }
            }
            boundPreview = null
            boundProvider = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        FocusRingOverlay(
            focusPoint = focusPoint,
            triggerId = focusTriggerId
        )
    }
}

@Composable
fun FocusRingOverlay(
    focusPoint: Offset?,
    triggerId: Int,
    modifier: Modifier = Modifier
) {
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(triggerId) {
        if (triggerId > 0 && focusPoint != null) {
            isVisible = true
            delay(750L)
            isVisible = false
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (isVisible && focusPoint != null) 0.92f else 0f,
        animationSpec = tween(durationMillis = if (isVisible) 120 else 240),
        label = "focus_ring_alpha"
    )
    val scale by animateFloatAsState(
        targetValue = if (isVisible && focusPoint != null) 1f else 1.25f,
        animationSpec = tween(durationMillis = 180),
        label = "focus_ring_scale"
    )

    if (focusPoint != null && alpha > 0.01f) {
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .testTag("focus_ring_overlay")
        ) {
            val radius = 26.dp.toPx() * scale
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = radius,
                center = focusPoint,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.45f),
                radius = 4.dp.toPx(),
                center = focusPoint
            )
        }
    }
}
