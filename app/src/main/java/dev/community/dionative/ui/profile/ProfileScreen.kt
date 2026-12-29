package dev.community.dionative.ui.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.PlaybackSpeedOption
import dev.community.dionative.domain.model.PlayerQualityPreference
import dev.community.dionative.ui.components.StatusPill
import dev.community.dionative.ui.theme.DioAmber
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioEmerald
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenLogin: () -> Unit,
    onOpenInspector: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val isRealMode = state.preferences.dataSourceMode == DataSourceMode.REAL

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DioBackground),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Perfil & Ajustes",
                style = MaterialTheme.typography.headlineLarge,
                color = DioTextPrimary
            )
        }

        // Session Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sessão DIO.me",
                        style = MaterialTheme.typography.titleMedium,
                        color = DioTextPrimary
                    )
                    StatusPill(
                        text = if (state.session.isAuthenticated) "Conectado" else "Desconectado",
                        accentColor = if (state.session.isAuthenticated) DioEmerald else DioAmber
                    )
                }

                Text(
                    text = if (state.session.isAuthenticated) {
                        val tokenInfo = if (state.session.bearerToken.isNotBlank()) "Cookies + Token JWT" else "Cookies de sessão"
                        "Credenciais salvas com criptografia local ($tokenInfo)."
                    } else {
                        "Faça login diretamente em web.dio.me (OAuth Google/GitHub) sem compartilhar sua senha com terceiros."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = DioTextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onOpenLogin,
                        colors = ButtonDefaults.buttonColors(containerColor = DioViolet)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text(if (state.session.isAuthenticated) "Renovar Login" else "Entrar na DIO")
                    }

                    if (state.session.isAuthenticated) {
                        OutlinedButton(onClick = {
                            viewModel.logout()
                            Toast.makeText(context, "Sessão desconectada.", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp),
                                tint = DioMagenta
                            )
                            Text("Sair", color = DioMagenta)
                        }
                    }
                }
            }
        }

        // Data Source Switcher (Demo vs Real)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isRealMode) DataSourceMode.REAL.title else DataSourceMode.DEMO.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = DioTextPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isRealMode) DataSourceMode.REAL.subtitle else DataSourceMode.DEMO.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = DioTextSecondary
                        )
                    }
                    Switch(
                        checked = isRealMode,
                        onCheckedChange = { enabled ->
                            viewModel.setDataSourceMode(
                                if (enabled) DataSourceMode.REAL else DataSourceMode.DEMO
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = DioTextPrimary,
                            checkedTrackColor = DioMagenta
                        )
                    )
                }
            }
        }

        // Player preferences
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Player de Vídeo",
                    style = MaterialTheme.typography.titleMedium,
                    color = DioTextPrimary
                )

                Text(
                    text = "Velocidade padrão",
                    style = MaterialTheme.typography.labelMedium,
                    color = DioTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlaybackSpeedOption.entries.forEach { speed ->
                        FilterChip(
                            selected = state.preferences.defaultPlaybackSpeed == speed,
                            onClick = { viewModel.setDefaultSpeed(speed) },
                            label = { Text(speed.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DioViolet.copy(alpha = 0.25f),
                                selectedLabelColor = DioTextPrimary
                            )
                        )
                    }
                }

                Text(
                    text = "Preferência de qualidade",
                    style = MaterialTheme.typography.labelMedium,
                    color = DioTextSecondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlayerQualityPreference.entries.forEach { quality ->
                        FilterChip(
                            selected = state.preferences.playerQuality == quality,
                            onClick = { viewModel.setPlayerQuality(quality) },
                            label = { Text(quality.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DioViolet.copy(alpha = 0.25f),
                                selectedLabelColor = DioTextPrimary
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Priorizar App do YouTube",
                            style = MaterialTheme.typography.titleSmall,
                            color = DioTextPrimary
                        )
                        Text(
                            text = "Destaca o atalho para abrir vídeos no YouTube (PiP).",
                            style = MaterialTheme.typography.bodySmall,
                            color = DioTextSecondary
                        )
                    }
                    Switch(
                        checked = state.preferences.preferExternalYouTube,
                        onCheckedChange = viewModel::setPreferExternalYouTube
                    )
                }
            }
        }

        // Utilities & Hidden API Inspector & About
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
            ) {
                SettingsActionRow(
                    icon = Icons.Rounded.BugReport,
                    title = "Diagnóstico / Inspetor de API",
                    subtitle = "Interceptar fetch/XHR reais da DIO e copiar JSON",
                    onClick = onOpenInspector
                )
                SettingsActionRow(
                    icon = Icons.Rounded.CleaningServices,
                    title = "Limpar cache local",
                    subtitle = "Remove imagens em cache e dados temporários da WebView",
                    onClick = {
                        viewModel.clearCache(context)
                        Toast.makeText(context, "Cache limpo com sucesso!", Toast.LENGTH_SHORT).show()
                    }
                )
                SettingsActionRow(
                    icon = Icons.Rounded.Info,
                    title = "Sobre o DIO Native",
                    subtitle = "Projeto open-source não oficial da comunidade (MIT)",
                    onClick = onOpenAbout
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = DioViolet)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = DioTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DioTextSecondary
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = DioTextSecondary
        )
    }
}
