package com.example.viavox.car

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/** Android Auto projection; the existing foreground service owns GPS and speech. */
class ViaVoxCarService : CarAppService() {
    // Sideloaded personal build: the sample allowlist only covers Google
    // test hosts and can refuse the real car head unit, so accept any host
    // the user connects to. Revisit with a real allowlist before any
    // public Play release.
    override fun createHostValidator(): HostValidator =
        HostValidator.ALLOW_ALL_HOSTS_VALIDATOR

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen {
            lifecycle.addObserver(CarNavigationHost(carContext))
            return ViaVoxCarScreen(carContext)
        }
    }
}
