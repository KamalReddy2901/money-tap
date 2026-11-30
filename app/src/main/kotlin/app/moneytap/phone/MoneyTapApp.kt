package app.moneytap.phone

import android.app.Application

class MoneyTapApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        container.start()
    }
}

val android.content.Context.container: AppContainer
    get() = (applicationContext as MoneyTapApp).container
