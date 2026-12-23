package tech.krvnium.campusbrain.di

import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import tech.krvnium.campusbrain.data.auth.OAuthCallbackRelay
import tech.krvnium.campusbrain.data.auth.OpenRouterAuthService
import tech.krvnium.campusbrain.data.ai.OpenRouterChatClient
import tech.krvnium.campusbrain.data.embeddings.MediaPipeTextEmbedder
import tech.krvnium.campusbrain.data.local.CampusBrainDatabase
import tech.krvnium.campusbrain.data.repository.LocalKnowledgeRetriever
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.DataStoreAiSettingsRepository
import tech.krvnium.campusbrain.data.pdf.LocalDocumentStorage
import tech.krvnium.campusbrain.data.notifications.DeadlineReminderScheduler
import tech.krvnium.campusbrain.data.notifications.WorkManagerDeadlineReminderScheduler
import tech.krvnium.campusbrain.data.pdf.PdfTextExtractor
import tech.krvnium.campusbrain.data.ocr.MlKitOcrTextExtractor
import tech.krvnium.campusbrain.domain.documents.OcrTextExtractor
import tech.krvnium.campusbrain.data.repository.DocumentRepositoryImpl
import tech.krvnium.campusbrain.data.repository.AttendanceRepositoryImpl
import tech.krvnium.campusbrain.data.repository.TaskRepositoryImpl
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.attendance.AttendanceRepository
import tech.krvnium.campusbrain.domain.ai.AskAcademicQuestionUseCase
import tech.krvnium.campusbrain.domain.ai.OpenRouterChatGateway
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.domain.retrieval.TextEmbeddingEngine
import tech.krvnium.campusbrain.ui.attendance.AttendanceViewModel
import tech.krvnium.campusbrain.ui.chat.ChatViewModel
import tech.krvnium.campusbrain.ui.inbox.InboxViewModel
import tech.krvnium.campusbrain.ui.planner.PlannerViewModel
import tech.krvnium.campusbrain.ui.settings.SettingsViewModel
import java.io.File

val appModule = module {
    single {
        Room.databaseBuilder(
            androidContext(),
            CampusBrainDatabase::class.java,
            "campusbrain.db",
        ).addMigrations(CampusBrainDatabase.MIGRATION_1_2)
            .build()
    }
    single { get<CampusBrainDatabase>().documentDao() }
    single { get<CampusBrainDatabase>().documentChunkDao() }
    single { get<CampusBrainDatabase>().chunkEmbeddingDao() }
    single { get<CampusBrainDatabase>().subjectDao() }
    single { get<CampusBrainDatabase>().attendanceRecordDao() }
    single { get<CampusBrainDatabase>().taskDao() }
    single { MediaPipeTextEmbedder(androidContext()) }
    single<TextEmbeddingEngine> { get<MediaPipeTextEmbedder>() }
    single { LocalDocumentStorage() }
    single<OcrTextExtractor> { MlKitOcrTextExtractor(androidContext()) }
    single { PdfTextExtractor(get()) }
    single { File(androidContext().filesDir, "documents") }
    single { androidContext().contentResolver }
    single { EncryptedApiKeyStore(androidContext()) }
    single<AiSettingsRepository> { DataStoreAiSettingsRepository(androidContext()) }
    single { OpenRouterAuthService(get(), get()) }
    single { OAuthCallbackRelay() }
    single<OpenRouterChatGateway> { OpenRouterChatClient() }
    single {
        AskAcademicQuestionUseCase(
            apiKeyProvider = { get<EncryptedApiKeyStore>().read() },
            settingsRepository = get(),
            retrieveChunks = { query, limit -> get<LocalKnowledgeRetriever>().retrieve(query, limit) },
            gateway = get(),
        )
    }
    single<AttendanceRepository> {
        AttendanceRepositoryImpl(subjectDao = get(), recordDao = get())
    }
    single<DeadlineReminderScheduler> {
        WorkManagerDeadlineReminderScheduler(context = androidContext())
    }
    single<TaskRepository> {
        TaskRepositoryImpl(taskDao = get(), reminderScheduler = get())
    }
    single {
        DocumentRepositoryImpl(
            contentResolver = get(),
            database = get(),
            documentDao = get(),
            documentChunkDao = get(),
            chunkEmbeddingDao = get(),
            embeddingEngine = get(),
            storage = get(),
            pdfTextExtractor = get(),
            documentsDirectory = get(),
        )
    }
    single<DocumentRepository> { get<DocumentRepositoryImpl>() }
    single {
        LocalKnowledgeRetriever(
            documentChunkDao = get(),
            chunkEmbeddingDao = get(),
            embeddingEngine = get(),
            backfillMissingEmbeddings = get<DocumentRepositoryImpl>()::backfillMissingEmbeddings,
        )
    }
    viewModelOf(::InboxViewModel)
    viewModelOf(::ChatViewModel)
    viewModelOf(::AttendanceViewModel)
    viewModelOf(::PlannerViewModel)
    viewModelOf(::SettingsViewModel)
}
