package tech.krvnium.campusbrain.ui.inbox

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.ui.screens.EmptyStateCard

@Composable
fun InboxRoute(
    contentPadding: PaddingValues,
    viewModel: InboxViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pendingUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var showImportChooser by remember { mutableStateOf(false) }
    val documentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingUris = uris
    }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(20),
    ) { uris ->
        pendingUris = uris
    }

    InboxScreenContent(
        state = state,
        contentPadding = contentPadding,
        onImportClick = { showImportChooser = true },
        onQueryChange = viewModel::setSearchQuery,
        onCategoryChange = viewModel::setCategory,
        onOpenDocument = viewModel::openDocument,
        onReprocessDocument = viewModel::reprocessDocument,
        onDeleteDocument = { pendingDeleteId = it },
    )

    if (showImportChooser) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showImportChooser = false },
            title = { Text("Choose what to import") },
            text = {
                Column {
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showImportChooser = false
                            documentLauncher.launch(arrayOf("application/pdf", "image/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("PDFs & Files")
                    }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            showImportChooser = false
                            photoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Photos & Screenshots")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showImportChooser = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (pendingUris.isNotEmpty()) {
        CategoryPickerDialog(
            uris = pendingUris,
            onCategorySelected = { uris, category ->
                viewModel.importPdfs(uris.map(Uri::toString), category)
                pendingUris = emptyList()
            },
            onDismiss = { pendingUris = emptyList() },
        )
    }

    state.selectedDocument?.let { document ->
        DocumentDetailSheet(
            document = document,
            pages = state.selectedPages,
            isLoading = state.isLoadingDetail,
            onDismiss = viewModel::closeDocument,
            onReprocess = { viewModel.reprocessDocument(document.id) },
            onDelete = { pendingDeleteId = document.id },
        )
    }

    val deleteTarget = pendingDeleteId?.let { id -> state.documents.firstOrNull { it.id == id } }
    if (deleteTarget != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete document?") },
            text = { Text("${deleteTarget.title} and its extracted text will be removed from this device.") },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        viewModel.deleteDocument(deleteTarget.id)
                        pendingDeleteId = null
                    },
                ) { Text("Delete") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun InboxScreenContent(
    state: InboxUiState,
    contentPadding: PaddingValues,
    onImportClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (DocumentCategory?) -> Unit,
    onOpenDocument: (Long) -> Unit,
    onReprocessDocument: (Long) -> Unit,
    onDeleteDocument: (Long) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Inbox", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Your academic overview",
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
                Button(
                    onClick = onImportClick,
                    enabled = !state.isImporting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Import")
                }
                Text(
                    "Your documents stay on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.isImporting) {
                    if (state.importTotal > 0) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LinearProgressIndicator(
                                progress = {
                                    state.importCurrent.toFloat() / state.importTotal.toFloat()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Importing ${state.importCurrent} of ${state.importTotal}…")
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator()
                            Text("Reprocessing locally…")
                        }
                    }
                }
                state.errorMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
                state.noticeMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.primary)
                }
                CategoryFilterRow(
                    selectedCategory = state.category,
                    onCategoryChange = onCategoryChange,
                )
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search document text") },
                    leadingIcon = {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                    },
                    placeholder = { Text("Search on this device") },
                )
            }
        }

        if (state.isLoading) {
            item {
                CircularProgressIndicator(modifier = Modifier.padding(horizontal = 24.dp))
            }
        } else if (state.query.isNotBlank()) {
            when {
                state.isSearching -> item {
                    Text(
                        "Searching locally…",
                        modifier = Modifier.padding(horizontal = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                state.searchResults.isEmpty() -> item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Search,
                        title = "No matching text found",
                        description = "Try another term or choose a different category.",
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
                else -> items(state.searchResults, key = { "hit-${it.chunkId}" }) { hit ->
                    DocumentSearchCard(
                        result = hit,
                        modifier = Modifier.padding(horizontal = 24.dp),
                        onClick = { onOpenDocument(hit.documentId) },
                    )
                }
            }
        } else if (state.documents.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Description,
                    title = state.category?.let { "No ${it.displayName.lowercase()} documents" }
                        ?: "Your academic inbox is empty",
                    description = if (state.category == null) {
                        "Import a PDF notice, timetable, or syllabus to get started."
                    } else {
                        "No imported documents match this category yet."
                    },
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Button(
                    onClick = onImportClick,
                    enabled = !state.isImporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                ) {
                    Text("Import documents")
                }
            }
        } else {
            items(state.documents, key = { document -> document.id }) { document ->
                DocumentCard(
                    document = document,
                    modifier = Modifier.padding(horizontal = 24.dp),
                    onOpen = { onOpenDocument(document.id) },
                    onReprocess = { onReprocessDocument(document.id) },
                    onDelete = { onDeleteDocument(document.id) },
                )
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    selectedCategory: DocumentCategory?,
    onCategoryChange: (DocumentCategory?) -> Unit,
) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedCategory == null,
            onClick = { onCategoryChange(null) },
            label = { Text("All") },
        )
        DocumentCategory.entries.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onCategoryChange(category) },
                label = { Text(category.displayName) },
            )
        }
    }
}
