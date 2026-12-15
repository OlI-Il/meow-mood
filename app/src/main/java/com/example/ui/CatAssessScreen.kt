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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.foundation.layout.size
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
import com.example.ui.components.DeleteRecordConfirmDialog
import com.example.ui.components.FullPhotoPreviewDialog
import com.example.ui.components.HistoryListPane
import com.example.ui.components.HistoryPageHeader
import com.example.ui.components.MissingHistoryPhotoCard
import com.example.ui.components.SoftViewfinderFrame
import com.example.ui.components.ViewfinderHintBar
import com.example.ui.components.rememberCameraCaptureController
import com.example.util.CalendarYearMonth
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
    var displayedCalendarMonth by remember { mutableStateOf(CalendarYearMonth.current()) }
    var selectedCalendarDay by remember { mutableStateOf<Int?>(null) }
    var savedPolaroidRecordId by rememberSaveable { mutableStateOf<String?>(null) }
    var savedPolaroidIndex by rememberSaveable { mutableIntStateOf(-1) }
    var showHistoryDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        if (uiState !is CatAssessUiState.HistoryDetail) {
            showHistoryDeleteDialog = false
        }
    }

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

    when (uiState) {
        is CatAssessUiState.Analyzing -> {
            BackHandler {
                viewModel.cancelAnalysis()
            }
        }
        is CatAssessUiState.Result,
        is CatAssessUiState.Error,
        is CatAssessUiState.HistoryList -> {
            BackHandler {
                viewModel.resetToPreview()
            }
        }
        is CatAssessUiState.HistoryDetail -> {
            BackHandler {
                viewModel.backFromHistoryDetail()
            }
        }
        is CatAssessUiState.Previewing -> Unit
    }

    val activeMoodTone: MoodTone? = when (val state = uiState) {
        is CatAssessUiState.Result -> state.assessment.moodTone
        is CatAssessUiState.HistoryDetail -> state.record.assessment.moodTone
        is CatAssessUiState.Error -> MoodTone.CONCERN
        else -> null
    }

    val isHistoryList = uiState is CatAssessUiState.HistoryList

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
                    .padding(
                        horizontal = if (isHistoryList) 0.dp else 20.dp,
                        vertical = 12.dp
                    )
            ) {
                val isWideScreen = maxWidth >= 600.dp

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (uiState) {
                        is CatAssessUiState.HistoryList -> {
                            HistoryPageHeader(
                                title = stringResource(R.string.history_title),
                                onBackClick = { viewModel.resetToPreview() },
                                backButtonTestTag = "history_back_button",
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                        is CatAssessUiState.HistoryDetail -> {
                            val aura = com.example.ui.theme.FelineAuraTheme.colors
                            HistoryPageHeader(
                                title = stringResource(R.string.history_detail_title),
                                onBackClick = { viewModel.backFromHistoryDetail() },
                                backButtonTestTag = "history_detail_back_button",
                                trailingAction = {
                                    IconButton(
                                        onClick = { showHistoryDeleteDialog = true },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("history_delete_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = aura.concernContent,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            )
                        }
                        else -> {
                            AuraTopBar(
                                showHistoryAction = uiState !is CatAssessUiState.Analyzing,
                                onHistoryClick = {
                                    displayedCalendarMonth = CalendarYearMonth.current()
                                    selectedCalendarDay = null
                                    savedPolaroidRecordId = null
                                    savedPolaroidIndex = -1
                                    viewModel.openHistory(context)
                                }
                            )
                        }
                    }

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
                                val placeholderActionLabel = when {
                                    cameraErrorMessage != null -> stringResource(R.string.action_retry)
                                    permanentlyDenied -> stringResource(R.string.action_open_settings)
                                    else -> stringResource(R.string.action_grant_camera)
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
                                            if (isCameraActive) {
                                                ViewfinderHintBar()
                                            }

                                            SoftViewfinderFrame(
                                                isCameraActive = isCameraActive,
                                                isFlashEnabled = isFlashEnabled,
                                                isFrontCamera = isFrontCamera,
                                                placeholderMessage = placeholderMessage,
                                                placeholderActionLabel = placeholderActionLabel,
                                                onPlaceholderActionClick = onCameraActionClick,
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
                                                        onPhotoCaptured = { bitmap -> viewModel.analyzeBitmap(bitmap, context) },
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
                                        if (isCameraActive) {
                                            ViewfinderHintBar()
                                        }

                                        SoftViewfinderFrame(
                                            isCameraActive = isCameraActive,
                                            isFlashEnabled = isFlashEnabled,
                                            isFrontCamera = isFrontCamera,
                                            placeholderMessage = placeholderMessage,
                                            placeholderActionLabel = placeholderActionLabel,
                                            onPlaceholderActionClick = onCameraActionClick,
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
                                                    onPhotoCaptured = { bitmap -> viewModel.analyzeBitmap(bitmap, context) },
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
                                            AuraAnalyzingCard(
                                                onCancelClick = { viewModel.cancelAnalysis() }
                                            )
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
                                                .widthIn(max = 520.dp)
                                                .fillMaxWidth()
                                                .weight(1f)
                                                .testTag("analyzing_hero_photo")
                                        )
                                        AuraAnalyzingCard(
                                            onCancelClick = { viewModel.cancelAnalysis() },
                                            modifier = Modifier.widthIn(max = 520.dp)
                                        )
                                    }
                                }
                            }

                            is CatAssessUiState.Result -> {
                                var showFullPhoto by remember(state.capturedBitmap) { mutableStateOf(false) }
                                val hasValidCatResult = state.assessment.isCatDetected
                                val moodBadge = remember(state.assessment, hasValidCatResult) {
                                    if (hasValidCatResult) {
                                        state.assessment.catMonologue.trim().takeIf { it.isNotBlank() }
                                    } else {
                                        null
                                    }
                                }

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
                                                moodTone = if (hasValidCatResult) state.assessment.moodTone else null,
                                                moodBadgeText = moodBadge,
                                                onClick = { showFullPhoto = true },
                                                modifier = Modifier
                                                    .widthIn(max = 420.dp)
                                                    .fillMaxWidth(0.92f)
                                                    .aspectRatio(1f)
                                            )
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1.15f)
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState())
                                                .padding(vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            AssessmentResultSheet(
                                                assessment = state.assessment,
                                                onRetakeClick = { viewModel.resetToPreview() },
                                                onSaveImageClick = { viewModel.saveCurrentResultCard(context) },
                                                onShareClick = {
                                                    viewModel.shareCurrentResult(context) { chooserIntent ->
                                                        context.startActivity(chooserIntent)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    val portraitScrollState = rememberScrollState()
                                    val photoAspect = remember(state.capturedBitmap) {
                                        val h = state.capturedBitmap.height.coerceAtLeast(1)
                                        (state.capturedBitmap.width.toFloat() / h).coerceIn(0.75f, 1.5f)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(portraitScrollState),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        CapturedHeroPortrait(
                                            bitmap = state.capturedBitmap,
                                            isScanning = false,
                                            moodTone = if (hasValidCatResult) state.assessment.moodTone else null,
                                            moodBadgeText = moodBadge,
                                            onClick = { showFullPhoto = true },
                                            modifier = Modifier
                                                .widthIn(max = 540.dp)
                                                .fillMaxWidth()
                                                .aspectRatio(photoAspect)
                                        )

                                        AssessmentResultSheet(
                                            assessment = state.assessment,
                                            onRetakeClick = { viewModel.resetToPreview() },
                                            onSaveImageClick = { viewModel.saveCurrentResultCard(context) },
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

                                if (showFullPhoto) {
                                    FullPhotoPreviewDialog(
                                        bitmap = state.capturedBitmap,
                                        onDismiss = { showFullPhoto = false }
                                    )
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
                                        onRetry = { viewModel.retryLast(context) },
                                        onBackToCamera = { viewModel.resetToPreview() },
                                        modifier = Modifier.widthIn(max = 500.dp)
                                    )
                                }
                            }

                            is CatAssessUiState.HistoryList -> {
                                HistoryListPane(
                                    records = state.records,
                                    isLoading = state.isLoading,
                                    viewMode = state.viewMode,
                                    onViewModeChange = { mode -> viewModel.setHistoryViewMode(mode) },
                                    displayedCalendarMonth = displayedCalendarMonth,
                                    selectedCalendarDay = selectedCalendarDay,
                                    onCalendarMonthChange = { month -> displayedCalendarMonth = month },
                                    onCalendarDaySelect = { day -> selectedCalendarDay = day },
                                    focusRecordId = savedPolaroidRecordId,
                                    focusFallbackIndex = savedPolaroidIndex,
                                    onPolaroidFocusChange = { recordId, index ->
                                        savedPolaroidRecordId = recordId
                                        savedPolaroidIndex = index
                                    },
                                    onRecordClick = { record ->
                                        val recordIdx = state.records
                                            .indexOfFirst { it.id == record.id }
                                        if (recordIdx >= 0) {
                                            savedPolaroidRecordId = record.id
                                            savedPolaroidIndex = recordIdx
                                        }
                                        viewModel.openHistoryDetail(record)
                                    }
                                )
                            }

                            is CatAssessUiState.HistoryDetail -> {
                                var showFullPhoto by remember(state.record.id) { mutableStateOf(false) }
                                val moodBadge = remember(state.record.assessment) {
                                    state.record.assessment.catMonologue.trim().takeIf { it.isNotBlank() }
                                }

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
                                            val photo = state.photoBitmap
                                            if (photo != null) {
                                                CapturedHeroPortrait(
                                                    bitmap = photo,
                                                    isScanning = false,
                                                    moodTone = state.record.assessment.moodTone,
                                                    moodBadgeText = moodBadge,
                                                    onClick = { showFullPhoto = true },
                                                    modifier = Modifier
                                                        .widthIn(max = 420.dp)
                                                        .fillMaxWidth(0.92f)
                                                        .aspectRatio(1f)
                                                )
                                            } else {
                                                MissingHistoryPhotoCard(
                                                    modifier = Modifier
                                                        .widthIn(max = 420.dp)
                                                        .fillMaxWidth(0.92f)
                                                        .aspectRatio(1f)
                                                )
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1.15f)
                                                .fillMaxHeight()
                                                .verticalScroll(rememberScrollState())
                                                .padding(vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            AssessmentResultSheet(
                                                assessment = state.record.assessment,
                                                onRetakeClick = {},
                                                onSaveImageClick = { viewModel.saveHistoryDetailCard(context) },
                                                onShareClick = {
                                                    viewModel.shareHistoryDetail(context) { chooserIntent ->
                                                        context.startActivity(chooserIntent)
                                                    }
                                                },
                                                isHistoryDetail = true,
                                                canShare = state.photoBitmap != null
                                            )
                                        }
                                    }
                                } else {
                                    val portraitScrollState = rememberScrollState()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(portraitScrollState),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(18.dp)
                                    ) {
                                        val photo = state.photoBitmap
                                        if (photo != null) {
                                            val photoAspect = remember(photo) {
                                                val h = photo.height.coerceAtLeast(1)
                                                (photo.width.toFloat() / h).coerceIn(0.75f, 1.5f)
                                            }
                                            CapturedHeroPortrait(
                                                bitmap = photo,
                                                isScanning = false,
                                                moodTone = state.record.assessment.moodTone,
                                                moodBadgeText = moodBadge,
                                                onClick = { showFullPhoto = true },
                                                modifier = Modifier
                                                    .widthIn(max = 540.dp)
                                                    .fillMaxWidth()
                                                    .aspectRatio(photoAspect)
                                            )
                                        } else {
                                            MissingHistoryPhotoCard(
                                                modifier = Modifier
                                                    .widthIn(max = 540.dp)
                                                    .fillMaxWidth()
                                                    .aspectRatio(4f / 3f)
                                            )
                                        }

                                        AssessmentResultSheet(
                                            assessment = state.record.assessment,
                                            onRetakeClick = {},
                                            onSaveImageClick = { viewModel.saveHistoryDetailCard(context) },
                                            onShareClick = {
                                                viewModel.shareHistoryDetail(context) { chooserIntent ->
                                                    context.startActivity(chooserIntent)
                                                }
                                            },
                                            isHistoryDetail = true,
                                            canShare = state.photoBitmap != null,
                                            modifier = Modifier.widthIn(max = 540.dp)
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))
                                    }
                                }

                                val previewPhoto = state.photoBitmap
                                if (showFullPhoto && previewPhoto != null) {
                                    FullPhotoPreviewDialog(
                                        bitmap = previewPhoto,
                                        onDismiss = { showFullPhoto = false }
                                    )
                                }

                                if (showHistoryDeleteDialog) {
                                    DeleteRecordConfirmDialog(
                                        onConfirm = {
                                            showHistoryDeleteDialog = false
                                            viewModel.deleteHistoryRecord(context, state.record)
                                        },
                                        onDismiss = { showHistoryDeleteDialog = false }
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
