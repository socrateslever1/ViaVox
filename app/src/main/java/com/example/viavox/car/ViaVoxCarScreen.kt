package com.example.viavox.car

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.car.app.model.CarIcon
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.viavox.data.TrackingRepository
import com.example.viavox.model.TrackingState
import com.example.viavox.service.ActiveNavigationState
import com.example.viavox.service.ActiveNavigationRepository
import com.example.viavox.service.ViaVoxTrackingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

internal class ViaVoxCarScreen(context: CarContext) : Screen(context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var updates: Job? = null
    private var gps = TrackingRepository.state.value
    private var nav = ActiveNavigationRepository.state.value
    private var dashboard = CarDashboardPolicy.from(gps, nav)
    private val map = CarMapSurface(context, scope)
    private val appManager = context.getCarService(AppManager::class.java)

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                updates?.cancel()
                appManager.setSurfaceCallback(map)
                updates = scope.launch {
                    combine(TrackingRepository.state, ActiveNavigationRepository.state) { g, n ->
                        g to n
                    }.collect { (g, n) ->
                        gps = g
                        nav = n
                        dashboard = CarDashboardPolicy.from(g, n)
                        map.render()
                        invalidate()
                        delay(1000)
                    }
                }
            }
            override fun onStop(owner: LifecycleOwner) {
                updates?.cancel()
                updates = null
                appManager.setSurfaceCallback(null)
                map.release()
            }
            override fun onDestroy(owner: LifecycleOwner) {
                map.release()
                scope.cancel()
            }
        })
    }

    override fun onGetTemplate(): Template {
        if (nav.navigating && nav.route != null && !gps.config.isWalking())
            return navigationTemplate()
        val pane = Pane.Builder()
            .addRow(Row.Builder().setTitle("Localização").addText(dashboard.position.take(160))
                .addText(dashboard.speed).build())
            .addRow(Row.Builder().setTitle("Navegação").addText(dashboard.guidance.take(160))
                .addText(dashboard.distance.take(160)).build())
            .addAction(Action.Builder().setTitle("Localizar").setOnClickListener { locate() }.build())
            .addAction(Action.Builder().setTitle("Repetir voz").setOnClickListener {
                if (!TrackingRepository.state.value.isActive) toast("Ative a localização primeiro")
                else runCommand { ViaVoxTrackingService.repeatSpeech(carContext) }
            }.build())
        val actions = ActionStrip.Builder()
            .addAction(Action.Builder().setTitle("Destinos").setOnClickListener {
                screenManager.push(CarDestinationScreen(carContext))
            }.build())
            .addAction(Action.Builder().setIcon(CarIcon.Builder(
                IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_more)
            ).build()).setOnClickListener {
                screenManager.push(CarControlsScreen(carContext))
            }.build())
        return PaneTemplate.Builder(pane.build()).setTitle("ViaVox")
            .setHeaderAction(Action.APP_ICON).setActionStrip(actions.build()).build()
    }

    private fun navigationTemplate(): Template {
        val step = CarNavigationModels.step(gps, nav)
        val info = RoutingInfo.Builder()
        if (step == null) info.setLoading(true)
        else info.setCurrentStep(step, CarNavigationModels.distance(nav.metersToStep))
        val actions = ActionStrip.Builder()
            .addAction(Action.Builder().setTitle("Encerrar").setOnClickListener {
                runCommand { ViaVoxTrackingService.stopNavigation(carContext) }
            }.build())
            .addAction(Action.Builder().setIcon(CarIcon.Builder(
                IconCompat.createWithResource(carContext, android.R.drawable.ic_menu_more)
            ).build()).setOnClickListener {
                screenManager.push(CarControlsScreen(carContext))
            }.build()).build()
        val builder = NavigationTemplate.Builder().setActionStrip(actions)
            .setNavigationInfo(info.build())
        CarNavigationModels.destinationEstimate(gps, nav)?.let {
            builder.setDestinationTravelEstimate(it)
        }
        return builder.build()
    }

    private fun locate() {
        if (TrackingRepository.state.value.isActive) {
            toast("Localização já ativa")
            return
        }
        val permissions = listOf(Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION)
        if (permissions.any { ContextCompat.checkSelfPermission(carContext, it) ==
                PackageManager.PERMISSION_GRANTED }) {
            runCommand {
                carContext.getSharedPreferences("viavox_prefs", Context.MODE_PRIVATE)
                    .edit().putBoolean("tracking_manually_paused", false).apply()
                ViaVoxTrackingService.start(carContext)
            }
        } else {
            toast("Autorize e inicie a localização no celular, com o veículo parado")
        }
    }

    private fun runCommand(command: () -> Unit) {
        try { command() } catch (_: SecurityException) {
            toast("Inicie a localização pelo celular, com o veículo parado")
        } catch (_: IllegalStateException) {
            toast("Inicie a localização pelo celular, com o veículo parado")
        }
    }
    private fun toast(text: String) =
        CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show()
}
