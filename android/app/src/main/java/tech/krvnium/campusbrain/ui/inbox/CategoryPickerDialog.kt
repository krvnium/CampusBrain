package tech.krvnium.campusbrain.ui.inbox

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tech.krvnium.campusbrain.domain.documents.DocumentCategory

@Composable
fun CategoryPickerDialog(
    uris: List<Uri>,
    onCategorySelected: (List<Uri>, DocumentCategory) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose a document category") },
        text = {
            Column {
                DocumentCategory.entries.forEach { category ->
                    TextButton(
                        onClick = { onCategorySelected(uris, category) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(category.displayName)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
