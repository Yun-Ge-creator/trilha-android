package dev.community.dionative.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.community.dionative.BuildConfig
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = DioBackground,
        topBar = {
            TopAppBar(
                title = { Text("Sobre", style = MaterialTheme.typography.titleMedium) },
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioMagenta.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Aviso de Projeto Não Oficial",
                    style = MaterialTheme.typography.titleMedium,
                    color = DioMagenta
                )
                Text(
                    text = "O DIO Native é um cliente Android 100% open-source desenvolvido de forma independente pela comunidade. Este aplicativo não possui vínculo, patrocínio ou endosso oficial da DIO (Digital Innovation One).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DioTextPrimary
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(DioSurface)
                    .border(1.dp, DioBorder, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Privacidade e Segurança",
                    style = MaterialTheme.typography.titleMedium,
                    color = DioViolet
                )
                Text(
                    text = "• O login é realizado diretamente na página oficial web.dio.me.\n" +
                        "• Cookies de sessão e tokens ficam armazenados exclusivamente no seu aparelho via EncryptedSharedPreferences.\n" +
                        "• Suas anotações ficam salvas localmente em banco Room/SQLite.\n" +
                        "• Zero telemetria, zero anúncios e código-fonte auditável sob licença MIT.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DioTextSecondary
                )
            }

            Text(
                text = "Versão ${BuildConfig.VERSION_NAME} · Kotlin + Jetpack Compose + Material 3",
                style = MaterialTheme.typography.labelMedium,
                color = DioTextSecondary
            )
        }
    }
}
