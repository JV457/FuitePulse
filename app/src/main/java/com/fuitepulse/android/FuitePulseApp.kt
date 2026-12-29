package com.fuitepulse.android

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.fuitepulse.android.data.BreachSources
import com.fuitepulse.android.data.FrenchTranslator
import com.fuitepulse.android.data.PreferencesStore
import com.fuitepulse.android.worker.BreachCheckWorker
import com.fuitepulse.android.worker.NotificationHelper

class FuitePulseApp : Application(), ImageLoaderFactory {

    lateinit var translator: FrenchTranslator
        private set

    override fun onCreate() {
        super.onCreate()
        runCatching { BreachSources.init(this) }
        translator = FrenchTranslator(this)
        runCatching { NotificationHelper.ensureChannels(this) }
        runCatching {
            val prefs = PreferencesStore(this)
            if (prefs.isBackgroundMonitoringEnabled()) {
                BreachCheckWorker.schedule(this)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
