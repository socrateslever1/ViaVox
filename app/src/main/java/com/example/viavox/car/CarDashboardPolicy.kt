package com.example.viavox.car

import com.example.viavox.model.NavigationMath
import com.example.viavox.model.TrackingState
import com.example.viavox.service.ActiveNavigationState

internal data class CarDashboard(
    val position: String,
    val speed: String,
    val guidance: String,
    val distance: String
)

internal object CarDashboardPolicy {
    fun from(gps: TrackingState, nav: ActiveNavigationState): CarDashboard {
        val valid = gps.isActive && gps.hasLocationFix &&
            gps.latitude in -90.0..90.0 && gps.longitude in -180.0..180.0
        val place = gps.place
        val position = when {
            !gps.isActive -> "GPS desligado"
            !valid -> "Aguardando localização"
            place == null -> "Localização obtida; identificando via"
            else -> listOfNotNull(
                place.road.takeIf { place.hasValidRoad() },
                place.neighbourhood.takeIf { place.hasValidNeighbourhood() }
            ).joinToString(" · ").ifBlank { "Via não identificada" }
        }
        val speed = if (valid && gps.speedKmh.isFinite() && gps.speedKmh >= 0f)
            "${gps.speedKmh.toInt()} km/h" else "—"
        val route = nav.route
        val guidance = when {
            nav.navigating && route != null && !valid -> "Aguardando GPS para orientar"
            nav.navigating && nav.rerouting -> "Recalculando rota"
            nav.navigating && route != null -> nav.instruction.ifBlank { "Preparando orientação" }
            else -> nav.status.ifBlank { "Nenhuma rota ativa" }
        }
        val distance = if (nav.navigating && route != null && valid &&
            !nav.rerouting && nav.metersRemaining.isFinite() && nav.metersRemaining >= 0)
            "Restam ${NavigationMath.formatDistance(nav.metersRemaining)} · ${route.destination.name}"
        else if (nav.navigating && route != null) route.destination.name
        else "Escolha um destino"
        return CarDashboard(position, speed, guidance, distance)
    }
}
