package com.nexaplay.video

import android.app.Application
import com.nexaplay.video.data.prefs.PrefsRepository
import java.io.PrintWriter
import java.io.StringWriter

class NexaApp : Application() {
    lateinit var prefs: PrefsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = PrefsRepository.getInstance(this)
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                prefs.recordCrashLog(sw.toString())
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(thread, throwable)
        }
    }
}
