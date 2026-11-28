package tech.krvnium.campusbrain.ui.inbox

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import tech.krvnium.campusbrain.domain.documents.AcademicDocument
import tech.krvnium.campusbrain.domain.documents.DocumentCategory
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.documents.DocumentSearchResult
import tech.krvnium.campusbrain.domain.documents.DocumentProcessingStatus
import tech.krvnium.campusbrain.domain.documents.ExtractedPage
import tech.krvnium.campusbrain.domain.documents.PdfImportResult

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialStateLoadsDocumentsFromRepository() = runTest(mainDispatcherRule.dispatcher) {
        val expected = document(id = 1, title = "Exam notice")
        val repository = FakeDocumentRepository().apply {
            documents.value = listOf(expected)
        }
        val viewModel = InboxViewModel(repository)

        runCurrent()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals(listOf(expected), viewModel.state.value.documents)
    }

    @Test
    fun documentLoadFailureStopsLoadingAndSurfacesError() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeDocumentRepository().apply {
            documentsFailureMessage = "Local database unavailable"
        }
        val viewModel = InboxViewModel(repository)

        runCurrent()

        assertFalse(viewModel.state.value.isLoading)
        assertEquals("Local database unavailable", viewModel.state.value.errorMessage)
    }

    @Test
    fun searchDebouncesAndPassesSelectedCategory() = runTest(mainDispatcherRule.dispatcher) {
        val hit = DocumentSearchResult(
            chunkId = 8,
            documentId = 4,
            documentTitle = "Exam notice",
            pageNumber = 3,
            snippet = "mid-semester exam",
        )
        val repository = FakeDocumentRepository().apply {
            searchResults = listOf(hit)
        }
        val viewModel = InboxViewModel(repository)

        viewModel.setCategory(DocumentCategory.NOTICE)
        viewModel.setSearchQuery("mid-semester")
        assertTrue(viewModel.state.value.isSearching)
        advanceTimeBy(250)
        runCurrent()

        assertFalse(viewModel.state.value.isSearching)
        assertEquals("mid-semester", repository.lastSearchQuery)
        assertEquals(DocumentCategory.NOTICE, repository.lastSearchCategory)
        assertEquals(listOf(hit), viewModel.state.value.searchResults)
    }

    @Test
    fun searchFailureStopsLoadingAndSurfacesError() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeDocumentRepository().apply {
            searchFailureMessage = "Local index unavailable"
        }
        val viewModel = InboxViewModel(repository)

        viewModel.setSearchQuery("exam")
        advanceTimeBy(250)
        runCurrent()

        assertFalse(viewModel.state.value.isSearching)
        assertEquals("Local index unavailable", viewModel.state.value.errorMessage)
    }

    @Test
    fun successfulImportReportsImportedDocument() = runTest(mainDispatcherRule.dispatcher) {
        val imported = document(id = 2, title = "Timetable")
        val repository = FakeDocumentRepository().apply {
            importResult = PdfImportResult.Imported(imported)
        }
        val viewModel = InboxViewModel(repository)

        viewModel.importPdf("content://picked/timetable", DocumentCategory.TIMETABLE)
        runCurrent()

        assertFalse(viewModel.state.value.isImporting)
        assertEquals("Imported Timetable", viewModel.state.value.noticeMessage)
        assertEquals("content://picked/timetable", repository.lastImportedUri)
    }

    @Test
    fun duplicateImportReportsExistingDocument() = runTest(mainDispatcherRule.dispatcher) {
        val existing = document(id = 3, title = "Syllabus")
        val repository = FakeDocumentRepository().apply {
            importResult = PdfImportResult.Duplicate(existing)
        }
        val viewModel = InboxViewModel(repository)

        viewModel.importPdf("content://picked/copy", DocumentCategory.SYLLABUS)
        runCurrent()

        assertFalse(viewModel.state.value.isImporting)
        assertEquals("Already imported Syllabus", viewModel.state.value.noticeMessage)
    }

    @Test
    fun failedImportExposesUsefulError() = runTest(mainDispatcherRule.dispatcher) {
        val repository = FakeDocumentRepository().apply {
            importResult = PdfImportResult.Failed("Could not read this PDF.")
        }
        val viewModel = InboxViewModel(repository)

        viewModel.importPdf("content://picked/broken", DocumentCategory.NOTICE)
        runCurrent()

        assertFalse(viewModel.state.value.isImporting)
        assertEquals("Could not read this PDF.", viewModel.state.value.errorMessage)
        assertTrue(viewModel.state.value.noticeMessage == null)
    }

    @Test
    fun selectedDocumentIsAvailableWhilePageTextLoads() = runTest(mainDispatcherRule.dispatcher) {
        val selected = document(id = 9, title = "Notice")
        val pageResult = CompletableDeferred<List<ExtractedPage>>()
        val repository = FakeDocumentRepository().apply {
            documents.value = listOf(selected)
            pagesProvider = { pageResult.await() }
        }
        val viewModel = InboxViewModel(repository)
        runCurrent()

        viewModel.openDocument(selected.id)
        runCurrent()

        assertEquals(selected, viewModel.state.value.selectedDocument)
        assertTrue(viewModel.state.value.isLoadingDetail)

        pageResult.complete(listOf(ExtractedPage(pageNumber = 1, text = "Page content")))
        runCurrent()

        assertFalse(viewModel.state.value.isLoadingDetail)
        assertEquals("Page content", viewModel.state.value.selectedPages.single().text)
    }

    private fun document(id: Long, title: String) = AcademicDocument(
        id = id,
        title = title,
        filePath = "/local/$id.pdf",
        contentHash = "hash-$id",
        category = DocumentCategory.NOTICE,
        pageCount = 1,
        importedAt = 1L,
        processingStatus = DocumentProcessingStatus.READY,
        errorMessage = null,
    )

    private class FakeDocumentRepository : DocumentRepository {
        val documents = MutableStateFlow<List<AcademicDocument>>(emptyList())
        var documentsFailureMessage: String? = null
        var searchResults: List<DocumentSearchResult> = emptyList()
        var searchFailureMessage: String? = null
        var importResult: PdfImportResult = PdfImportResult.Failed("Unexpected import call")
        var lastSearchQuery: String? = null
        var lastSearchCategory: DocumentCategory? = null
        var lastImportedUri: String? = null
        var pagesProvider: suspend (Long) -> List<ExtractedPage> = { emptyList() }

        override fun observeDocuments(category: DocumentCategory?): Flow<List<AcademicDocument>> {
            documentsFailureMessage?.let { message ->
                return flow { throw IllegalStateException(message) }
            }
            return documents.map { items -> items.filter { category == null || it.category == category } }
        }

        override fun search(
            query: String,
            category: DocumentCategory?,
        ): Flow<List<DocumentSearchResult>> {
            lastSearchQuery = query
            lastSearchCategory = category
            searchFailureMessage?.let { message ->
                return flow { throw IllegalStateException(message) }
            }
            return kotlinx.coroutines.flow.flowOf(searchResults)
        }

        override suspend fun importPdf(uri: String, category: DocumentCategory): PdfImportResult {
            lastImportedUri = uri
            return importResult
        }

        override suspend fun getPages(documentId: Long): List<ExtractedPage> = pagesProvider(documentId)
        override suspend fun deleteDocument(documentId: Long) = Unit
        override suspend fun reprocessDocument(documentId: Long): PdfImportResult = importResult
    }
}
