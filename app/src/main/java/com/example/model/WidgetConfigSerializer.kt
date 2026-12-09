package com.example.model

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object WidgetConfigSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val widgetAdapter = moshi.adapter(WidgetConfig::class.java)
    private val paletteAdapter = moshi.adapter(ColorPaletteStore::class.java)

    fun toJson(config: WidgetConfig): String {
        return widgetAdapter.toJson(config)
    }

    fun fromJson(json: String?): WidgetConfig? {
        if (json.isNullOrBlank()) return null
        return runCatching { widgetAdapter.fromJson(json) }.getOrNull()
    }

    fun paletteToJson(store: ColorPaletteStore): String {
        return paletteAdapter.toJson(store)
    }

    fun paletteFromJson(json: String?): ColorPaletteStore {
        if (json.isNullOrBlank()) return ColorPaletteStore()
        return runCatching { paletteAdapter.fromJson(json) }.getOrNull() ?: ColorPaletteStore()
    }
}
