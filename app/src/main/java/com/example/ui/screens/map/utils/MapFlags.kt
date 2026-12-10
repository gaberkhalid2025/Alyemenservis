package com.example.ui.screens.map.utils

import com.example.BuildConfig
import org.json.JSONObject

/**
 * أعلام الميزات المركزية لنظام الخرائط والملاحة (T-01..T-08).
 * تتيح تفعيل التحسينات أو إيقافها بأمان ومراقبة الأداء لحظياً في وضع التطوير.
 */
object MapFlags {
    @Volatile var perfHud: Boolean = BuildConfig.DEBUG
    @Volatile var singleVisibleBase: Boolean = true
    @Volatile var rasterFadeZero: Boolean = true
    @Volatile var capMaxZoomToNative: Boolean = true
    @Volatile var poiAsSymbolLayer: Boolean = true
    @Volatile var allowUnofficialGoogleTiles: Boolean = BuildConfig.DEBUG
    @Volatile var hideFabricated3dBlocks: Boolean = true
    @Volatile var placesDbSearch: Boolean = true

    fun toJsonString(): String = JSONObject()
        .put("perfHud", perfHud)
        .put("singleVisibleBase", singleVisibleBase)
        .put("rasterFadeZero", rasterFadeZero)
        .put("capMaxZoomToNative", capMaxZoomToNative)
        .put("poiAsSymbolLayer", poiAsSymbolLayer)
        .put("allowUnofficialGoogleTiles", allowUnofficialGoogleTiles)
        .put("hideFabricated3dBlocks", hideFabricated3dBlocks)
        .put("placesDbSearch", placesDbSearch)
        .toString()
}
