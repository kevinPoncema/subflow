package com.example.subflow.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Balance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SpatialAudio
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.subflow.R
import com.example.subflow.config.OutputMode
import com.example.subflow.config.SupportedLanguage
import com.example.subflow.config.WhisperModelProfile
import com.example.subflow.ui.theme.SubFlowPalette
import com.example.subflow.ui.theme.SubFlowTheme
import kotlin.math.roundToInt

private enum class ActiveLanguageSlot {
    SOURCE,
    TARGET
}

@Composable
fun SubFlowScreen(
    uiState: SubFlowUiState,
    onToggleService: () -> Unit,
    onSelectWhisperProfile: (WhisperModelProfile) -> Unit,
    onDownloadWhisperModel: (WhisperModelProfile) -> Unit,
    onCancelWhisperDownload: () -> Unit,
    onDeleteWhisperModel: (WhisperModelProfile) -> Unit,
    onSelectSourceLanguage: (SupportedLanguage) -> Unit,
    onSelectTargetLanguage: (SupportedLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onDownloadModel: () -> Unit,
    onSelectOutputMode: (OutputMode) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "hero") {
                HeroControlCard(
                    uiState = uiState,
                    onToggleService = onToggleService
                )
            }

            item(key = "whisper_model") {
                WhisperModelCard(
                    selectedProfile = uiState.selectedWhisperProfile,
                    downloadedProfiles = uiState.downloadedWhisperProfiles,
                    downloadState = uiState.whisperDownloadState,
                    onSelectProfile = onSelectWhisperProfile,
                    onDownloadProfile = onDownloadWhisperModel,
                    onCancelDownload = onCancelWhisperDownload,
                    onDeleteProfile = onDeleteWhisperModel
                )
            }

            item(key = "language_and_model") {
                LanguageAndModelCard(
                    sourceLanguage = uiState.sourceLanguage,
                    targetLanguage = uiState.targetLanguage,
                    modelStatus = uiState.modelStatus,
                    onSelectSourceLanguage = onSelectSourceLanguage,
                    onSelectTargetLanguage = onSelectTargetLanguage,
                    onSwapLanguages = onSwapLanguages,
                    onDownloadModel = onDownloadModel
                )
            }

            item(key = "output_mode") {
                OutputModeCard(
                    selectedMode = uiState.outputMode,
                    onSelectOutputMode = onSelectOutputMode
                )
            }

            item(key = "permissions") {
                PermissionsCard(
                    uiState = uiState,
                    onRequestAudioPermission = onRequestAudioPermission,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onRequestOverlayPermission = onRequestOverlayPermission
                )
            }

            item(key = "quick_tile_tip") {
                QuickSettingsTipCard()
            }
        }
    }
}

@Composable
private fun HeroControlCard(
    uiState: SubFlowUiState,
    onToggleService: () -> Unit
) {
    val isRunning = uiState.isServiceRunning
    val gradientStart by animateColorAsState(
        targetValue = if (isRunning) Color(0xFF0E6B5E) else SubFlowPalette.IndigoDeep,
        animationSpec = tween(durationMillis = 400),
        label = "heroGradientStart"
    )
    val gradientEnd by animateColorAsState(
        targetValue = if (isRunning) Color(0xFF0B3B49) else Color(0xFF1A2347),
        animationSpec = tween(durationMillis = 400),
        label = "heroGradientEnd"
    )

    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    val selectedProfileTitle = whisperProfileTitle(uiState.selectedWhisperProfile)
    val modelsReady = uiState.missingBundledAssets.isEmpty() && uiState.isSelectedWhisperReady

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(colors = listOf(gradientStart, gradientEnd))
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.badge_whisper_offline),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isRunning) {
                            SubFlowPalette.EmeraldGlow.copy(alpha = 0.22f)
                        } else {
                            Color.White.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isRunning) {
                                SubFlowPalette.EmeraldGlow.copy(alpha = 0.6f)
                            } else {
                                Color.White.copy(alpha = 0.22f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(if (isRunning) liveDotAlpha else 0.7f)
                                    .clip(CircleShape)
                                    .background(
                                        if (isRunning) SubFlowPalette.EmeraldGlow else Color.White
                                    )
                            )
                            Text(
                                text = stringResource(
                                    if (isRunning) R.string.badge_status_live else R.string.badge_status_idle
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Text(
                    text = uiState.serviceDetailMessage?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (modelsReady) {
                        SubFlowPalette.EmeraldGlow.copy(alpha = 0.16f)
                    } else {
                        SubFlowPalette.AmberWarning.copy(alpha = 0.18f)
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (modelsReady) {
                            SubFlowPalette.EmeraldGlow.copy(alpha = 0.35f)
                        } else {
                            SubFlowPalette.AmberWarning.copy(alpha = 0.45f)
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (modelsReady) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.WarningAmber
                            },
                            contentDescription = null,
                            tint = if (modelsReady) {
                                SubFlowPalette.EmeraldGlow
                            } else {
                                SubFlowPalette.AmberWarning
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                uiState.missingBundledAssets.isNotEmpty() -> stringResource(
                                    R.string.onnx_models_missing_format,
                                    uiState.missingBundledAssets.joinToString(", ")
                                )

                                uiState.isSelectedWhisperReady -> stringResource(
                                    R.string.hero_whisper_ready_format,
                                    selectedProfileTitle
                                )

                                else -> stringResource(
                                    R.string.hero_whisper_pending_format,
                                    selectedProfileTitle
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }

                Button(
                    onClick = onToggleService,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) {
                            SubFlowPalette.CoralStop
                        } else {
                            Color.White
                        },
                        contentColor = if (isRunning) {
                            Color.White
                        } else {
                            SubFlowPalette.IndigoDeep
                        }
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) {
                            Icons.Rounded.StopCircle
                        } else {
                            Icons.Rounded.GraphicEq
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isRunning) {
                                R.string.action_stop_translation
                            } else {
                                R.string.action_start_translation
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun WhisperModelCard(
    selectedProfile: WhisperModelProfile,
    downloadedProfiles: Set<WhisperModelProfile>,
    downloadState: WhisperDownloadState,
    onSelectProfile: (WhisperModelProfile) -> Unit,
    onDownloadProfile: (WhisperModelProfile) -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteProfile: (WhisperModelProfile) -> Unit
) {
    val isDownloadingAny = downloadState is WhisperDownloadState.Downloading
    val isSelectedDownloaded = selectedProfile in downloadedProfiles

    SectionCard(
        icon = Icons.Rounded.Memory,
        title = stringResource(R.string.section_whisper_model)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            WhisperModelProfile.entries.forEach { profile ->
                val isDownloaded = profile in downloadedProfiles
                val isSelected = profile == selectedProfile
                val icon = when (profile) {
                    WhisperModelProfile.LOW_LATENCY -> Icons.Rounded.Bolt
                    WhisperModelProfile.BALANCED -> Icons.Rounded.Balance
                    WhisperModelProfile.HIGH_ACCURACY -> Icons.Rounded.AutoAwesome
                }

                WhisperProfileOptionTile(
                    icon = icon,
                    title = whisperProfileTitle(profile),
                    description = whisperProfileDescription(profile),
                    selected = isSelected,
                    isDownloaded = isDownloaded,
                    canDelete = isDownloaded && !isDownloadingAny,
                    onClick = { onSelectProfile(profile) },
                    onDeleteClick = { onDeleteProfile(profile) }
                )
            }
        }

        when (downloadState) {
            is WhisperDownloadState.Downloading -> {
                val percent = (downloadState.fraction * 100f).roundToInt()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(
                            R.string.whisper_downloading_format,
                            downloadState.currentFileLabel,
                            percent,
                            downloadState.downloadedMb,
                            downloadState.totalMb
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    LinearProgressIndicator(
                        progress = { downloadState.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    )
                    OutlinedButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_cancel_download),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            is WhisperDownloadState.Error -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.whisper_download_error_format,
                            downloadState.message
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            WhisperDownloadState.Idle -> Unit
        }

        if (!isDownloadingAny && !isSelectedDownloaded) {
            FilledTonalButton(
                onClick = { onDownloadProfile(selectedProfile) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        R.string.action_download_whisper_format,
                        selectedProfile.approxSizeMb
                    ),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun WhisperProfileOptionTile(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    isDownloaded: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        label = "whisperTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "whisperTileBorder"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isDownloaded) {
                StatusPill(
                    text = stringResource(R.string.whisper_status_downloaded),
                    containerColor = SubFlowPalette.EmeraldActive.copy(alpha = 0.14f),
                    contentColor = SubFlowPalette.EmeraldActive
                )
                if (canDelete) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_whisper_model),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                StatusPill(
                    text = stringResource(R.string.whisper_status_not_downloaded),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun whisperProfileTitle(profile: WhisperModelProfile): String {
    return when (profile) {
        WhisperModelProfile.LOW_LATENCY -> stringResource(R.string.whisper_profile_low_latency_title)
        WhisperModelProfile.BALANCED -> stringResource(R.string.whisper_profile_balanced_title)
        WhisperModelProfile.HIGH_ACCURACY -> stringResource(R.string.whisper_profile_high_accuracy_title)
    }
}

@Composable
private fun whisperProfileDescription(profile: WhisperModelProfile): String {
    return when (profile) {
        WhisperModelProfile.LOW_LATENCY -> stringResource(
            R.string.whisper_profile_low_latency_desc,
            profile.approxSizeMb
        )

        WhisperModelProfile.BALANCED -> stringResource(
            R.string.whisper_profile_balanced_desc,
            profile.approxSizeMb
        )

        WhisperModelProfile.HIGH_ACCURACY -> stringResource(
            R.string.whisper_profile_high_accuracy_desc,
            profile.approxSizeMb
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageAndModelCard(
    sourceLanguage: SupportedLanguage,
    targetLanguage: SupportedLanguage,
    modelStatus: TranslationModelStatus,
    onSelectSourceLanguage: (SupportedLanguage) -> Unit,
    onSelectTargetLanguage: (SupportedLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onDownloadModel: () -> Unit
) {
    var activeSlot by rememberSaveable { mutableStateOf(ActiveLanguageSlot.SOURCE) }

    SectionCard(
        icon = Icons.Rounded.Translate,
        title = stringResource(R.string.section_language_model)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LanguageSlotPill(
                label = stringResource(R.string.hint_source_language),
                languageName = sourceLanguage.shortName,
                selected = activeSlot == ActiveLanguageSlot.SOURCE,
                onClick = { activeSlot = ActiveLanguageSlot.SOURCE },
                modifier = Modifier.weight(1f)
            )

            FilledTonalIconButton(
                onClick = onSwapLanguages,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = stringResource(R.string.action_swap_languages),
                    modifier = Modifier.size(22.dp)
                )
            }

            LanguageSlotPill(
                label = stringResource(R.string.hint_target_language),
                languageName = targetLanguage.shortName,
                selected = activeSlot == ActiveLanguageSlot.TARGET,
                onClick = { activeSlot = ActiveLanguageSlot.TARGET },
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = stringResource(
                if (activeSlot == ActiveLanguageSlot.SOURCE) {
                    R.string.label_selecting_source
                } else {
                    R.string.label_selecting_target
                }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SupportedLanguage.entries.forEach { language ->
                val isSelected = when (activeSlot) {
                    ActiveLanguageSlot.SOURCE -> language == sourceLanguage
                    ActiveLanguageSlot.TARGET -> language == targetLanguage
                }
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        when (activeSlot) {
                            ActiveLanguageSlot.SOURCE -> onSelectSourceLanguage(language)
                            ActiveLanguageSlot.TARGET -> onSelectTargetLanguage(language)
                        }
                    },
                    label = {
                        Text(
                            text = language.displayName,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        val isDownloading = modelStatus is TranslationModelStatus.Downloading
        val isReady = modelStatus is TranslationModelStatus.Ready

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = when (modelStatus) {
                    TranslationModelStatus.Ready -> Icons.Rounded.CloudDone
                    is TranslationModelStatus.Error -> Icons.Rounded.ErrorOutline
                    else -> Icons.Rounded.CloudDownload
                },
                contentDescription = null,
                tint = when (modelStatus) {
                    TranslationModelStatus.Ready -> SubFlowPalette.EmeraldActive
                    is TranslationModelStatus.Error -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                },
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = when (modelStatus) {
                    TranslationModelStatus.Checking -> stringResource(R.string.model_status_checking)
                    TranslationModelStatus.Ready -> stringResource(
                        R.string.model_status_ready_format,
                        sourceLanguage.shortName,
                        targetLanguage.shortName
                    )

                    TranslationModelStatus.Pending -> stringResource(
                        R.string.model_status_pending_format,
                        sourceLanguage.shortName,
                        targetLanguage.shortName
                    )

                    TranslationModelStatus.Downloading -> stringResource(
                        R.string.model_status_downloading_format,
                        sourceLanguage.shortName,
                        targetLanguage.shortName
                    )

                    is TranslationModelStatus.Error -> stringResource(
                        R.string.model_status_error_format,
                        modelStatus.message
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }

        if (isDownloading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
            )
        }

        FilledTonalButton(
            onClick = onDownloadModel,
            enabled = !isDownloading,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = if (isReady) Icons.Rounded.CloudDone else Icons.Rounded.CloudDownload,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = when (modelStatus) {
                    TranslationModelStatus.Ready -> stringResource(R.string.action_model_verified)
                    is TranslationModelStatus.Error -> stringResource(R.string.action_retry_download)
                    else -> stringResource(R.string.action_download_model)
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LanguageSlotPill(
    label: String,
    languageName: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        },
        label = "languageSlotBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "languageSlotBorder"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = languageName,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OutputModeCard(
    selectedMode: OutputMode,
    onSelectOutputMode: (OutputMode) -> Unit
) {
    SectionCard(
        icon = Icons.Rounded.SpatialAudio,
        title = stringResource(R.string.section_output_mode)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutputMode.entries.forEach { mode ->
                val (icon, titleRes, descriptionRes) = when (mode) {
                    OutputMode.SUBTITLES_ONLY -> Triple(
                        Icons.Rounded.Subtitles,
                        R.string.output_mode_subtitles_only,
                        R.string.output_mode_subtitles_only_desc
                    )

                    OutputMode.VOICE_DUBBING_ONLY -> Triple(
                        Icons.Rounded.RecordVoiceOver,
                        R.string.output_mode_voice_dubbing_only,
                        R.string.output_mode_voice_dubbing_only_desc
                    )

                    OutputMode.SUBTITLES_AND_VOICE -> Triple(
                        Icons.Rounded.SpatialAudio,
                        R.string.output_mode_subtitles_and_voice,
                        R.string.output_mode_subtitles_and_voice_desc
                    )
                }

                OutputModeOptionTile(
                    icon = icon,
                    title = stringResource(titleRes),
                    description = stringResource(descriptionRes),
                    selected = selectedMode == mode,
                    onClick = { onSelectOutputMode(mode) }
                )
            }
        }
    }
}

@Composable
private fun OutputModeOptionTile(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        label = "outputTileColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        label = "outputTileBorder"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                },
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            RadioButton(
                selected = selected,
                onClick = onClick
            )
        }
    }
}

@Composable
private fun PermissionsCard(
    uiState: SubFlowUiState,
    onRequestAudioPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit
) {
    val allGranted = uiState.grantedRequiredPermissions == uiState.totalRequiredPermissions
    SectionCard(
        icon = Icons.Rounded.Layers,
        title = stringResource(R.string.section_permissions),
        trailingBadge = {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (allGranted) {
                    SubFlowPalette.EmeraldActive.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = stringResource(
                        R.string.permissions_ready_counter_format,
                        uiState.grantedRequiredPermissions,
                        uiState.totalRequiredPermissions
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (allGranted) {
                        SubFlowPalette.EmeraldActive
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PermissionRow(
                icon = Icons.Rounded.Mic,
                title = stringResource(R.string.permission_audio_title),
                description = stringResource(R.string.permission_audio_desc),
                isGranted = uiState.hasAudioPermission,
                isRequired = true,
                onActionClick = onRequestAudioPermission
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionRow(
                icon = Icons.Rounded.NotificationsActive,
                title = stringResource(R.string.permission_notifications_title),
                description = stringResource(R.string.permission_notifications_desc),
                isGranted = !uiState.needsNotificationPermission || uiState.hasNotificationPermission,
                isRequired = uiState.needsNotificationPermission,
                onActionClick = onRequestNotificationPermission
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PermissionRow(
                icon = Icons.Rounded.Layers,
                title = stringResource(R.string.permission_overlay_title),
                description = stringResource(R.string.permission_overlay_desc),
                isGranted = uiState.hasOverlayPermission,
                isRequired = true,
                onActionClick = onRequestOverlayPermission
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    isRequired: Boolean,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isGranted) {
                SubFlowPalette.EmeraldActive.copy(alpha = 0.14f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            },
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) {
                        SubFlowPalette.EmeraldActive
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!isRequired) {
            StatusPill(
                text = stringResource(R.string.status_not_required),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (isGranted) {
            StatusPill(
                text = stringResource(R.string.status_granted),
                containerColor = SubFlowPalette.EmeraldActive.copy(alpha = 0.14f),
                contentColor = SubFlowPalette.EmeraldActive
            )
        } else {
            FilledTonalButton(
                onClick = onActionClick,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.action_activate),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun QuickSettingsTipCard() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.quick_tile_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.quick_tile_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    icon: ImageVector,
    title: String,
    trailingBadge: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                trailingBadge?.invoke()
            }
            content()
        }
    }
}

@Preview(name = "SubFlow Light", showSystemUi = true)
@Composable
private fun SubFlowScreenLightPreview() {
    SubFlowTheme(darkTheme = false) {
        SubFlowScreen(
            uiState = SubFlowUiState(
                isServiceRunning = false,
                sourceLanguage = SupportedLanguage.ENGLISH,
                targetLanguage = SupportedLanguage.SPANISH,
                outputMode = OutputMode.SUBTITLES_ONLY,
                selectedWhisperProfile = WhisperModelProfile.LOW_LATENCY,
                downloadedWhisperProfiles = setOf(WhisperModelProfile.LOW_LATENCY),
                hasAudioPermission = true,
                needsNotificationPermission = true,
                hasNotificationPermission = true,
                hasOverlayPermission = false,
                missingBundledAssets = emptyList(),
                modelStatus = TranslationModelStatus.Ready
            ),
            onToggleService = {},
            onSelectWhisperProfile = {},
            onDownloadWhisperModel = {},
            onCancelWhisperDownload = {},
            onDeleteWhisperModel = {},
            onSelectSourceLanguage = {},
            onSelectTargetLanguage = {},
            onSwapLanguages = {},
            onDownloadModel = {},
            onSelectOutputMode = {},
            onRequestAudioPermission = {},
            onRequestNotificationPermission = {},
            onRequestOverlayPermission = {}
        )
    }
}

@Preview(name = "SubFlow Dark Downloading", showSystemUi = true)
@Composable
private fun SubFlowScreenDarkActivePreview() {
    SubFlowTheme(darkTheme = true) {
        SubFlowScreen(
            uiState = SubFlowUiState(
                isServiceRunning = true,
                serviceDetailMessage = "Escuchando (Español → Italiano)",
                sourceLanguage = SupportedLanguage.SPANISH,
                targetLanguage = SupportedLanguage.ITALIAN,
                outputMode = OutputMode.SUBTITLES_AND_VOICE,
                selectedWhisperProfile = WhisperModelProfile.HIGH_ACCURACY,
                downloadedWhisperProfiles = setOf(WhisperModelProfile.LOW_LATENCY),
                whisperDownloadState = WhisperDownloadState.Downloading(
                    profile = WhisperModelProfile.HIGH_ACCURACY,
                    fraction = 0.45f,
                    downloadedMb = 161,
                    totalMb = 358,
                    currentFileLabel = "decoder.onnx"
                ),
                hasAudioPermission = true,
                needsNotificationPermission = true,
                hasNotificationPermission = true,
                hasOverlayPermission = true,
                missingBundledAssets = emptyList(),
                modelStatus = TranslationModelStatus.Ready
            ),
            onToggleService = {},
            onSelectWhisperProfile = {},
            onDownloadWhisperModel = {},
            onCancelWhisperDownload = {},
            onDeleteWhisperModel = {},
            onSelectSourceLanguage = {},
            onSelectTargetLanguage = {},
            onSwapLanguages = {},
            onDownloadModel = {},
            onSelectOutputMode = {},
            onRequestAudioPermission = {},
            onRequestNotificationPermission = {},
            onRequestOverlayPermission = {}
        )
    }
}
