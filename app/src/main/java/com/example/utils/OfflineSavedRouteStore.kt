package com.example.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedOfflineRoute(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val hasOfflineTiles: Boolean = false,
    val routeResult: NavRouteResult
)

/**
 * 💾 OfflineSavedRouteStore
 * يحفظ مسارات الملاحة كاملة (الإحداثيات + الشوارع + خطوات التوجيه + المحطات) كـ JSON محلي
 * ليتمكن المستخدم من تصفحها وتشغيلها في أي وقت بدون إنترنت.
 */
object OfflineSavedRouteStore {
    private const val FILE_NAME = "saved_offline_routes.json"
    private const val MAX_ROUTES = 30
    private val lock = Any()

    fun getAll(context: Context): List<SavedOfflineRoute> = synchronized(lock) {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        readAllFromFile(file)
    }

    fun save(
        context: Context,
        title: String,
        routeResult: NavRouteResult,
        hasOfflineTiles: Boolean
    ): SavedOfflineRoute? {
        if (routeResult.coordinates.size < 2) return null
        val cleanTitle = title.trim().ifBlank {
            routeResult.waypoints.lastOrNull()?.name ?: "مسار محفوظ"
        }
        val item = SavedOfflineRoute(
            id = UUID.randomUUID().toString(),
            title = cleanTitle,
            createdAtMs = System.currentTimeMillis(),
            hasOfflineTiles = hasOfflineTiles,
            routeResult = routeResult.copy(isOffline = true, engineSource = "مسار محفوظ 💾")
        )
        synchronized(lock) {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val list = readAllFromFile(file).filterNot {
                it.title == cleanTitle &&
                    kotlin.math.abs(it.routeResult.totalDistanceMeters - routeResult.totalDistanceMeters) < 50.0
            }.toMutableList()
            list.add(0, item)
            writeAllToFile(file, list.take(MAX_ROUTES))
        }
        return item
    }

    fun delete(context: Context, routeId: String) {
        synchronized(lock) {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val filtered = readAllFromFile(file).filterNot { it.id == routeId }
            writeAllToFile(file, filtered)
        }
    }

    internal fun serializeList(routes: List<SavedOfflineRoute>): String {
        val arr = JSONArray()
        routes.forEach { saved ->
            arr.put(JSONObject().apply {
                put("id", saved.id)
                put("title", saved.title)
                put("createdAtMs", saved.createdAtMs)
                put("hasOfflineTiles", saved.hasOfflineTiles)
                put("route", routeToJson(saved.routeResult))
            })
        }
        return arr.toString()
    }

    internal fun deserializeList(raw: String): List<SavedOfflineRoute> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<SavedOfflineRoute>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val routeObj = o.optJSONObject("route") ?: continue
                val parsedRoute = jsonToRoute(routeObj) ?: continue
                out.add(
                    SavedOfflineRoute(
                        id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = o.optString("title", "مسار محفوظ"),
                        createdAtMs = o.optLong("createdAtMs", 0L),
                        hasOfflineTiles = o.optBoolean("hasOfflineTiles", false),
                        routeResult = parsedRoute
                    )
                )
            }
            out
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun readAllFromFile(file: File): List<SavedOfflineRoute> {
        if (!file.exists()) return emptyList()
        return try {
            deserializeList(file.readText())
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeAllToFile(file: File, items: List<SavedOfflineRoute>) {
        file.writeText(serializeList(items))
    }

    private fun routeToJson(r: NavRouteResult): JSONObject {
        val coordsArr = JSONArray()
        r.coordinates.forEach { (la, ln) ->
            coordsArr.put(JSONArray().put(la).put(ln))
        }
        val wpsArr = JSONArray()
        r.waypoints.forEach { wp ->
            wpsArr.put(JSONObject().apply {
                put("id", wp.id)
                put("name", wp.name)
                put("lat", wp.latitude)
                put("lng", wp.longitude)
                put("type", wp.type.name)
            })
        }
        val legsArr = JSONArray()
        r.legs.forEach { leg ->
            val stepsArr = JSONArray()
            leg.steps.forEach { st ->
                stepsArr.put(JSONObject().apply {
                    put("instruction", st.instruction)
                    put("distanceMeters", st.distanceMeters)
                    put("durationSeconds", st.durationSeconds)
                    put("maneuverType", st.maneuverType.name)
                    put("streetName", st.streetName)
                    put("polylineIndex", st.polylineIndex)
                })
            }
            legsArr.put(JSONObject().apply {
                put("fromWaypointId", leg.fromWaypointId)
                put("toWaypointId", leg.toWaypointId)
                put("distanceMeters", leg.distanceMeters)
                put("durationSeconds", leg.durationSeconds)
                put("steps", stepsArr)
            })
        }
        return JSONObject().apply {
            put("totalDistanceMeters", r.totalDistanceMeters)
            put("totalDurationSeconds", r.totalDurationSeconds)
            put("isOffline", true)
            put("engineSource", r.engineSource)
            put("coordinates", coordsArr)
            put("waypoints", wpsArr)
            put("legs", legsArr)
        }
    }

    private fun jsonToRoute(o: JSONObject): NavRouteResult? {
        val coordsArr = o.optJSONArray("coordinates") ?: return null
        val coords = ArrayList<Pair<Double, Double>>(coordsArr.length())
        for (i in 0 until coordsArr.length()) {
            val pt = coordsArr.optJSONArray(i) ?: continue
            if (pt.length() >= 2) {
                coords.add(pt.getDouble(0) to pt.getDouble(1))
            }
        }
        if (coords.size < 2) return null

        val wpsArr = o.optJSONArray("waypoints")
        val wps = mutableListOf<NavWaypoint>()
        if (wpsArr != null) {
            for (i in 0 until wpsArr.length()) {
                val wo = wpsArr.optJSONObject(i) ?: continue
                val typeName = wo.optString("type", WaypointType.BREAK.name)
                val wpType = runCatching { WaypointType.valueOf(typeName) }.getOrDefault(WaypointType.BREAK)
                wps.add(
                    NavWaypoint(
                        id = wo.optString("id").ifBlank { UUID.randomUUID().toString() },
                        name = wo.optString("name", "نقطة"),
                        latitude = wo.optDouble("lat", 0.0),
                        longitude = wo.optDouble("lng", 0.0),
                        type = wpType
                    )
                )
            }
        }

        val legsArr = o.optJSONArray("legs")
        val legs = mutableListOf<NavLeg>()
        if (legsArr != null) {
            for (i in 0 until legsArr.length()) {
                val lo = legsArr.optJSONObject(i) ?: continue
                val stepsArr = lo.optJSONArray("steps")
                val steps = mutableListOf<NavStep>()
                if (stepsArr != null) {
                    for (j in 0 until stepsArr.length()) {
                        val so = stepsArr.optJSONObject(j) ?: continue
                        val mtName = so.optString("maneuverType", ManeuverType.STRAIGHT.name)
                        val mt = runCatching { ManeuverType.valueOf(mtName) }.getOrDefault(ManeuverType.STRAIGHT)
                        steps.add(
                            NavStep(
                                instruction = so.optString("instruction", ""),
                                distanceMeters = so.optDouble("distanceMeters", 0.0),
                                durationSeconds = so.optDouble("durationSeconds", 0.0),
                                maneuverType = mt,
                                streetName = so.optString("streetName", ""),
                                polylineIndex = so.optInt("polylineIndex", 0)
                            )
                        )
                    }
                }
                legs.add(
                    NavLeg(
                        fromWaypointId = lo.optString("fromWaypointId", ""),
                        toWaypointId = lo.optString("toWaypointId", ""),
                        distanceMeters = lo.optDouble("distanceMeters", 0.0),
                        durationSeconds = lo.optDouble("durationSeconds", 0.0),
                        steps = steps
                    )
                )
            }
        }

        return NavRouteResult(
            totalDistanceMeters = o.optDouble("totalDistanceMeters", 0.0),
            totalDurationSeconds = o.optDouble("totalDurationSeconds", 0.0),
            coordinates = coords,
            legs = legs,
            waypoints = wps,
            isOffline = true,
            engineSource = o.optString("engineSource", "مسار محفوظ 💾")
        )
    }
}
