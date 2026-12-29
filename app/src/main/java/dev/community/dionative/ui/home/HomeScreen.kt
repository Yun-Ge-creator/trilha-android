package dev.community.dionative.ui.home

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.ui.components.CategoryBadge
import dev.community.dionative.ui.components.GradientProgressBar
import dev.community.dionative.ui.components.StatusPill
import dev.community.dionative.ui.theme.DioAmber
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioSurfaceVariant
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenTrack: (String) -> Unit,
    onOpenLesson: (trackId: String, lessonId: String) -> Unit,
    onOpenLogin: () -> Unit,
    onOpenInspector: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DioBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Olá, ${state.userName}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = DioTextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    StatusPill(
                        text = if (state.dataSourceMode == DataSourceMode.DEMO) {
                            "Modo Demo ativo"
                        } else if (state.isAuthenticated) {
                            "Modo Real · Conectado"
                        } else {
                            "Modo Real · Desconectado"
                        },
                        accentColor = when {
                            state.dataSourceMode == DataSourceMode.DEMO -> DioViolet
                            state.isAuthenticated -> DioEmerald
                            else -> DioAmber
                        }
                    )
                }

                IconButton(onClick = { viewModel.refresh() }) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = DioViolet
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Atualizar",
                            tint = DioTextPrimary
                        )
                    }
                }
            }
        }

        if (!state.statusMessage.isNullOrBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(DioSurface)
                        .border(1.dp, DioAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = state.statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DioTextPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!state.isAuthenticated && state.dataSourceMode == DataSourceMode.REAL) {
                            Button(
                                onClick = onOpenLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = DioViolet)
                            ) {
                                Text("Fazer Login na DIO")
                            }
                        } else {
                            Button(
                                onClick = onOpenInspector,
                                colors = ButtonDefaults.buttonColors(containerColor = DioViolet)
                            ) {
                                Text("Abrir Inspetor de API")
                            }
                        }
                    }
                }
            }
        }

        if (state.continueTrack != null && state.continueLesson != null) {
            item {
                ContinueWatchingCard(
                    track = state.continueTrack!!,
                    lesson = state.continueLesson!!,
                    onResume = {
                        onOpenLesson(state.continueTrack!!.id, state.continueLesson!!.id)
                    }
                )
            }
        } else if (state.dataSourceMode == DataSourceMode.REAL) {
            item {
                EmptyRealModeCard(
                    isAuthenticated = state.isAuthenticated,
                    onOpenLogin = onOpenLogin,
                    onSync = { viewModel.refresh() },
                    onOpenInspector = onOpenInspector
                )
            }
        }

        if (state.recentTracks.isNotEmpty()) {
            item {
                Text(
                    text = "Trilhas Recentes",
                    style = MaterialTheme.typography.titleLarge,
                    color = DioTextPrimary
                )
            }

            items(state.recentTracks, key = { it.id }) { track ->
                RecentTrackShortcutCard(
                    track = track,
                    onClick = { onOpenTrack(track.id) }
                )
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    track: CourseTrack,
    lesson: Lesson,
    onResume: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(DioSurface)
            .border(1.dp, DioBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onResume)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .background(DioSurfaceVariant)
        ) {
            if (track.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, DioSurface.copy(alpha = 0.94f))
                        )
                    )
            )
            CategoryBadge(
                text = "CONTINUAR ASSISTINDO",
                accentColor = DioMagenta,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(DioMagenta.copy(alpha = 0.92f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Continuar aula",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.labelMedium,
                color = DioViolet,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = lesson.title,
                style = MaterialTheme.typography.titleMedium,
                color = DioTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${track.completedLessons}/${track.totalLessons} aulas concluídas",
                    style = MaterialTheme.typography.bodySmall,
                    color = DioTextSecondary
                )
                Text(
                    text = "${track.progressPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = DioTextPrimary
                )
            }

            GradientProgressBar(progress = track.progressFraction)
        }
    }
}

@Composable
private fun RecentTrackShortcutCard(
    track: CourseTrack,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DioSurface)
            .border(1.dp, DioBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(DioSurfaceVariant)
        ) {
            if (track.thumbnailUrl.isNotBlank()) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = DioTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.category} · ${track.totalDurationMinutes} min",
                style = MaterialTheme.typography.bodySmall,
                color = DioTextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GradientProgressBar(
                    progress = track.progressFraction,
                    modifier = Modifier.weight(1f),
                    heightDp = 6
                )
                Text(
                    text = "${track.progressPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = DioTextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyRealModeCard(
    isAuthenticated: Boolean,
    onOpenLogin: () -> Unit,
    onSync: () -> Unit,
    onOpenInspector: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(DioSurface)
            .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (isAuthenticated) "Modo Real pronto para sincronizar" else "Conecte sua conta DIO.me",
            style = MaterialTheme.typography.titleMedium,
            color = DioTextPrimary
        )
        Text(
            text = if (isAuthenticated) {
                "Sincronize usando o endpoint mapeado no Inspetor de API ou extraia suas aulas diretamente do DOM autenticado."
            } else {
                "Faça login oficial em web.dio.me para capturar sua sessão com segurança ou volte para o Modo Demo em Perfil."
            },
            style = MaterialTheme.typography.bodySmall,
            color = DioTextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isAuthenticated) {
                Button(
                    onClick = onOpenLogin,
                    colors = ButtonDefaults.buttonColors(containerColor = DioMagenta)
                ) {
                    Text("Entrar na DIO")
                }
            } else {
                Button(
                    onClick = onSync,
                    colors = ButtonDefaults.buttonColors(containerColor = DioViolet)
                ) {
                    Text("Sincronizar")
                }
                Button(
                    onClick = onOpenInspector,
                    colors = ButtonDefaults.buttonColors(containerColor = DioSurfaceVariant)
                ) {
                    Text("Inspetor de API")
                }
            }
        }
    }
}
