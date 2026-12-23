package tech.krvnium.campusbrain.ui.inbox

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.documents.ImportPdfUseCase
import tech.krvnium.campusbrain.domain.documents.PdfImportResult

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class InboxViewModel(
    private val documentRepository: DocumentRepository,
) : ViewModel() {
    private val importPdfUseCase = ImportPdfUseCase(documentRepository)
    private val selectedCategory = MutableStateFlow<DocumentCategory?>(null)
    private val query = MutableStateFlow("")
    private val mutableState = MutableStateFlow(InboxUiState())
    val state = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            selectedCategory
                .flatMapLatest { category ->
                    documentRepository.observeDocuments(category).catch { failure ->
                        mutableState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = failure.message ?: "Could not load local documents.",
                            )
                        }
                        emit(emptyList())
                    }
                }
                .collect { documents ->
                    mutableState.update { it.copy(isLoading = false, documents = documents) }
                }
        }
        viewModelScope.launch {
            combine(
                query.debounce(SEARCH_DEBOUNCE_MILLIS),
                selectedCategory,
            ) { currentQuery, category -> currentQuery to category }
                .flatMapLatest { (currentQuery, category) ->
                    if (currentQuery.isBlank()) {
                        flowOf(emptyList())
                    } else {
                        documentRepository.search(currentQuery, category).catch { failure ->
                            mutableState.update {
                                it.copy(errorMessage = failure.message ?: "Local search failed.")
                            }
                            emit(emptyList())
                        }
                    }
                }
                .collect { results ->
                    mutableState.update { it.copy(searchResults = results, isSearching = false) }
                }
        }
    }

    fun setCategory(category: DocumentCategory?) {
        selectedCategory.value = category
        mutableState.update {
            it.copy(
                category = category,
                isSearching = it.query.isNotBlank(),
                errorMessage = null,
            )
        }
    }

    fun setSearchQuery(value: String) {
        query.value = value
        mutableState.update {
            it.copy(
                query = value,
                isSearching = value.isNotBlank(),
                errorMessage = null,
                searchResults = if (value.isBlank()) emptyList() else it.searchResults,
            )
        }
    }

    fun importPdf(uri: String, category: DocumentCategory) {
        viewModelScope.launch {
            mutableState.update { it.copy(isImporting = true, errorMessage = null, noticeMessage = null) }
            try {
                when (val result = importPdfUseCase(uri, category)) {
                    is PdfImportResult.Imported -> mutableState.update {
                        it.copy(isImporting = false, noticeMessage = "Imported ${result.document.title}")
                    }
                    is PdfImportResult.Duplicate -> mutableState.update {
                        it.copy(isImporting = false, noticeMessage = "Already imported ${result.existingDocument.title}")
                    }
                    is PdfImportResult.Failed -> mutableState.update {
                        it.copy(isImporting = false, errorMessage = result.message)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = failure.message ?: "The PDF could not be imported.",
                    )
                }
            }
        }
    }

    fun importPdfs(uris: List<String>, category: DocumentCategory) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            mutableState.update {
                it.copy(
                    isImporting = true,
                    importCurrent = 0,
                    importTotal = uris.size,
                    errorMessage = null,
                    noticeMessage = null,
                )
            }
            try {
                val results = importPdfUseCase(uris, category) { current, total ->
                    mutableState.update {
                        it.copy(importCurrent = current, importTotal = total)
                    }
                }
                val importedCount = results.count { it is PdfImportResult.Imported }
                val duplicateCount = results.count { it is PdfImportResult.Duplicate }
                val failures = results.filterIsInstance<PdfImportResult.Failed>()
                val summary = buildString {
                    append("Import complete: $importedCount imported, $duplicateCount duplicates, ${failures.size} failed.")
                    if (failures.isNotEmpty()) {
                        append(" Reasons: ")
                        append(failures.joinToString("; ") { it.message })
                    }
                }
                mutableState.update {
                    it.copy(
                        isImporting = false,
                        importCurrent = 0,
                        importTotal = 0,
                        errorMessage = summary.takeIf { failures.isNotEmpty() },
                        noticeMessage = summary.takeIf { failures.isEmpty() },
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.e("CampusBrainImport", "Import failed for ${uris.joinToString()}", failure)
                mutableState.update {
                    it.copy(
                        isImporting = false,
                        importCurrent = 0,
                        importTotal = 0,
                        errorMessage = failure.message ?: failure.javaClass.simpleName,
                    )
                }
            }
        }
    }

    fun openDocument(documentId: Long) {
        viewModelScope.launch {
            val selectedDocument = mutableState.value.documents.firstOrNull { it.id == documentId }
            mutableState.update {
                it.copy(
                    selectedDocument = selectedDocument,
                    selectedPages = emptyList(),
                    isLoadingDetail = true,
                    errorMessage = null,
                )
            }
            try {
                val pages = documentRepository.getPages(documentId)
                mutableState.update { state ->
                    state.copy(selectedPages = pages, isLoadingDetail = false)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(
                        isLoadingDetail = false,
                        errorMessage = failure.message ?: "Could not load extracted document text.",
                    )
                }
            }
        }
    }

    fun closeDocument() {
        mutableState.update {
            it.copy(selectedDocument = null, selectedPages = emptyList(), isLoadingDetail = false)
        }
    }

    fun deleteDocument(documentId: Long) {
        viewModelScope.launch {
            try {
                documentRepository.deleteDocument(documentId)
                mutableState.update {
                    it.copy(
                        selectedDocument = null,
                        selectedPages = emptyList(),
                        noticeMessage = "Document deleted",
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(errorMessage = failure.message ?: "Could not delete the document.")
                }
            }
        }
    }

    fun reprocessDocument(documentId: Long) {
        viewModelScope.launch {
            mutableState.update { it.copy(isImporting = true, errorMessage = null, noticeMessage = null) }
            try {
                when (val result = documentRepository.reprocessDocument(documentId)) {
                    is PdfImportResult.Imported -> mutableState.update {
                        it.copy(isImporting = false, noticeMessage = "Reprocessed ${result.document.title}")
                    }
                    is PdfImportResult.Duplicate -> mutableState.update {
                        it.copy(isImporting = false, noticeMessage = "Already imported ${result.existingDocument.title}")
                    }
                    is PdfImportResult.Failed -> mutableState.update {
                        it.copy(isImporting = false, errorMessage = result.message)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                mutableState.update {
                    it.copy(
                        isImporting = false,
                        errorMessage = failure.message ?: "Could not reprocess the document.",
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        mutableState.update { it.copy(errorMessage = null, noticeMessage = null) }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 250L
    }
}
