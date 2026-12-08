package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CatAssessUiState
import com.example.model.MoodTone
import com.example.ui.components.AssessmentResultSheet
import com.example.ui.components.AuraAnalyzingCard
import com.example.ui.components.AuraBackdrop
import com.example.ui.components.AuraCameraControlsDock
import com.example.ui.components.AuraErrorRecoveryCard
import com.example.ui.components.AuraTopBar
import com.example.ui.components.CameraPreviewPane
import com.example.ui.components.CapturedHeroPortrait
import com.example.ui.components.SoftViewfinderFrame
import com.example.ui.components.ViewfinderHintBar
import com.example.ui.components.rememberCameraCaptureController
import com.example.viewmodel.CatAssessViewModel

@Composable
fun CatAssessScreen(
    viewModel: CatAssessViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFlashEnabled by viewModel.isFlashEnabled.collectAsStateWithLifecycle()
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasRequestedPermissionOnce by rememberSaveable { mutableStateOf(false) }
    var cameraErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val cameraController = rememberCameraCaptureController()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasCameraPermission) {
                    cameraErrorMessage = null
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedPermissionOnce = true
        hasCameraPermission = granted
        if (granted) {
            cameraErrorMessage = null
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !hasRequestedPermissionOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.analyzeUri(context, uri)
        }
    }

    val launchGalleryPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    if (uiState is CatAssessUiState.Result || uiState is CatAssessUiState.Error) {
        BackHandler {
            viewModel.resetToPreview()
        }
    }

    val activeMoodTone: MoodTone? = when (val state = uiState) {
        is CatAssessUiState.Result -> state.assessment.moodTone
        is CatAssessUiState.Error -> MoodTone.CONCERN
        else -> null
    }

    Box(modifier = modifier.fillMaxSize()) {
        AuraBackdrop(
            moodTone = activeMoodTone,
            isBreathing = uiState is CatAssessUiState.Analyzing
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                val isWideScreen = maxWidth >= 600.dp

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AuraTopBar()

                    AnimatedContent(
                        targetState = uiState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        transitionSpec = {
                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                fadeOut(animationSpec = tween(180))
                        },
                        label = "main_stage_transition"
                    ) { state ->
                        when (state) {
                            is CatAssessUiState.Previewing -> {
                                val permanentlyDenied = hasRequestedPermissionOnce &&
                                    !hasCameraPermission &&
                                    (context as? android.app.Activity)?.let { activity ->
                                        !ActivityCompat.shouldShowRequestPermissionRationale(
                                            activity,
                                            Manifest.permission.CAMERA
                                        )
                                    } == true

                                val isCameraActive = hasCameraPermission && cameraErrorMessage == null
                                val placeholderMessage = when {
                                    cameraErrorMessage != null -> cameraErrorMessage!!
                                    permanentlyDenied -> stringResource(R.string.viewfinder_settings_prompt)
                                    else -> stringResource(R.string.viewfinder_permission_prompt)
                                }

                                val onCameraActionClick = {
                                    when {
                                        isCameraActive -> {
                                            if (cameraController.isReady) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                cameraController.capture()
                                            }
                                        }
                                        cameraErrorMessage != null -> {
                                            cameraErrorMessage = null
                                        }
                                        permanentlyDenied -> {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null)
                                            )
                                            context.startActivity(intent)
                                        }
                                        else -> {
                                            permissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                }

                                val isShutterEnabled = !isCameraActive || cameraController.isReady
                                val canSwitchLens = isCameraActive && cameraController.isReady

                                if (isWideScreen) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .fillMaxHeight(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            ViewfinderHintBar()

                                            SoftViewfinderFrame(
                                                isCameraActive = isCameraActive,
                                                isFlashEnabled = isFlashEnabled,
                                                isFrontCamera = isFrontCamera,
                                                placeholderMessage = placeholderMessage,
                                                onToggleFlash = { viewModel.toggleFlash() },
                                                canZoom = cameraController.canZoom,
                                                zoomRatio = cameraController.zoomRatio,
                                                minZoomRatio = cameraController.minZoomRatio,
                                                maxZoomRatio = cameraController.maxZoomRatio,
                                                onZoomIn = { cameraController.zoomIn() },
                                                onZoomOut = { cameraController.zoomOut() },
                                                onResetZoom = { cameraController.resetZoom() },
                                                cameraContent = {
                                                    CameraPreviewPane(
                                                        controller = cameraController,
                                                        isFlashEnabled = isFlashEnabled,
                                                        isFrontCamera = isFrontCamera,
                                                        onPhotoCaptured = { bitmap -> viewModel.analyzeBitmap(bitmap) },
                                                        onCameraError = { msg -> cameraErrorMessage = msg }
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(1f)
                                            )
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(0.8f)
                                                .fillMaxHeight(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AuraCameraControlsDock(
                                                isShutterEnabled = isShutterEnabled,
                                                canSwitchLens = canSwitchLens,
                                                onShutterClick = onCameraActionClick,
                                                onPickPhotoClick = launchGalleryPicker,
                                                onToggleLens = { viewModel.toggleCameraLens() }
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ViewfinderHintBar()

                                        SoftViewfinderFrame(
                                            isCameraActive = isCameraActive,
                                            isFlashEnabled = isFlashEnabled,
                                            isFrontCamera = isFrontCamera,
                                            placeholderMessage = placeholderMessage,
                                            onToggleFlash = { viewModel.toggleFlash() },
                                            canZoom = cameraController.canZoom,
                                            zoomRatio = cameraController.zoomRatio,
                                            minZoomRatio = cameraController.minZoomRatio,
                                            maxZoomRatio = cameraController.maxZoomRatio,
                                            onZoomIn = { cameraController.zoomIn() },
                                            onZoomOut = { cameraController.zoomOut() },
                                            onResetZoom = { cameraController.resetZoom() },
                                            cameraContent = {
                                                CameraPreviewPane(
                                                    controller = cameraController,
                                                    isFlashEnabled = isFlashEnabled,
                                                    isFrontCamera = isFrontCamera,
                                                    onPhotoCaptured = { bitmap -> viewModel.analyzeBitmap(bitmap) },
                                                    onCameraError = { msg -> cameraErrorMessage = msg }
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .widthIn(max = 560.dp)
                                                .weight(1f)
                                        )

                                        AuraCameraControlsDock(
                                            isShutterEnabled = isShutterEnabled,
                                            canSwitchLens = canSwitchLens,
                                            onShutterClick = onCameraActionClick,
                                            onPickPhotoClick = launchGalleryPicker,
                                            onToggleLens = { viewModel.toggleCameraLens() },
                                            modifier = Modifier
                                                .widthIn(max = 480.dp)
                                                .padding(top = 4.dp)
                                        )
                                    }
                                }
                            }

                            is CatAssessUiState.Analyzing -> {
                                if (isWideScreen) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CapturedHeroPortrait(
                                            bitmap = state.capturedBitmap,
                                            isScanning = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(0.86f)
                                        )
                                        Box(
                                            modifier = Modifier.weight(1f),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AuraAnalyzingCard()
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(20.dp)
                                    ) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        CapturedHeroPortrait(
                                            bitmap = state.capturedBitmap,
                                            isScanning = true,
                                            modifier = Modifier
                                                .widthIn(max = 360.dp)
                                                .fillMaxWidth(0.76f)
                                                .weight(1f)
                                        )
                                        AuraAnalyzingCard(
                                            modifier = Modifier.widthIn(max = 520.dp)
                                        )
                                    }
                                }
                            }

                            is CatAssessUiState.Result -> {
                                if (isWideScreen) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(0.85f)
                                                .fillMaxHeight(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CapturedHeroPortrait(
                                                bitmap = state.capturedBitmap,
                                                isScanning = false,
                                                modifier = Modifier
                                                    .widthIn(max = 360.dp)
                                                    .fillMaxWidth(0.85f)
                                                    .aspectRatio(1f)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1.15f)
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            AssessmentResultSheet(
                                                assessment = state.assessment,
                                                isSaved = state.isSaved,
                                                onRetakeClick = { viewModel.resetToPreview() },
                                                onSaveClick = { viewModel.saveCurrentRecord(context) },
                                                onShareClick = {
                                                    viewModel.shareCurrentResult(context) { chooserIntent ->
                                                        context.startActivity(chooserIntent)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState()),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        CapturedHeroPortrait(
                                            bitmap = state.capturedBitmap,
                                            isScanning = false,
                                            modifier = Modifier
                                                .widthIn(max = 220.dp)
                                                .fillMaxWidth(0.56f)
                                                .aspectRatio(1f)
                                        )

                                        AssessmentResultSheet(
                                            assessment = state.assessment,
                                            isSaved = state.isSaved,
                                            onRetakeClick = { viewModel.resetToPreview() },
                                            onSaveClick = { viewModel.saveCurrentRecord(context) },
                                            onShareClick = {
                                                viewModel.shareCurrentResult(context) { chooserIntent ->
                                                    context.startActivity(chooserIntent)
                                                }
                                            },
                                            modifier = Modifier.widthIn(max = 540.dp)
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }
                            }

                            is CatAssessUiState.Error -> {
                                val bitmap = state.capturedBitmap
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    if (bitmap != null) {
                                        CapturedHeroPortrait(
                                            bitmap = bitmap,
                                            isScanning = false,
                                            modifier = Modifier
                                                .widthIn(max = 220.dp)
                                                .fillMaxWidth(0.54f)
                                                .aspectRatio(1f)
                                        )
                                        Spacer(modifier = Modifier.height(18.dp))
                                    }
                                    AuraErrorRecoveryCard(
                                        message = state.message,
                                        canRetry = bitmap != null,
                                        onRetry = { viewModel.retryLast() },
                                        onBackToCamera = { viewModel.resetToPreview() },
                                        modifier = Modifier.widthIn(max = 500.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            toastMessage?.let { message ->
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.inverseSurface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.testTag("floating_toast_pill")
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}
