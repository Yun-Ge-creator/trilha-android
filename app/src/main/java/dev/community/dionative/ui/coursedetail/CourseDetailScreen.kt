package dev.community.dionative.ui.coursedetail

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.ui.components.CategoryBadge
import dev.community.dionative.ui.components.GradientProgressBar
import dev.community.dionative.ui.components.LessonStatusIcon
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    viewModel: CourseDetailViewModel,
    onBack: () -> Unit,
    onOpenLesson: (trackId: String, lessonId: String) -> Unit
) {
    val track by viewModel.track.collectAsState()
    val isLoadingModules by viewModel.isLoadingModules.collectAsState()
    val expandedModules = remember { mutableStateMapOf<String, Boolean>() }

    Scaffold(
        containerColor = DioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = track?.category ?: "Detalhes da Formação",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (track != null) {
                        IconButton(onClick = viewModel::refreshModules) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.Refresh,
                                contentDescription = "Atualizar módulos",
                                tint = DioTextPrimary
                            )
                        }
                        IconButton(onClick = viewModel::toggleFavorite) {
                            Icon(
                                imageVector = if (track!!.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Favoritar",
                                tint = if (track!!.isFavorite) DioMagenta else DioTextPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DioSurface,
                    titleContentColor = DioTextPrimary,
                    navigationIconContentColor = DioTextPrimary
                )
            )
        }
    ) { innerPadding ->
        val currentTrack = track
        if (currentTrack == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("Formação não encontrada.", color = DioTextSecondary)
            }
            return@Scaffold
        }

        val nextLesson = currentTrack.nextLessonToResume()

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isLoadingModules) {
                item {
                    androidx.compose.material3.LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = DioViolet,
                        trackColor = DioSurface
                    )
                }
            }
            // Header card with overall progress % and primary "Continuar de onde parei" CTA
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(DioSurface)
                        .border(1.dp, DioBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CategoryBadge(
                        text = "${currentTrack.category} · ${currentTrack.level}",
                        accentColor = Color(currentTrack.accentHex)
                    )
                    Text(
                        text = currentTrack.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = DioTextPrimary
                    )
                    Text(
                        text = currentTrack.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = DioTextSecondary
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Progresso geral (${currentTrack.completedLessons}/${currentTrack.totalLessons} aulas)",
                            style = MaterialTheme.typography.labelMedium,
                            color = DioTextSecondary
                        )
                        Text(
                            text = "${currentTrack.progressPercent}%",
                            style = MaterialTheme.typography.titleSmall,
                            color = DioViolet
                        )
                    }

                    GradientProgressBar(progress = currentTrack.progressFraction, heightDp = 8)

                    if (nextLesson != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { onOpenLesson(currentTrack.id, nextLesson.id) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DioMagenta)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text("Continuar de onde parei", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Módulos do Curso",
                    style = MaterialTheme.typography.titleLarge,
                    color = DioTextPrimary
                )
            }

            itemsIndexed(currentTrack.modules, key = { _, mod -> mod.id }) { index, module ->
                val isExpanded = expandedModules[module.id] ?: (index == 0)
                ModuleAccordionCard(
                    module = module,
                    expanded = isExpanded,
                    onToggleExpand = { expandedModules[module.id] = !isExpanded },
                    onLessonClick = { lesson -> onOpenLesson(currentTrack.id, lesson.id) }
                )
            }
        }
    }
}

@Composable
private fun ModuleAccordionCard(
    module: CourseModule,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onLessonClick: (Lesson) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DioSurface)
            .border(1.dp, DioBorder, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = DioTextPrimary
                )
                Text(
                    text = "${module.completedCount}/${module.totalCount} concluídas · ${module.totalDurationMinutes} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = DioTextSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Recolher módulo" else "Expandir módulo",
                tint = DioTextSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                module.lessons.forEach { lesson ->
                    HorizontalDivider(color = DioBorder.copy(alpha = 0.6f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLessonClick(lesson) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LessonStatusIcon(status = lesson.status)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lesson.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DioTextPrimary
                            )
                            Text(
                                text = "${lesson.durationMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = DioTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
