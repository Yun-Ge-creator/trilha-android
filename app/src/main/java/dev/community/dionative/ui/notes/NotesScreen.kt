package dev.community.dionative.ui.notes

import android.content.Intent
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.community.dionative.domain.model.LessonNote
import dev.community.dionative.ui.theme.DioBackground
import dev.community.dionative.ui.theme.DioBorder
import dev.community.dionative.ui.theme.DioMagenta
import dev.community.dionative.ui.theme.DioSurface
import dev.community.dionative.ui.theme.DioTextPrimary
import dev.community.dionative.ui.theme.DioTextSecondary
import dev.community.dionative.ui.theme.DioViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onOpenLesson: (trackId: String, lessonId: String) -> Unit
) {
    val context = LocalContext.current
    val notes by viewModel.notes.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DioBackground)
            .padding(top = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Anotações",
                    style = MaterialTheme.typography.headlineLarge,
                    color = DioTextPrimary
                )
                Text(
                    text = "${notes.size} nota(s) salva(s) localmente",
                    style = MaterialTheme.typography.bodySmall,
                    color = DioTextSecondary
                )
            }

            Button(
                onClick = {
                    viewModel.exportMarkdown { markdown ->
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/markdown"
                            putExtra(Intent.EXTRA_SUBJECT, "Minhas Anotações — DIO Native")
                            putExtra(Intent.EXTRA_TEXT, markdown)
                        }
                        context.startActivity(
                            Intent.createChooser(sendIntent, "Exportar anotações em Markdown")
                        )
                    }
                },
                enabled = notes.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = DioViolet),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text("Markdown")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (notes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Nenhuma anotação ainda",
                        style = MaterialTheme.typography.titleMedium,
                        color = DioTextPrimary
                    )
                    Text(
                        text = "Abra qualquer aula e escreva na aba \"Minhas Anotações\". Tudo fica salvo offline no SQLite (Room) e pode ser exportado em Markdown.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DioTextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(notes, key = { it.lessonId }) { note ->
                    NoteCard(
                        note = note,
                        onOpen = { onOpenLesson(note.trackId, note.lessonId) },
                        onDelete = { viewModel.deleteNote(note.lessonId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: LessonNote,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale("pt", "BR"))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(DioSurface)
            .border(1.dp, DioBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.trackTitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = DioViolet,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = note.lessonTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = DioTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir anotação",
                    tint = DioMagenta
                )
            }
        }

        Text(
            text = note.content,
            style = MaterialTheme.typography.bodyMedium,
            color = DioTextSecondary,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = "Atualizado em ${formatter.format(Date(note.updatedAtEpochMs))}",
            style = MaterialTheme.typography.labelSmall,
            color = DioTextSecondary.copy(alpha = 0.7f)
        )
    }
}
