package com.example.viavox.car

import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Trip
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.viavox.data.TrackingRepository
import com.example.viavox.service.ActiveNavigationRepository
import com.example.viavox.service.ViaVoxTrackingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Coordinates with the host without owning, duplicating or restoring the phone GPS session. */
internal class CarNavigationHost(private val context: CarContext) : DefaultLifecycleObserver {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager = context.getCarService(NavigationManager::class.java)
    private var started = false
    private var stopping = false

    override fun onCreate(owner: LifecycleOwner) {
        manager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() {
                stopping = true
                if (ActiveNavigationRepository.state.value.navigating) {
                    runCatching { ViaVoxTrackingService.stopNavigation(context) }
                        .onFailure { Log.w("ViaVoxCar", "Could not stop navigation", it) }
                }
                manager.navigationEnded()
                started = false
            }
        })
        scope.launch {
            combine(TrackingRepository.state, ActiveNavigationRepository.state) { g, n ->
                g to n
            }.collect { (gps, nav) ->
                try {
                    val route = nav.route
                    if (!nav.navigating || route == null || gps.config.isWalking()) {
                        if (started) manager.navigationEnded()
                        started = false
                        stopping = false
                    } else if (!stopping) {
                        if (!started) {
                            manager.navigationStarted()
                            started = true
                        }
                        val estimate = CarNavigationModels.destinationEstimate(gps, nav)
                        val step = CarNavigationModels.step(gps, nav)
                        if (estimate != null && step != null) {
                            val trip = Trip.Builder().addDestination(
                                Destination.Builder().setName(route.destination.name.take(150)).build(),
                                estimate
                            )
                            CarNavigationModels.estimateSeconds(nav.metersToStep,
                                route.distanceMeters, route.durationSeconds)?.let { seconds ->
                                trip.addStep(step, CarNavigationModels.estimate(nav.metersToStep, seconds))
                            }
                            manager.updateTrip(trip.build())
                        } else {
                            manager.updateTrip(Trip.Builder().setLoading(true).build())
                        }
                    }
                } catch (error: RuntimeException) {
                    Log.w("ViaVoxCar", "Host navigation update unavailable", error)
                }
                delay(1000)
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        scope.cancel()
        if (started) runCatching { manager.navigationEnded() }
        runCatching { manager.clearNavigationManagerCallback() }
    }
}
