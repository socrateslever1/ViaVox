package com.example.viavox.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import com.example.viavox.data.TrackingRepository
import com.example.viavox.model.ScanDirection
import com.example.viavox.service.ActiveNavigationRepository
import com.example.viavox.service.ViaVoxTrackingService

internal class CarControlsScreen(context: CarContext) : Screen(context) {
    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
            .addItem(row("Ao meu redor", "Consultar referências em 360°") {
                ViaVoxTrackingService.scan(carContext, ScanDirection.AROUND)
            })
            .addItem(row("À minha frente", "Consultar referências adiante") {
                ViaVoxTrackingService.scan(carContext, ScanDirection.FRONT)
            })
            .addItem(row("Encerrar rota", "Manter a localização ativa") {
                if (ActiveNavigationRepository.state.value.navigating)
                    ViaVoxTrackingService.stopNavigation(carContext)
            })
        return ListTemplate.Builder().setTitle("Comandos de voz")
            .setHeaderAction(Action.BACK).setSingleList(list.build()).build()
    }

    private fun row(title: String, subtitle: String, command: () -> Unit): Row =
        Row.Builder().setTitle(title).addText(subtitle).setOnClickListener {
            if (!TrackingRepository.state.value.isActive) {
                toast("Ative a localização primeiro")
            } else {
                try { command(); screenManager.pop() }
                catch (_: SecurityException) { toast("Comando indisponível") }
                catch (_: IllegalStateException) { toast("Comando indisponível") }
            }
        }.build()

    private fun toast(message: String) =
        CarToast.makeText(carContext, message, CarToast.LENGTH_LONG).show()
}
