package tech.krvnium.campusbrain.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.DocumentProcessingStatus
import tech.krvnium.campusbrain.domain.documents.DocumentSearchResult

@Composable
fun DocumentCard(
    document: AcademicDocument,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onReprocess: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Description, contentDescription = null)
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(document.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        document.category.displayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ProcessingStatusBadge(document.processingStatus)
            }
            Text(
                "${document.pageCount} ${if (document.pageCount == 1) "page" else "pages"} · ${formatImportedAt(document.importedAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            document.errorMessage?.let { error ->
                Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onReprocess) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null)
                    Text("Reprocess")
                }
                TextButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = null)
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
fun DocumentSearchCard(
    result: DocumentSearchResult,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    result.documentTitle,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                AssistChip(onClick = onClick, label = { Text("p. ${result.pageNumber}") })
            }
            Text(
                result.snippet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProcessingStatusBadge(status: DocumentProcessingStatus) {
    val label = when (status) {
        DocumentProcessingStatus.PROCESSING -> "Processing"
        DocumentProcessingStatus.READY -> "Ready"
        DocumentProcessingStatus.SCANNED_OR_EMPTY -> "No text"
        DocumentProcessingStatus.FAILED -> "Error"
    }
    val color = when (status) {
        DocumentProcessingStatus.READY -> MaterialTheme.colorScheme.primaryContainer
        DocumentProcessingStatus.PROCESSING -> MaterialTheme.colorScheme.secondaryContainer
        DocumentProcessingStatus.SCANNED_OR_EMPTY,
        DocumentProcessingStatus.FAILED -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (status) {
        DocumentProcessingStatus.READY -> MaterialTheme.colorScheme.onPrimaryContainer
        DocumentProcessingStatus.PROCESSING -> MaterialTheme.colorScheme.onSecondaryContainer
        DocumentProcessingStatus.SCANNED_OR_EMPTY,
        DocumentProcessingStatus.FAILED -> MaterialTheme.colorScheme.onErrorContainer
    }
    Surface(color = color, contentColor = contentColor, shape = MaterialTheme.shapes.small) {
        Text(label, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall)
    }
}

private fun formatImportedAt(epochMillis: Long): String =
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
        .format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
