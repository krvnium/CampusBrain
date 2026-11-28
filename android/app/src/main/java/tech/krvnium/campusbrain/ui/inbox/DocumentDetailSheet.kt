package tech.krvnium.campusbrain.ui.inbox

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.ExtractedPage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailSheet(
    document: AcademicDocument,
    pages: List<ExtractedPage>,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onReprocess: () -> Unit,
    onDelete: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(document.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                "${document.category.displayName} · ${document.pageCount} ${if (document.pageCount == 1) "page" else "pages"}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            document.errorMessage?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onReprocess) { Text("Reprocess") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
            if (isLoading) {
                CircularProgressIndicator()
            } else if (pages.isEmpty()) {
                Text("No page text is available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                pages.forEach { page ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Page ${page.pageNumber}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                page.text.ifBlank { "No extractable text on this page." },
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
