package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.repository.HistoricalArchiveRepository
import com.example.model.AiReconstructionState
import com.example.model.ArchiveFeedState
import com.example.model.HistoricalPhoto
import com.example.model.LocationSearchResult
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.ArchiveEmerald
import com.example.ui.theme.ChronoCyan
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElevatedConsole
import com.example.ui.theme.MistSlate
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ParchmentInk
import com.example.ui.theme.RimBorder
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateOptical
import com.example.ui.theme.TemporalAmber
import com.example.viewmodel.HistoricalPortalPreset
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearbyArchivesSheet(
    placeName: String,
    feedState: ArchiveFeedState,
    filteredPhotos: List<HistoricalPhoto>,
    onSelectPhoto: (HistoricalPhoto) -> Unit,
    onTriggerAiChronicle: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateOptical,
        contentColor = ParchmentInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoLibrary,
                    contentDescription = null,
                    tint = TemporalAmber,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Open Historical Archives",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ParchmentInk
                    )
                    Text(
                        text = "$placeName · Wikimedia, Wikipedia & Library of Congress",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (feedState) {
                is ArchiveFeedState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = TemporalAmber)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.label_scanning_archives),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MistSlate
                            )
                        }
                    }
                }

                is ArchiveFeedState.Error -> {
                    ArchiveEmptyOrErrorCard(
                        title = "Archive Query Interrupted",
                        message = feedState.message,
                        onPrimaryAction = onRetry,
                        primaryLabel = stringResource(R.string.action_retry),
                        onAiAction = onTriggerAiChronicle
                    )
                }

                is ArchiveFeedState.Empty, is ArchiveFeedState.Idle -> {
                    ArchiveEmptyOrErrorCard(
                        title = stringResource(R.string.label_no_archives_found),
                        message = (feedState as? ArchiveFeedState.Empty)?.reason
                            ?: stringResource(R.string.label_ai_fallback_prompt),
                        onPrimaryAction = onTriggerAiChronicle,
                        primaryLabel = "Generate AI Chronicle",
                        onAiAction = null
                    )
                }

                is ArchiveFeedState.Loaded -> {
                    if (filteredPhotos.isEmpty()) {
                        ArchiveEmptyOrErrorCard(
                            title = "No Records in Selected Era",
                            message = "Try switching the era filter back to All Eras, or synthesize an AI Chronicle for this specific time period.",
                            onPrimaryAction = onTriggerAiChronicle,
                            primaryLabel = "Synthesize Selected Era",
                            onAiAction = null
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 460.dp)
                        ) {
                            items(filteredPhotos, key = { it.id }) { photo ->
                                ArchiveListCard(
                                    photo = photo,
                                    onClick = { onSelectPhoto(photo) }
                                )
                            }
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = CyanContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, ChronoCyan.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(onClick = onTriggerAiChronicle)
                                        .testTag("drawer_ai_chronicle_cta")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = ChronoCyan
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Need your exact street angle?",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = ParchmentInk
                                            )
                                            Text(
                                                text = "Analyze live surroundings with AI Chronicle",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MistSlate
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveListCard(
    photo: HistoricalPhoto,
    onClick: () -> Unit
) {
    val bearingMeta = buildString {
        photo.distanceMeters?.let { m ->
            append(if (m < 1000) "${m.roundToInt()}m" else "${"%.1f".format(m / 1000.0)}km")
        }
        photo.bearingDegrees?.let { b ->
            if (isNotEmpty()) append(" · ")
            append("${b.roundToInt()}° ${HistoricalArchiveRepository.cardinalDirection(b)}")
        }
        if (isEmpty()) append("Local Archive")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ElevatedConsole,
        border = BorderStroke(1.dp, RimBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("archive_list_item_${photo.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            AsyncImage(
                model = photo.thumbnailUrl,
                contentDescription = photo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianVoid)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AmberContainer
                    ) {
                        Text(
                            text = photo.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberBright,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = photo.source.badgeCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChronoCyan
                    )
                    Text(
                        text = "· $bearingMeta",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = photo.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = photo.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistSlate,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ArchiveEmptyOrErrorCard(
    title: String,
    message: String,
    onPrimaryAction: () -> Unit,
    primaryLabel: String,
    onAiAction: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ElevatedConsole,
        border = BorderStroke(1.dp, RimBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = null,
                tint = TemporalAmber,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = ParchmentInk
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MistSlate
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onPrimaryAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TemporalAmber,
                    contentColor = ObsidianVoid
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(primaryLabel)
            }
            if (onAiAction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onAiAction,
                    border = BorderStroke(1.dp, ChronoCyan),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ChronoCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate AI Chronicle", color = ChronoCyan)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveRecordInspectorSheet(
    photo: HistoricalPhoto,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateOptical,
        contentColor = ParchmentInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            AsyncImage(
                model = photo.imageUrl,
                contentDescription = photo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(ObsidianVoid)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberContainer,
                    border = BorderStroke(1.dp, TemporalAmber.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = photo.dateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberBright,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CyanContainer
                ) {
                    Text(
                        text = photo.source.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChronoCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = photo.title,
                style = MaterialTheme.typography.headlineMedium,
                color = ParchmentInk
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = photo.description,
                style = MaterialTheme.typography.bodyLarge,
                color = ParchmentInk.copy(alpha = 0.9f)
            )

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = RimBorder)
            Spacer(modifier = Modifier.height(12.dp))

            photo.artistOrCredit?.let { credit ->
                MetadataRow(label = "ARCHIVE CREDIT", value = credit)
            }
            photo.license?.let { license ->
                MetadataRow(label = "LICENSE", value = license)
            }
            if (photo.latitude != null && photo.longitude != null) {
                val bearingStr = photo.bearingDegrees?.let {
                    "${it.roundToInt()}° ${HistoricalArchiveRepository.cardinalDirection(it)}"
                } ?: "—"
                val distStr = photo.distanceMeters?.let { "${it.roundToInt()} m away" } ?: "—"
                MetadataRow(
                    label = "SPATIAL VECTOR",
                    value = "$distStr · $bearingStr (${"%.4f".format(photo.latitude)}, ${"%.4f".format(photo.longitude)})"
                )
            }

            photo.sourcePageUrl?.let { url ->
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        context.startActivity(intent)
                    },
                    border = BorderStroke(1.dp, TemporalAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_original_source_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        tint = AmberBright
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_open_source),
                        color = AmberBright
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChronoCyan
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MistSlate
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChronicleSheet(
    aiState: AiReconstructionState,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateOptical,
        contentColor = ParchmentInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Atmospheric archival blueprint header artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_archive_parchment_lens_1795577925064),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianVoid.copy(alpha = 0.85f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = AmberBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "TEMPORAL AI CHRONICLE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChronoCyan
                        )
                    }
                    Text(
                        text = "Contextual Historical Reconstruction",
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentInk
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                when (aiState) {
                    is AiReconstructionState.Idle, is AiReconstructionState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp)
                        ) {
                            CircularProgressIndicator(color = ChronoCyan)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.label_ai_reconstructing),
                                style = MaterialTheme.typography.titleMedium,
                                color = ParchmentInk
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Cross-referencing compass telemetry, location history, and visible surroundings…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSlate
                            )
                        }
                    }

                    is AiReconstructionState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ElevatedConsole,
                            border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = SignalCoral
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "AI Synthesis Unavailable",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ParchmentInk
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MistSlate
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onRetry,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = TemporalAmber,
                                        contentColor = ObsidianVoid
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_chronicle_retry_button")
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_retry))
                                }
                            }
                        }
                    }

                    is AiReconstructionState.Success -> {
                        val rec = aiState.reconstruction
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberContainer,
                            border = BorderStroke(1.dp, TemporalAmber.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${rec.eraLabel} · ${rec.headingLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberBright,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = rec.headline,
                            style = MaterialTheme.typography.headlineLarge,
                            color = ParchmentInk
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = stringResource(R.string.label_ai_provenance),
                            style = MaterialTheme.typography.labelSmall,
                            color = ChronoCyan
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "THROUGH THE LENS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TemporalAmber
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = rec.visualScene,
                            style = MaterialTheme.typography.bodyLarge,
                            color = ParchmentInk
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "HISTORICAL RECORD",
                            style = MaterialTheme.typography.labelSmall,
                            color = TemporalAmber
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = rec.historicalContext,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MistSlate
                        )

                        if (rec.architecturalClues.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "OBSERVED SPATIAL CLUES",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChronoCyan
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            rec.architecturalClues.forEach { clue ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(ChronoCyan)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = clue,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ParchmentInk.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ElevatedConsole,
                            border = BorderStroke(1.dp, RimBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = rec.confidenceNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MistSlate,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelocateSheet(
    searchQuery: String,
    searchResults: List<LocationSearchResult>,
    isSearching: Boolean,
    locationPermissionGranted: Boolean,
    presets: List<HistoricalPortalPreset>,
    onQueryChange: (String) -> Unit,
    onSelectCoordinates: (Double, Double) -> Unit,
    onUseLiveGps: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateOptical,
        contentColor = ParchmentInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Set Temporal Coordinates",
                style = MaterialTheme.typography.headlineMedium,
                color = ParchmentInk
            )
            Text(
                text = "Lock onto live GPS or jump to any historic address worldwide",
                style = MaterialTheme.typography.bodySmall,
                color = MistSlate
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                placeholder = { Text("Search street, landmark, or city…", color = MistSlate) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ChronoCyan) },
                trailingIcon = {
                    if (isSearching) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = ChronoCyan
                        )
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChronoCyan,
                    unfocusedBorderColor = RimBorder,
                    focusedTextColor = ParchmentInk,
                    unfocusedTextColor = ParchmentInk,
                    focusedContainerColor = ElevatedConsole,
                    unfocusedContainerColor = ElevatedConsole
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_search_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (locationPermissionGranted) {
                OutlinedButton(
                    onClick = {
                        onUseLiveGps()
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, ArchiveEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("use_live_gps_button")
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = null, tint = ArchiveEmerald)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Lock to My Live GPS Position", color = ArchiveEmerald)
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (searchResults.isNotEmpty()) {
                Text(
                    text = "SEARCH MATCHES",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChronoCyan
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    items(searchResults) { result ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedConsole,
                            border = BorderStroke(1.dp, RimBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCoordinates(result.latitude, result.longitude) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = TemporalAmber)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.shortTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentInk
                                    )
                                    Text(
                                        text = result.displayName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "HISTORIC PORTAL LOCATIONS (LIVE OPEN ARCHIVES)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TemporalAmber
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 280.dp)
                ) {
                    items(presets) { preset ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElevatedConsole,
                            border = BorderStroke(1.dp, RimBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectCoordinates(preset.latitude, preset.longitude) }
                                .testTag("preset_location_${preset.title}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Explore,
                                    contentDescription = null,
                                    tint = TemporalAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ParchmentInk,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistSlate
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
