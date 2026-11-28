package tech.krvnium.campusbrain.di

import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import tech.krvnium.campusbrain.data.local.CampusBrainDatabase
import tech.krvnium.campusbrain.data.pdf.LocalDocumentStorage
import tech.krvnium.campusbrain.data.pdf.PdfTextExtractor
import tech.krvnium.campusbrain.data.repository.DocumentRepositoryImpl
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.ui.inbox.InboxViewModel
import java.io.File

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            CampusBrainDatabase::class.java,
            "campusbrain.db",
        ).build()
    }
    single { get<CampusBrainDatabase>().documentDao() }
    single { get<CampusBrainDatabase>().documentChunkDao() }
    single { LocalDocumentStorage() }
    single { PdfTextExtractor() }
    single { File(androidContext().filesDir, "documents") }
    single { androidContext().contentResolver }
    single<DocumentRepository> {
        DocumentRepositoryImpl(
            contentResolver = get(),
            database = get(),
            documentDao = get(),
            documentChunkDao = get(),
            storage = get(),
            pdfTextExtractor = get(),
            documentsDirectory = get(),
        )
    }
    viewModelOf(::InboxViewModel)
}
