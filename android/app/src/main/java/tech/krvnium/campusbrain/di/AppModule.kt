package tech.krvnium.campusbrain.di

import androidx.room.Room
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import tech.krvnium.campusbrain.data.auth.OpenRouterAuthService
import tech.krvnium.campusbrain.data.local.CampusBrainDatabase
import tech.krvnium.campusbrain.data.security.EncryptedApiKeyStore
import tech.krvnium.campusbrain.data.settings.AiSettingsRepository
import tech.krvnium.campusbrain.data.settings.DataStoreAiSettingsRepository
import tech.krvnium.campusbrain.data.pdf.LocalDocumentStorage
import tech.krvnium.campusbrain.data.notifications.DeadlineReminderScheduler
import tech.krvnium.campusbrain.data.notifications.WorkManagerDeadlineReminderScheduler
import tech.krvnium.campusbrain.data.pdf.PdfTextExtractor
import tech.krvnium.campusbrain.data.repository.DocumentRepositoryImpl
import tech.krvnium.campusbrain.data.repository.AttendanceRepositoryImpl
import tech.krvnium.campusbrain.data.repository.TaskRepositoryImpl
import tech.krvnium.campusbrain.domain.documents.DocumentRepository
import tech.krvnium.campusbrain.domain.attendance.AttendanceRepository
import tech.krvnium.campusbrain.domain.planner.TaskRepository
import tech.krvnium.campusbrain.ui.attendance.AttendanceViewModel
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
        ).build()
    }
    single { get<CampusBrainDatabase>().documentDao() }
    single { get<CampusBrainDatabase>().documentChunkDao() }
    single { get<CampusBrainDatabase>().subjectDao() }
    single { get<CampusBrainDatabase>().attendanceRecordDao() }
    single { get<CampusBrainDatabase>().taskDao() }
    single { LocalDocumentStorage() }
    single { PdfTextExtractor() }
    single { File(androidContext().filesDir, "documents") }
    single { androidContext().contentResolver }
    single { EncryptedApiKeyStore(androidContext()) }
    single<AiSettingsRepository> { DataStoreAiSettingsRepository(androidContext()) }
    single { OpenRouterAuthService(get()) }
    single<AttendanceRepository> {
        AttendanceRepositoryImpl(subjectDao = get(), recordDao = get())
    }
    single<DeadlineReminderScheduler> {
        WorkManagerDeadlineReminderScheduler(context = androidContext())
    }
    single<TaskRepository> {
        TaskRepositoryImpl(taskDao = get(), reminderScheduler = get())
    }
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
    viewModelOf(::AttendanceViewModel)
    viewModelOf(::PlannerViewModel)
    viewModelOf(::SettingsViewModel)
}
