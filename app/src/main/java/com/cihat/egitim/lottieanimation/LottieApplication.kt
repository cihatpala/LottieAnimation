package com.cihat.egitim.lottieanimation

import android.app.Application
import com.cihat.egitim.lottieanimation.di.AppContainer
import com.google.firebase.FirebaseApp

class LottieApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        container = AppContainer(this)
        container.account.start()
    }
}
