package dev.community.dionative.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.community.dionative.core.util.YouTubeIntentLauncher
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.ui.components.LessonStatusIcon
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioSurfaceVariant
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    viewModel: LessonViewModel,
    sessionCookies: String = "",
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val noteDraft by viewModel.noteDraft.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var currentVideoSecond by remember { mutableIntStateOf(0) }
    var isFullscreen by remember { mutableStateOf(false) }

    val activeLesson = state.lesson
    var detectedVideoId by remember(activeLesson?.id) { mutableStateOf("") }
    val effectiveVideoId = activeLesson?.youtubeVideoId?.takeIf { it.isNotBlank() } ?: detectedVideoId
    val directMp4Url = activeLesson?.videoUrl.orEmpty()
    val hasYouTube = effectiveVideoId.isNotBlank()
    val hasMp4 = directMp4Url.isNotBlank()
    var useDirectMp4 by remember(activeLesson?.id) { mutableStateOf(!hasYouTube && hasMp4) }

    Scaffold(
        containerColor = DioBackground,
        topBar = {
            if (!isFullscreen) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = state.track?.title ?: "Aula",
                                style = MaterialTheme.typography.labelSmall,
                                color = DioViolet,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeLesson?.title ?: "Carregando aula...",
                                style = MaterialTheme.typography.titleSmall,
                                color = DioTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DioSurface,
                        titleContentColor = DioTextPrimary,
                        navigationIconContentColor = DioTextPrimary
                    )
                )
            }
        }
    ) { innerPadding ->
        if (activeLesson == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Aula não encontrada.", color = DioTextSecondary)
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Player priority: Direct MP4 (when chosen or only source) > Native YouTube > Authenticated WebView
            when {
                hasMp4 && (useDirectMp4 || !hasYouTube) -> {
                    DirectMp4PlayerSection(videoUrl = directMp4Url)
                }
                hasYouTube -> {
                    NativeYouTubePlayerSection(
                        videoId = effectiveVideoId,
                        selectedSpeed = state.playbackSpeed,
                        onSpeedSelected = viewModel::setPlaybackSpeed,
                        onCurrentSecondChanged = { currentVideoSecond = it },
                        onFullscreenChanged = { isFullscreen = it }
                    )
                }
                else -> {
                    DioLessonWebViewFallback(
                        lessonUrl = activeLesson.lessonUrl.ifBlank { state.track?.sourceUrl ?: "https://web.dio.me/" },
                        sessionCookies = sessionCookies,
                        onYouTubeDetected = { foundId ->
                            if (detectedVideoId.isBlank()) {
                                detectedVideoId = foundId
                            }
                        }
                    )
                }
            }

            // Optional source switch when a real DIO lesson provides both YouTube and direct MP4
            if (hasYouTube && hasMp4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DioSurface)
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fonte:",
                        style = MaterialTheme.typography.labelSmall,
                        color = DioTextSecondary
                    )
                    FilterChip(
                        selected = !useDirectMp4,
                        onClick = { useDirectMp4 = false },
                        label = { Text("YouTube", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DioViolet.copy(alpha = 0.28f),
                            selectedLabelColor = DioTextPrimary
                        )
                    )
                    FilterChip(
                        selected = useDirectMp4,
                        onClick = { useDirectMp4 = true },
                        label = { Text("Vídeo DIO (MP4)", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DioMagenta.copy(alpha = 0.28f),
                            selectedLabelColor = DioTextPrimary
                        )
                    )
                }
            }

            // Action controls: Open in YouTube App (or DIO browser fallback) + Previous / Mark Completed / Next
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DioBackground)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (hasYouTube) {
                            YouTubeIntentLauncher.openVideo(
                                context = context,
                                videoIdOrUrl = effectiveVideoId,
                                startSeconds = currentVideoSecond
                            )
                        } else if (hasMp4) {
                            YouTubeIntentLauncher.openExternalUrl(context, directMp4Url)
                        } else {
                            val fallbackUrl = activeLesson.lessonUrl.ifBlank {
                                state.track?.sourceUrl ?: "https://web.dio.me/"
                            }
                            YouTubeIntentLauncher.openExternalUrl(context, fallbackUrl)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        tint = DioMagenta,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = when {
                            hasYouTube -> "Abrir no App do YouTube (PiP / Tela Cheia)"
                            hasMp4 -> "Abrir Vídeo MP4 Externamente"
                            else -> "Abrir Aula no Navegador"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = DioTextPrimary
                    )
                }

                val isCompleted = activeLesson.status == LessonStatus.COMPLETED
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = viewModel::goToPreviousLesson,
                        enabled = state.previousLessonId != null,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Aula Anterior"
                        )
                    }

                    Button(
                        onClick = viewModel::toggleLessonCompleted,
                        modifier = Modifier
                            .weight(2.2f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCompleted) DioEmerald else DioViolet
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(
                            text = if (isCompleted) "Concluída" else "Marcar Concluída",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = viewModel::goToNextLesson,
                        enabled = state.nextLessonId != null,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Próxima Aula"
                        )
                    }
                }
            }

            // Bottom tabs: Module Lessons | Materials/Links | My Notes
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = DioSurface,
                contentColor = DioViolet
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Aulas", maxLines = 1) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Materiais", maxLines = 1) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Anotações", maxLines = 1) }
                )
            }

            when (selectedTab) {
                0 -> {
                    val moduleLessons = state.module?.lessons.orEmpty()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                text = state.module?.title ?: "Aulas do Módulo",
                                style = MaterialTheme.typography.titleSmall,
                                color = DioTextPrimary
                            )
                            if (activeLesson.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = activeLesson.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DioTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }

                        items(moduleLessons, key = { it.id }) { item ->
                            val isCurrent = item.id == activeLesson.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (isCurrent) DioSurfaceVariant else DioSurface)
                                    .border(
                                        1.dp,
                                        if (isCurrent) DioViolet else DioBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { viewModel.selectLesson(item.id) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LessonStatusIcon(status = item.status)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DioTextPrimary
                                    )
                                    Text(
                                        text = "${item.durationMinutes} min",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DioTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (activeLesson.materials.isEmpty()) {
                            item {
                                Text(
                                    text = "Nenhum material complementar vinculado a esta aula.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DioTextSecondary
                                )
                            }
                        } else {
                            items(activeLesson.materials, key = { it.id }) { mat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(DioSurface)
                                        .border(1.dp, DioBorder, RoundedCornerShape(14.dp))
                                        .clickable {
                                            YouTubeIntentLauncher.openExternalUrl(context, mat.url)
                                        }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mat.type,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DioViolet
                                        )
                                        Text(
                                            text = mat.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = DioTextPrimary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "Abrir link",
                                        tint = DioTextSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                2 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Minhas Anotações da Aula",
                                style = MaterialTheme.typography.titleSmall,
                                color = DioTextPrimary
                            )
                            Text(
                                text = if (state.noteSavedIndicator) "Salvo no Room ✓" else "Salvamento automático",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.noteSavedIndicator) DioEmerald else DioTextSecondary
                            )
                        }

                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = viewModel::onNoteChanged,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            placeholder = {
                                Text(
                                    "Escreva seus resumos, comandos ou insights desta aula...",
                                    color = DioTextSecondary
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = DioSurface,
                                unfocusedContainerColor = DioSurface,
                                focusedBorderColor = DioViolet,
                                unfocusedBorderColor = DioBorder,
                                focusedTextColor = DioTextPrimary,
                                unfocusedTextColor = DioTextPrimary
                            )
                        )
                    }
                }
            }
        }
    }
}
