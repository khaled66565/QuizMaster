package com.example

import android.app.Application
import com.example.data.demo.DemoBackend
import com.example.data.local.SessionPreferences
import com.example.data.remote.ApiClientProvider
import com.example.data.repository.QuizMasterRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class AppContainer(application: Application) {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val sessionPreferences = SessionPreferences(application.applicationContext, moshi)
    val apiClientProvider = ApiClientProvider(moshi)
    val demoBackend = DemoBackend(application.applicationContext)
    val repository = QuizMasterRepository(
        context = application.applicationContext,
        sessionPreferences = sessionPreferences,
        apiClientProvider = apiClientProvider,
        demoBackend = demoBackend
    )
}

class QuizMasterApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
