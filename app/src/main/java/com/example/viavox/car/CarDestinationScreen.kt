package com.example.viavox.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.example.viavox.data.NavigationNetworkService
import com.example.viavox.data.TrackingRepository
import com.example.viavox.model.MapPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive

internal class CarDestinationScreen(context: CarContext) : Screen(context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val network = NavigationNetworkService()
    private var job: Job? = null
    private var loading = false
    private var places = emptyList<MapPlace>()
    private var message = "Pesquise um endereço ou local com o veículo parado"

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { scope.cancel() }
        })
    }

    private val callback = object : SearchTemplate.SearchCallback {
        override fun onSearchTextChanged(searchText: String) {
            job?.cancel()
            loading = false
            places = emptyList()
            message = "Confirme a pesquisa"
            invalidate()
        }
        override fun onSearchSubmitted(searchText: String) {
            job?.cancel()
            places = emptyList()
            val query = searchText.trim().take(200)
            if (query.length < 3) {
                loading = false
                message = "Informe ao menos três caracteres"
                invalidate()
                return
            }
            loading = true
            invalidate()
            job = scope.launch {
                val gps = TrackingRepository.state.value
                val valid = gps.isActive && gps.hasLocationFix
                val result = network.search(query,
                    gps.latitude.takeIf { valid }, gps.longitude.takeIf { valid })
                ensureActive()
                places = result.getOrDefault(emptyList()).filter {
                    it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 &&
                        it.name.isNotBlank()
                }.take(6)
                message = if (result.isFailure) "Pesquisa indisponível; verifique a conexão"
                    else "Nenhum destino encontrado"
                loading = false
                invalidate()
            }
        }
    }

    override fun onGetTemplate(): Template {
        val builder = SearchTemplate.Builder(callback).setHeaderAction(Action.BACK)
            .setSearchHint("Buscar destino").setLoading(loading)
        if (!loading) {
            val list = ItemList.Builder().setNoItemsMessage(message)
            places.forEach { place ->
                val row = Row.Builder().setTitle(place.name.take(100))
                    .setOnClickListener { screenManager.push(CarRouteScreen(carContext, place)) }
                if (place.subtitle.isNotBlank()) row.addText(place.subtitle.take(140))
                list.addItem(row.build())
            }
            builder.setItemList(list.build())
        }
        return builder.build()
    }
}
