package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.HistoricalAiRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.HistoricalArchiveRepository
import com.example.model.AiReconstructionState
import com.example.model.ArchiveFeedState
import com.example.model.DeviceOrientation
import com.example.model.EraFilter
import com.example.model.FlashbackPreferences
import com.example.model.GeoLocation
import com.example.model.HistoricalPhoto
import com.example.model.LocationSearchResult
import com.example.model.ProjectedArPin
import com.example.model.TemporalOverlayMode
import com.example.sensors.LocationTracker
import com.example.sensors.OrientationSensorManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

data class HistoricalPortalPreset(
    val title: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double
)

data class FlashbackUiState(
    val hasEnteredExperience: Boolean = false,
    val cameraPermissionGranted: Boolean = false,
    val locationPermissionGranted: Boolean = false,
    val currentLocation: GeoLocation? = null,
    val orientation: DeviceOrientation = DeviceOrientation(),
    val manualHeadingOffset: Float = 0f,
    val effectiveHeading: Float = 0f,
    val eraFilter: EraFilter = EraFilter.ALL,
    val archiveFeedState: ArchiveFeedState = ArchiveFeedState.Idle,
    val filteredPhotos: List<HistoricalPhoto> = emptyList(),
    val projectedPins: List<ProjectedArPin> = emptyList(),
    val lockedCenterPin: ProjectedArPin? = null,
    val activeOverlayPhoto: HistoricalPhoto? = null,
    val splitWipeFraction: Float = 0.52f,
    val preferences: FlashbackPreferences = FlashbackPreferences(),
    val aiState: AiReconstructionState = AiReconstructionState.Idle,
    val showArchiveDrawer: Boolean = false,
    val showRelocateSheet: Boolean = false,
    val showInspectorSheet: Boolean = false,
    val showAiChronicleSheet: Boolean = false,
    val locationSearchQuery: String = "",
    val locationSearchResults: List<LocationSearchResult> = emptyList(),
    val isSearchingLocations: Boolean = false,
    val gpsLookupAttempted: Boolean = false
)

class FlashbackViewModel(application: Application) : AndroidViewModel(application) {

    private val archiveRepo = HistoricalArchiveRepository()
    private val aiRepo = HistoricalAiRepository(application.applicationContext)
    private val prefsRepo = UserPreferencesRepository(application.applicationContext)
    private val orientationManager = OrientationSensorManager(application.applicationContext)
    private val locationTracker = LocationTracker(application.applicationContext)

    private val _hasEntered = MutableStateFlow(false)
    private val _cameraGranted = MutableStateFlow(false)
    private val _locationGranted = MutableStateFlow(false)
    private val _currentLocation = MutableStateFlow<GeoLocation?>(null)
    private val _orientation = MutableStateFlow(DeviceOrientation())
    private val _manualOffset = MutableStateFlow(0f)
    private val _eraFilter = MutableStateFlow(EraFilter.ALL)
    private val _archiveFeed = MutableStateFlow<ArchiveFeedState>(ArchiveFeedState.Idle)
    private val _activePhoto = MutableStateFlow<HistoricalPhoto?>(null)
    private val _splitWipe = MutableStateFlow(0.52f)
    private val _aiState = MutableStateFlow<AiReconstructionState>(AiReconstructionState.Idle)
    private val _showArchiveDrawer = MutableStateFlow(false)
    private val _showRelocateSheet = MutableStateFlow(false)
    private val _showInspectorSheet = MutableStateFlow(false)
    private val _showAiSheet = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<List<LocationSearchResult>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _gpsAttempted = MutableStateFlow(false)

    private var archiveFetchJob: Job? = null
    private var locationSearchJob: Job? = null
    private var aiJob: Job? = null

    val historicalPresets = listOf(
        HistoricalPortalPreset(
            title = "French Quarter, New Orleans",
            subtitle = "Jackson Square & Royal St · 1800s–1950s",
            latitude = 29.9574,
            longitude = -90.0629
        ),
        HistoricalPortalPreset(
            title = "Times Square, New York",
            subtitle = "Broadway & 42nd St · Golden Age Transit",
            latitude = 40.7580,
            longitude = -73.9855
        ),
        HistoricalPortalPreset(
            title = "Trafalgar Square, London",
            subtitle = "Westminster & Whitehall · Victorian Era",
            latitude = 51.5080,
            longitude = -0.1281
        ),
        HistoricalPortalPreset(
            title = "National Mall, Washington D.C.",
            subtitle = "Capitol & Smithsonian · Library of Congress",
            latitude = 38.8895,
            longitude = -77.0353
        ),
        HistoricalPortalPreset(
            title = "Ferry Building, San Francisco",
            subtitle = "Embarcadero & Market St · 1900s",
            latitude = 37.7955,
            longitude = -122.3937
        )
    )

    private val coreTelemetryFlow = combine(
        _currentLocation,
        _orientation,
        _manualOffset,
        _eraFilter,
        _archiveFeed
    ) { loc, orient, offset, era, feed ->
        CoreTelemetry(loc, orient, offset, era, feed)
    }

    private val modalStateFlow = combine(
        _showArchiveDrawer,
        _showRelocateSheet,
        _showInspectorSheet,
        _showAiSheet,
        _aiState
    ) { drawer, relocate, inspector, aiSheet, aiState ->
        ModalState(drawer, relocate, inspector, aiSheet, aiState)
    }

    private val searchStateFlow = combine(
        _searchQuery,
        _searchResults,
        _isSearching,
        _gpsAttempted
    ) { query, results, searching, gpsAttempted ->
        SearchState(query, results, searching, gpsAttempted)
    }

    private val overlayControlFlow = combine(
        _activePhoto,
        _splitWipe,
        prefsRepo.preferencesFlow,
        _hasEntered,
        combine(_cameraGranted, _locationGranted) { c, l -> c to l }
    ) { active, wipe, prefs, entered, perms ->
        OverlayControl(active, wipe, prefs, entered, perms.first, perms.second)
    }

    val uiState: StateFlow<FlashbackUiState> = combine(
        coreTelemetryFlow,
        modalStateFlow,
        searchStateFlow,
        overlayControlFlow
    ) { core, modals, search, controls ->
        val effectiveHeading = normalizeDegrees(core.orientation.azimuthDegrees + core.manualOffset)
        val allPhotos = (core.archiveFeed as? ArchiveFeedState.Loaded)?.photos.orEmpty()
        val filtered = allPhotos.filter { core.eraFilter.matches(it.year) }
        val projected = projectArPins(filtered, effectiveHeading, core.orientation.pitchDegrees)
        val centerLock = projected
            .filter { it.isInCenterLock }
            .minByOrNull { abs(it.angularOffsetDegrees) }

        FlashbackUiState(
            hasEnteredExperience = controls.hasEntered,
            cameraPermissionGranted = controls.cameraGranted,
            locationPermissionGranted = controls.locationGranted,
            currentLocation = core.location,
            orientation = core.orientation,
            manualHeadingOffset = core.manualOffset,
            effectiveHeading = effectiveHeading,
            eraFilter = core.eraFilter,
            archiveFeedState = core.archiveFeed,
            filteredPhotos = filtered,
            projectedPins = projected,
            lockedCenterPin = centerLock,
            activeOverlayPhoto = controls.activePhoto,
            splitWipeFraction = controls.splitWipe,
            preferences = controls.preferences,
            aiState = modals.aiState,
            showArchiveDrawer = modals.showArchiveDrawer,
            showRelocateSheet = modals.showRelocateSheet,
            showInspectorSheet = modals.showInspectorSheet,
            showAiChronicleSheet = modals.showAiSheet,
            locationSearchQuery = search.query,
            locationSearchResults = search.results,
            isSearchingLocations = search.isSearching,
            gpsLookupAttempted = search.gpsAttempted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FlashbackUiState()
    )

    init {
        viewModelScope.launch {
            orientationManager.observeOrientation().collect { orient ->
                _orientation.value = orient
            }
        }
    }

    fun updatePermissions(cameraGranted: Boolean, locationGranted: Boolean) {
        _cameraGranted.value = cameraGranted
        _locationGranted.value = locationGranted
        if (cameraGranted || locationGranted) {
            _hasEntered.value = true
        }
        if (locationGranted && _currentLocation.value == null) {
            fetchLiveGpsLocation()
        }
    }

    fun enterWithoutCamera() {
        _hasEntered.value = true
        if (_locationGranted.value && _currentLocation.value == null) {
            fetchLiveGpsLocation()
        } else if (_currentLocation.value == null) {
            // Let user immediately pick a location or explore French Quarter open archives
            selectCoordinates(
                latitude = historicalPresets.first().latitude,
                longitude = historicalPresets.first().longitude,
                isLiveGps = false
            )
        }
    }

    fun fetchLiveGpsLocation() {
        viewModelScope.launch {
            _gpsAttempted.value = true
            _archiveFeed.value = ArchiveFeedState.Loading
            val gps = locationTracker.getCurrentLocation()
            if (gps != null) {
                selectCoordinates(gps.latitude, gps.longitude, isLiveGps = true)
            } else if (_currentLocation.value == null) {
                // Emulator or indoors without GPS fix — load French Quarter real open archives & let user relocate
                selectCoordinates(
                    latitude = historicalPresets.first().latitude,
                    longitude = historicalPresets.first().longitude,
                    isLiveGps = false
                )
            }
        }
    }

    fun selectCoordinates(latitude: Double, longitude: Double, isLiveGps: Boolean) {
        archiveFetchJob?.cancel()
        _activePhoto.value = null
        _showRelocateSheet.value = false
        _aiState.value = AiReconstructionState.Idle
        _archiveFeed.value = ArchiveFeedState.Loading

        archiveFetchJob = viewModelScope.launch {
            try {
                val resolvedLocation = archiveRepo.reverseGeocode(latitude, longitude, isLiveGps)
                _currentLocation.value = resolvedLocation
                val photos = archiveRepo.fetchHistoricalArchives(resolvedLocation)
                _archiveFeed.value = if (photos.isEmpty()) {
                    ArchiveFeedState.Empty(
                        "No geotagged archival photos found near ${resolvedLocation.placeName}. Use AI Chronicle to synthesize a historical view."
                    )
                } else {
                    ArchiveFeedState.Loaded(photos)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _archiveFeed.value = ArchiveFeedState.Error(
                    e.localizedMessage ?: "Failed to query open historical archives."
                )
            }
        }
    }

    fun retryArchiveScan() {
        val loc = _currentLocation.value
        if (loc != null) {
            selectCoordinates(loc.latitude, loc.longitude, loc.isLiveGps)
        } else if (_locationGranted.value) {
            fetchLiveGpsLocation()
        } else {
            _showRelocateSheet.value = true
        }
    }

    fun panHeadingManually(deltaDegrees: Float) {
        _manualOffset.value = normalizeSignedDegrees(_manualOffset.value + deltaDegrees)
    }

    fun resetManualHeading() {
        _manualOffset.value = 0f
    }

    fun setEraFilter(filter: EraFilter) {
        _eraFilter.value = filter
        val active = _activePhoto.value
        if (active != null && !filter.matches(active.year)) {
            _activePhoto.value = null
        }
    }

    fun selectOverlayPhoto(photo: HistoricalPhoto?) {
        _activePhoto.value = photo
        _showArchiveDrawer.value = false
        // If photo has a bearing and we are panning manually or have no sensor, gently align to it
        val bearing = photo?.bearingDegrees
        if (photo != null && bearing != null && !_orientation.value.hasHardwareSensor) {
            _manualOffset.value = normalizeSignedDegrees(bearing - _orientation.value.azimuthDegrees)
        }
    }

    fun updateSplitWipe(fraction: Float) {
        _splitWipe.value = fraction.coerceIn(0.08f, 0.92f)
    }

    fun updateOverlayOpacity(opacity: Float) {
        viewModelScope.launch {
            prefsRepo.updateOpacity(opacity)
        }
    }

    fun updateOverlayMode(mode: TemporalOverlayMode) {
        viewModelScope.launch {
            prefsRepo.updateOverlayMode(mode)
        }
    }

    fun toggleSepiaTint() {
        val current = uiState.value.preferences.sepiaTintEnabled
        viewModelScope.launch {
            prefsRepo.updateSepiaTint(!current)
        }
    }

    fun setArchiveDrawerVisible(visible: Boolean) {
        _showArchiveDrawer.value = visible
    }

    fun setRelocateSheetVisible(visible: Boolean) {
        _showRelocateSheet.value = visible
    }

    fun setInspectorSheetVisible(visible: Boolean) {
        _showInspectorSheet.value = visible
    }

    fun setAiChronicleSheetVisible(visible: Boolean) {
        _showAiSheet.value = visible
    }

    fun updateLocationSearchQuery(query: String) {
        _searchQuery.value = query
        locationSearchJob?.cancel()
        if (query.trim().length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        locationSearchJob = viewModelScope.launch {
            _isSearching.value = true
            try {
                _searchResults.value = archiveRepo.searchLocations(query)
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun triggerAiHistoricalReconstruction(cameraFrame: Bitmap?) {
        val location = _currentLocation.value ?: return
        val heading = uiState.value.effectiveHeading
        val era = _eraFilter.value
        val nearbyTitles = uiState.value.filteredPhotos.map { it.title }

        _showAiSheet.value = true
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiState.value = AiReconstructionState.Loading
            val result = aiRepo.generateHistoricalReconstruction(
                location = location,
                headingDegrees = heading,
                eraFilter = era,
                nearbyContextTitles = nearbyTitles,
                cameraFrame = cameraFrame
            )
            result.fold(
                onSuccess = { reconstruction ->
                    _aiState.value = AiReconstructionState.Success(reconstruction)
                },
                onFailure = { error ->
                    _aiState.value = AiReconstructionState.Error(
                        error.message ?: "Unable to synthesize historical reconstruction."
                    )
                }
            )
        }
    }

    private fun projectArPins(
        photos: List<HistoricalPhoto>,
        headingDegrees: Float,
        pitchDegrees: Float
    ): List<ProjectedArPin> {
        val horizontalFov = 72f // Standard smartphone rear camera horizontal FOV
        val halfFov = horizontalFov / 2f

        val geotagged = photos.filter { it.bearingDegrees != null }
        val nonGeotagged = photos.filter { it.bearingDegrees == null }

        // Assign subtle evenly spaced ambient bearings to local city archive records only if no geotagged photos exist
        val sourceList = if (geotagged.isNotEmpty()) {
            geotagged.map { it to it.bearingDegrees!! }
        } else {
            nonGeotagged.take(8).mapIndexed { index, photo ->
                val spreadBearing = (index * (360f / nonGeotagged.take(8).size.coerceAtLeast(1)))
                photo to spreadBearing
            }
        }

        return sourceList.mapIndexedNotNull { idx, (photo, bearing) ->
            val delta = shortestSignedAngle(headingDegrees, bearing)
            if (abs(delta) > halfFov + 8f) return@mapIndexedNotNull null

            val normX = (0.5f + (delta / horizontalFov)).coerceIn(0.06f, 0.94f)
            // Stagger vertical elevation smoothly by distance & pitch so pins never stack directly on top of each other
            val distanceFactor = ((photo.distanceMeters ?: 250.0) / 1500.0).toFloat().coerceIn(0f, 1f)
            val pitchShift = (pitchDegrees / 90f).coerceIn(-0.22f, 0.22f)
            val laneOffset = ((idx % 3) - 1) * 0.085f
            val normY = (0.46f - distanceFactor * 0.14f + pitchShift + laneOffset).coerceIn(0.22f, 0.68f)

            ProjectedArPin(
                photo = photo,
                normalizedX = normX,
                normalizedY = normY,
                angularOffsetDegrees = delta,
                isInCenterLock = abs(delta) <= 11f
            )
        }
    }

    private fun normalizeDegrees(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    private fun normalizeSignedDegrees(deg: Float): Float {
        var d = deg % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    private fun shortestSignedAngle(fromDeg: Float, toDeg: Float): Float {
        var diff = (toDeg - fromDeg) % 360f
        if (diff > 180f) diff -= 360f
        if (diff < -180f) diff += 360f
        return diff
    }

    private data class CoreTelemetry(
        val location: GeoLocation?,
        val orientation: DeviceOrientation,
        val manualOffset: Float,
        val eraFilter: EraFilter,
        val archiveFeed: ArchiveFeedState
    )

    private data class ModalState(
        val showArchiveDrawer: Boolean,
        val showRelocateSheet: Boolean,
        val showInspectorSheet: Boolean,
        val showAiSheet: Boolean,
        val aiState: AiReconstructionState
    )

    private data class SearchState(
        val query: String,
        val results: List<LocationSearchResult>,
        val isSearching: Boolean,
        val gpsAttempted: Boolean
    )

    private data class OverlayControl(
        val activePhoto: HistoricalPhoto?,
        val splitWipe: Float,
        val preferences: FlashbackPreferences,
        val hasEntered: Boolean,
        val cameraGranted: Boolean,
        val locationGranted: Boolean
    )
}
