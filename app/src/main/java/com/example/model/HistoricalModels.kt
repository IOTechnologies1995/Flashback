package com.example.model

enum class ArchiveSource(val displayName: String, val badgeCode: String) {
    WIKIMEDIA_COMMONS("Wikimedia Commons", "WMC"),
    WIKIPEDIA("Wikipedia GeoArchive", "WIKI"),
    LIBRARY_OF_CONGRESS("Library of Congress", "LOC")
}

enum class TemporalOverlayMode(val label: String) {
    PORTAL("Portal"),
    GHOST("Ghost"),
    SPLIT_WIPE("Split")
}

enum class EraFilter(val label: String, val minYear: Int?, val maxYear: Int?) {
    ALL("All Eras", null, null),
    NINETEENTH("Pre-1900", null, 1899),
    EARLY_TWENTIETH("1900–1949", 1900, 1949),
    MID_CENTURY("1950–1989", 1950, 1989),
    RECENT("1990+", 1990, null);

    fun matches(year: Int?): Boolean {
        if (this == ALL) return true
        if (year == null) return false
        val aboveMin = minYear == null || year >= minYear
        val belowMax = maxYear == null || year <= maxYear
        return aboveMin && belowMax
    }
}

data class GeoLocation(
    val latitude: Double,
    val longitude: Double,
    val placeName: String = "Locating…",
    val streetOrDistrict: String? = null,
    val city: String? = null,
    val region: String? = null,
    val country: String? = null,
    val isLiveGps: Boolean = true
)

data class DeviceOrientation(
    val azimuthDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f,
    val hasHardwareSensor: Boolean = false
)

data class HistoricalPhoto(
    val id: String,
    val title: String,
    val description: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val year: Int?,
    val dateLabel: String,
    val source: ArchiveSource,
    val sourcePageUrl: String?,
    val artistOrCredit: String?,
    val license: String?,
    val latitude: Double?,
    val longitude: Double?,
    val distanceMeters: Double?,
    val bearingDegrees: Float?
)

data class ProjectedArPin(
    val photo: HistoricalPhoto,
    val normalizedX: Float, // 0f (left) to 1f (right) within viewport
    val normalizedY: Float, // 0f (top) to 1f (bottom) within viewport
    val angularOffsetDegrees: Float,
    val isInCenterLock: Boolean
)

data class HistoricalReconstruction(
    val eraLabel: String,
    val headline: String,
    val visualScene: String,
    val historicalContext: String,
    val architecturalClues: List<String>,
    val confidenceNote: String,
    val locationLabel: String,
    val headingLabel: String
)

sealed interface ArchiveFeedState {
    data object Idle : ArchiveFeedState
    data object Loading : ArchiveFeedState
    data class Loaded(val photos: List<HistoricalPhoto>) : ArchiveFeedState
    data class Empty(val reason: String) : ArchiveFeedState
    data class Error(val message: String) : ArchiveFeedState
}

sealed interface AiReconstructionState {
    data object Idle : AiReconstructionState
    data object Loading : AiReconstructionState
    data class Success(val reconstruction: HistoricalReconstruction) : AiReconstructionState
    data class Error(val message: String) : AiReconstructionState
}

data class LocationSearchResult(
    val displayName: String,
    val shortTitle: String,
    val latitude: Double,
    val longitude: Double
)

data class FlashbackPreferences(
    val overlayOpacity: Float = 0.72f,
    val overlayMode: TemporalOverlayMode = TemporalOverlayMode.PORTAL,
    val sepiaTintEnabled: Boolean = true
)
