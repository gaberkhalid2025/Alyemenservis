package com.example.ui.screens.map.state

import com.example.utils.NavRouteAlternative
import com.example.utils.NavRouteResult
import com.example.utils.NavTravelMode
import com.example.utils.NavWaypoint

/**
 * Navigation lifecycle phase enforcing explicit route computation and preview
 * before entering 3D turn-by-turn navigation (prevents blank/black screens).
 */
sealed interface NavPhase {
    data object Browse : NavPhase

    data class Computing(
        val waypoints: List<NavWaypoint>,
        val driving: Boolean = true,
        val travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ) : NavPhase

    data class Preview(
        val waypoints: List<NavWaypoint>,
        val alternatives: List<NavRouteAlternative>,
        val selectedAltIndex: Int,
        val activeRoute: NavRouteResult,
        val driving: Boolean = true,
        val travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ) : NavPhase

    data class Failed(
        val waypoints: List<NavWaypoint>,
        val reasonAr: String,
        val canDownloadOfflinePack: Boolean,
        val driving: Boolean = true,
        val travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING
    ) : NavPhase

    data class Navigating(
        val waypoints: List<NavWaypoint>,
        val initialRoute: NavRouteResult?,
        val driving: Boolean = true,
        val travelMode: NavTravelMode = if (driving) NavTravelMode.CAR else NavTravelMode.WALKING,
        val use3D: Boolean = true
    ) : NavPhase
}
