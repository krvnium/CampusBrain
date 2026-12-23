package tech.krvnium.campusbrain.ui.inbox

import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.domain.documents.DocumentSearchResult
import tech.krvnium.campusbrain.domain.documents.ExtractedPage

data class InboxUiState(
    val isLoading: Boolean = true,
    val documents: List<AcademicDocument> = emptyList(),
    val category: DocumentCategory? = null,
    val query: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<DocumentSearchResult> = emptyList(),
    val isImporting: Boolean = false,
    val importCurrent: Int = 0,
    val importTotal: Int = 0,
    val errorMessage: String? = null,
    val noticeMessage: String? = null,
    val selectedDocument: AcademicDocument? = null,
    val selectedPages: List<ExtractedPage> = emptyList(),
    val isLoadingDetail: Boolean = false,
)
