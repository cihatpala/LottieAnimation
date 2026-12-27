package com.cihat.egitim.lottieanimation

import android.app.Application
import com.cihat.egitim.lottieanimation.di.AppContainer

class LottieApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.account.start()
    }
}
