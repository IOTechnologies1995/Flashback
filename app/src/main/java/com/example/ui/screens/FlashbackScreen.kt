package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.repository.HistoricalArchiveRepository
import com.example.model.ArchiveFeedState
import com.example.model.EraFilter
import com.example.model.TemporalOverlayMode
import com.example.ui.components.AiChronicleSheet
import com.example.ui.components.ArchiveRecordInspectorSheet
import com.example.ui.components.CameraFrameCapturer
import com.example.ui.components.CompassTapeHud
import com.example.ui.components.DejaVuTemporalWindow
import com.example.ui.components.LiveCameraBackdrop
import com.example.ui.components.NearbyArchivesSheet
import com.example.ui.components.RelocateSheet
import com.example.ui.components.TemporalReticleAndPinsLayer
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.ArchiveEmerald
import com.example.ui.theme.ChronoCyan
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElevatedConsole
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MistSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RimBorder
import com.example.ui.theme.SlateOptical
import com.example.ui.theme.TemporalAmber
import com.example.viewmodel.FlashbackUiState
import com.example.viewmodel.FlashbackViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun FlashbackScreen(
    viewModel: FlashbackViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val frameCapturer = remember { CameraFrameCapturer() }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val cameraGranted = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val locationGranted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        viewModel.updatePermissions(cameraGranted, locationGranted)
        if (!cameraGranted && !locationGranted) {
            viewModel.enterWithoutCamera()
        }
    }

    LaunchedEffect(Unit) {
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val loc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (cam || loc) {
            viewModel.updatePermissions(cam, loc)
        }
    }

    // Close active overlay window on hardware Back press
    BackHandler(enabled = uiState.activeOverlayPhoto != null) {
        viewModel.selectOverlayPhoto(null)
    }

    if (!uiState.hasEnteredExperience) {
        TemporalPortalOnboarding(
            onActivateLens = {
                permissionsLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onExploreWithoutCamera = {
                viewModel.enterWithoutCamera()
            }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // 1. Live CameraX Viewfinder (or atmospheric fallback) with manual compass pan gesture
        val allowHorizontalPan = uiState.activeOverlayPhoto == null ||
            uiState.preferences.overlayMode != TemporalOverlayMode.SPLIT_WIPE

        LiveCameraBackdrop(
            cameraPermissionGranted = uiState.cameraPermissionGranted,
            frameCapturer = frameCapturer,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (allowHorizontalPan) {
                        Modifier.pointerInput(Unit) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                change.consume()
                                // Dragging left turns viewport right (+degrees), natural 360 panning
                                viewModel.panHeadingManually(-dragAmount * 0.16f)
                            }
                        }
                    } else {
                        Modifier
                    }
                )
        )

        // Subtle atmospheric edge gradients for crisp HUD legibility over bright daylight scenes
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(ObsidianVoid.copy(alpha = 0.85f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.92f))
                    )
                )
        )

        // 2. Floating AR Spatial Archival Pins & Center Temporal Aperture Reticle
        TemporalReticleAndPinsLayer(
            pins = uiState.projectedPins,
            lockedCenterPin = uiState.lockedCenterPin,
            hasActiveOverlay = uiState.activeOverlayPhoto != null,
            onSelectPin = { photo -> viewModel.selectOverlayPhoto(photo) }
        )

        // 3. Deja Vu Temporal Window Overlay (Portal / Ghost Blend / Split Time Wipe)
        uiState.activeOverlayPhoto?.let { activePhoto ->
            DejaVuTemporalWindow(
                photo = activePhoto,
                mode = uiState.preferences.overlayMode,
                opacity = uiState.preferences.overlayOpacity,
                sepiaTintEnabled = uiState.preferences.sepiaTintEnabled,
                splitWipeFraction = uiState.splitWipeFraction,
                onSplitWipeChange = viewModel::updateSplitWipe,
                onInspectPhoto = { viewModel.setInspectorSheetVisible(true) },
                onCloseWindow = { viewModel.selectOverlayPhoto(null) }
            )
        }

        // 4. Top Telemetry HUD (Location Pill + Live 360° Compass Tape + Heading/Archive Status)
        TopTelemetryHud(
            uiState = uiState,
            onOpenRelocate = { viewModel.setRelocateSheetVisible(true) },
            onResetManualHeading = { viewModel.resetManualHeading() },
            onRetryScan = { viewModel.retryArchiveScan() },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        // 5. Center-Lock Prompt or Empty-Sector AI Fallback Banner
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 178.dp, start = 16.dp, end = 16.dp)
                .navigationBarsPadding()
        ) {
            val locked = uiState.lockedCenterPin
            val isEmptySector = uiState.archiveFeedState is ArchiveFeedState.Empty ||
                (uiState.archiveFeedState is ArchiveFeedState.Loaded && uiState.filteredPhotos.isEmpty())

            AnimatedVisibility(
                visible = uiState.activeOverlayPhoto == null && locked != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                locked?.let { pin ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = AmberContainer.copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, AmberBright),
                        modifier = Modifier
                            .clickable { viewModel.selectOverlayPhoto(pin.photo) }
                            .testTag("center_lock_open_window_chip")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = AmberBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "LOCKED: ${pin.photo.year ?: "ARCHIVE"} · Open Temporal Window",
                                style = MaterialTheme.typography.labelLarge,
                                color = AmberBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.activeOverlayPhoto == null && locked == null && isEmptySector,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SlateOptical.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ChronoCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .clickable {
                            val frame = frameCapturer.captureScaledBitmap()
                            viewModel.triggerAiHistoricalReconstruction(frame)
                        }
                        .testTag("no_archive_ai_fallback_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = ChronoCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.label_no_archives_found),
                                style = MaterialTheme.typography.titleSmall,
                                color = ParchmentInk
                            )
                            Text(
                                text = "Tap to synthesize a contextual AI historical view of your surroundings",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSlate
                            )
                        }
                    }
                }
            }
        }

        // 6. Bottom Temporal Console Dock
        BottomTemporalConsole(
            uiState = uiState,
            onEraSelected = viewModel::setEraFilter,
            onModeSelected = viewModel::updateOverlayMode,
            onOpacityChange = viewModel::updateOverlayOpacity,
            onToggleSepia = viewModel::toggleSepiaTint,
            onOpenArchives = { viewModel.setArchiveDrawerVisible(true) },
            onTriggerAi = {
                val frame = frameCapturer.captureScaledBitmap()
                viewModel.triggerAiHistoricalReconstruction(frame)
            },
            onOpenRelocate = { viewModel.setRelocateSheetVisible(true) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
        )
    }

    // Modal Sheets
    if (uiState.showArchiveDrawer) {
        NearbyArchivesSheet(
            placeName = uiState.currentLocation?.placeName ?: "Current Area",
            feedState = uiState.archiveFeedState,
            filteredPhotos = uiState.filteredPhotos,
            onSelectPhoto = viewModel::selectOverlayPhoto,
            onTriggerAiChronicle = {
                viewModel.setArchiveDrawerVisible(false)
                val frame = frameCapturer.captureScaledBitmap()
                viewModel.triggerAiHistoricalReconstruction(frame)
            },
            onRetry = viewModel::retryArchiveScan,
            onDismiss = { viewModel.setArchiveDrawerVisible(false) }
        )
    }

    if (uiState.showInspectorSheet && uiState.activeOverlayPhoto != null) {
        ArchiveRecordInspectorSheet(
            photo = uiState.activeOverlayPhoto!!,
            onDismiss = { viewModel.setInspectorSheetVisible(false) }
        )
    }

    if (uiState.showAiChronicleSheet) {
        AiChronicleSheet(
            aiState = uiState.aiState,
            onRetry = {
                val frame = frameCapturer.captureScaledBitmap()
                viewModel.triggerAiHistoricalReconstruction(frame)
            },
            onDismiss = { viewModel.setAiChronicleSheetVisible(false) }
        )
    }

    if (uiState.showRelocateSheet) {
        RelocateSheet(
            searchQuery = uiState.locationSearchQuery,
            searchResults = uiState.locationSearchResults,
            isSearching = uiState.isSearchingLocations,
            locationPermissionGranted = uiState.locationPermissionGranted,
            presets = viewModel.historicalPresets,
            onQueryChange = viewModel::updateLocationSearchQuery,
            onSelectCoordinates = { lat, lon -> viewModel.selectCoordinates(lat, lon, isLiveGps = false) },
            onUseLiveGps = viewModel::fetchLiveGpsLocation,
            onDismiss = { viewModel.setRelocateSheetVisible(false) }
        )
    }
}

@Composable
private fun TopTelemetryHud(
    uiState: FlashbackUiState,
    onOpenRelocate: () -> Unit,
    onResetManualHeading: () -> Unit,
    onRetryScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headingInt = uiState.effectiveHeading.roundToInt() % 360
    val cardinal = HistoricalArchiveRepository.cardinalDirection(uiState.effectiveHeading)
    val archiveBearings = remember(uiState.filteredPhotos) {
        uiState.filteredPhotos.mapNotNull { it.bearingDegrees }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Location & Signal Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateOptical.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, RimBorder),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clickable(onClick = onOpenRelocate)
                    .testTag("top_location_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.currentLocation?.isLiveGps == true) {
                            Icons.Default.MyLocation
                        } else {
                            Icons.Default.LocationOn
                        },
                        contentDescription = stringResource(R.string.cd_relocate),
                        tint = if (uiState.currentLocation?.isLiveGps == true) ArchiveEmerald else TemporalAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = uiState.currentLocation?.placeName ?: "Locating sector…",
                        style = MaterialTheme.typography.titleSmall,
                        color = ParchmentInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Heading & Archive Count Pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianVoid.copy(alpha = 0.82f),
                border = BorderStroke(1.dp, ChronoCyan.copy(alpha = 0.55f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (uiState.archiveFeedState is ArchiveFeedState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = TemporalAmber
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = "%03d° %s".format(headingInt, cardinal),
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronoCyan,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    if (uiState.archiveFeedState is ArchiveFeedState.Loaded) {
                        Text(
                            text = " · ${uiState.filteredPhotos.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberBright,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Live 360-degree Optical Compass Ribbon
        CompassTapeHud(
            headingDegrees = uiState.effectiveHeading,
            archiveBearings = archiveBearings
        )

        // Show subtle Re-Lock Compass or Retry chip when relevant
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            if (abs(uiState.manualHeadingOffset) > 2f) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CyanContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ChronoCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .clickable(onClick = onResetManualHeading)
                        .testTag("relock_compass_chip")
                ) {
                    Text(
                        text = stringResource(R.string.action_relock_compass),
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronoCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else if (!uiState.orientation.hasHardwareSensor && uiState.activeOverlayPhoto == null) {
                Text(
                    text = stringResource(R.string.label_manual_pan_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MistSlate.copy(alpha = 0.85f)
                )
            }

            if (uiState.archiveFeedState is ArchiveFeedState.Error) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedConsole.copy(alpha = 0.9f),
                    border = BorderStroke(1.dp, TemporalAmber),
                    modifier = Modifier.clickable(onClick = onRetryScan)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = AmberBright,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Retry Archives",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBright
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomTemporalConsole(
    uiState: FlashbackUiState,
    onEraSelected: (EraFilter) -> Unit,
    onModeSelected: (TemporalOverlayMode) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleSepia: () -> Unit,
    onOpenArchives: () -> Unit,
    onTriggerAi: () -> Unit,
    onOpenRelocate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // When a Historical Photo is active in the Temporal Window, reveal blend & mode controls
        AnimatedVisibility(visible = uiState.activeOverlayPhoto != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SlateOptical.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, RimBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TemporalOverlayMode.entries.forEach { mode ->
                                val selected = uiState.preferences.overlayMode == mode
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) TemporalAmber else ElevatedConsole,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) AmberBright else RimBorder
                                    ),
                                    modifier = Modifier
                                        .clickable { onModeSelected(mode) }
                                        .testTag("overlay_mode_${mode.name.lowercase()}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) ObsidianVoid else ParchmentInk,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleSepia,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("toggle_sepia_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FilterVintage,
                                contentDescription = stringResource(R.string.cd_toggle_sepia),
                                tint = if (uiState.preferences.sepiaTintEnabled) AmberBright else MistSlate
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "BLEND ${(uiState.preferences.overlayOpacity * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChronoCyan,
                            modifier = Modifier.width(74.dp)
                        )
                        Slider(
                            value = uiState.preferences.overlayOpacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0.15f..1.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = AmberBright,
                                activeTrackColor = TemporalAmber,
                                inactiveTrackColor = RimBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("temporal_opacity_slider")
                        )
                    }
                }
            }
        }

        // Era Time-Scrubber Chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(bottom = 10.dp)
        ) {
            EraFilter.entries.forEach { era ->
                val selected = uiState.eraFilter == era
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) AmberContainer else ObsidianVoid.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) TemporalAmber else RimBorder
                    ),
                    modifier = Modifier
                        .clickable { onEraSelected(era) }
                        .testTag("era_chip_${era.name.lowercase()}")
                ) {
                    Text(
                        text = era.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) AmberBright else MistSlate,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        // Primary Temporal Command Bar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SlateOptical.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, RimBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                // Archives Drawer Trigger
                ConsoleActionButton(
                    icon = Icons.Default.PhotoLibrary,
                    label = "${stringResource(R.string.action_nearby_archives)} (${uiState.filteredPhotos.size})",
                    accentColor = ParchmentInk,
                    onClick = onOpenArchives,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_archives_button")
                )

                // Central AI Chronicle Trigger
                Button(
                    onClick = onTriggerAi,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TemporalAmber,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .testTag("trigger_ai_chronicle_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_ai_reconstruct),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_reconstruct_ai),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Relocate / Coordinates Trigger
                ConsoleActionButton(
                    icon = Icons.Default.Explore,
                    label = stringResource(R.string.action_change_location),
                    accentColor = ChronoCyan,
                    onClick = onOpenRelocate,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("open_relocate_button")
                )
            }
        }
    }
}

@Composable
private fun ConsoleActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .height(50.dp)
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TemporalPortalOnboarding(
    onActivateLens: () -> Unit,
    onExploreWithoutCamera: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_temporal_portal_hero_1795577922624),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianVoid.copy(alpha = 0.55f),
                            ObsidianVoid.copy(alpha = 0.25f),
                            ObsidianVoid.copy(alpha = 0.92f),
                            ObsidianVoid
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Observatory Brand Stamp
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = AmberContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, TemporalAmber)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = AmberBright,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "FLASHBACK",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberBright,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Text(
                        text = stringResource(R.string.tagline_temporal_window),
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronoCyan
                    )
                }
            }

            // Bottom Editorial Hero Copy & Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Text(
                    text = stringResource(R.string.permission_hero_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = ParchmentInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.permission_hero_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ParchmentInk.copy(alpha = 0.86f)
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FeaturePill("Live AR Compass")
                    FeaturePill("Open Archives")
                    FeaturePill("AI Chronicle")
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = onActivateLens,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TemporalAmber,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("activate_temporal_lens_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.action_activate_lens),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onExploreWithoutCamera,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ChronoCyan.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("explore_without_camera_button")
                ) {
                    Text(
                        text = stringResource(R.string.action_explore_without_camera),
                        style = MaterialTheme.typography.labelLarge,
                        color = ChronoCyan
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturePill(label: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SlateOptical.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, RimBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChronoCyan,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
