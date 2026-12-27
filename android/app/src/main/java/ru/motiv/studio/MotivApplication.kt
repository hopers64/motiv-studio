package ru.motiv.studio

import android.app.Application
import android.content.Context
import ru.motiv.studio.data.PreferencesStore
import ru.motiv.studio.data.ProjectStore

/** Small manual service graph: local-first, no DI framework needed for a single-module app. */
object AppServices {
    lateinit var appContext: Context
        private set
    val projects: ProjectStore by lazy { ProjectStore(appContext) }
    val prefs: PreferencesStore by lazy { PreferencesStore(appContext) }

    fun init(context: Context) {
        if (!::appContext.isInitialized) appContext = context.applicationContext
    }
}

class MotivApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppServices.init(this)
    }
}
