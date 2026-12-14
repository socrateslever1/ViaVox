package com.example.viavox.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.viavox.data.NavigationNetworkService
import com.example.viavox.data.TrackingRepository
import com.example.viavox.model.MapPlace
import com.example.viavox.model.NavigationMath
import com.example.viavox.model.NavigationRoute
import com.example.viavox.service.ActiveNavigationRepository
import com.example.viavox.service.NavigationSessionStore
import com.example.viavox.service.ViaVoxTrackingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException

internal class CarRouteScreen(context: CarContext, private val destination: MapPlace) : Screen(context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var route: NavigationRoute? = null
    private var message = "Calculando rota"
    private var busy = true

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onCreate(owner: LifecycleOwner) { calculate() }
            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
    }

    private fun calculate() {
        val gps = TrackingRepository.state.value
        if (!gps.isActive || !gps.hasLocationFix || (gps.accuracyMeters ?: 100) > 45 ||
            gps.config.isWalking()) {
            message = "Ative o GPS preciso e o modo carro no celular"
            busy = false
            invalidate()
            return
        }
        scope.launch {
            val result = NavigationNetworkService().route(gps.latitude, gps.longitude, destination)
            ensureActive()
            route = result.getOrNull()?.takeIf { it.coordinates.size in 2..25_000 }
            message = route?.let { NavigationMath.formatDistance(it.distanceMeters) }
                ?: "Não foi possível calcular a rota"
            busy = false
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val pane = Pane.Builder().addRow(Row.Builder().setTitle("Destino")
            .addText(destination.name.take(120)).build())
            .addRow(Row.Builder().setTitle("Trajeto").addText(message).build())
        if (route != null && !busy) pane.addAction(Action.Builder().setTitle("Iniciar rota")
            .setOnClickListener { startRoute() }.build())
        return PaneTemplate.Builder(pane.build()).setTitle("Confirmar destino")
            .setHeaderAction(Action.BACK).build()
    }

    private fun startRoute() {
        val selected = route ?: return
        val gps = TrackingRepository.state.value
        if (busy || !gps.isActive || !gps.hasLocationFix || (gps.accuracyMeters ?: 100) > 45 ||
            gps.config.isWalking() || ActiveNavigationRepository.state.value.navigating) {
            CarToast.makeText(carContext, "GPS indisponível ou já existe uma rota ativa",
                CarToast.LENGTH_LONG).show()
            return
        }
        busy = true
        invalidate()
        scope.launch {
            try {
                withContext(Dispatchers.IO) { NavigationSessionStore(carContext).write(selected) }
                ensureActive()
                ViaVoxTrackingService.startNavigation(carContext)
                screenManager.popToRoot()
            } catch (error: CancellationException) { throw error }
            catch (_: Exception) {
                message = "Não foi possível iniciar a rota"
                busy = false
                invalidate()
            }
        }
    }
}
