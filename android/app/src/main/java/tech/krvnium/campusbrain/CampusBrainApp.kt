package tech.krvnium.campusbrain

import android.app.Application
import com.google.crypto.tink.aead.AeadConfig
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import tech.krvnium.campusbrain.data.notifications.DeadlineReminderWorker
import tech.krvnium.campusbrain.di.appModule

class CampusBrainApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AeadConfig.register()
        PDFBoxResourceLoader.init(this)
        DeadlineReminderWorker.ensureNotificationChannel(this)

        startKoin {
            androidLogger()
            androidContext(this@CampusBrainApp)
            modules(appModule)
        }
    }
}
