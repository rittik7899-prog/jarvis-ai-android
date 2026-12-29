package com.jarvisai.assistant

import android.app.Application
import com.jarvisai.assistant.data.device.NotificationHelper
import com.jarvisai.assistant.di.appModule
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.androidx.workmanager.koin.workManagerFactory
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class JarvisApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        NotificationHelper.ensureChannels(this)
        runCatching { PDFBoxResourceLoader.init(applicationContext) }

        startKoin {
            androidLogger(if (BuildConfig.DEBUG) Level.DEBUG else Level.ERROR)
            androidContext(this@JarvisApplication)
            workManagerFactory()
            modules(appModule)
        }
    }
}
