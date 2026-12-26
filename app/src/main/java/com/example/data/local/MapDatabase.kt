package com.example.data.local

import com.example.utils.*

import android.content.Context
import com.example.data.LocalAppCacheManager
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class MapDao(private val context: Context) {
    private val cacheManager = LocalAppCacheManager(context)
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    fun saveProviders(providers: List<ProviderEntity>) {
        try {
            val type = Types.newParameterizedType(List::class.java, ProviderEntity::class.java)
            val adapter = moshi.adapter<List<ProviderEntity>>(type)
            cacheManager.saveProvidersCache(adapter.toJson(providers))
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
        }
    }

    fun getProviders(): List<ProviderEntity> {
        return try {
            val raw = cacheManager.getProvidersCacheRaw()
            if (raw.isEmpty() || raw == "[]") return emptyList()
            val type = Types.newParameterizedType(List::class.java, ProviderEntity::class.java)
            val adapter = moshi.adapter<List<ProviderEntity>>(type)
            adapter.fromJson(raw) ?: emptyList()
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
            emptyList()
        }
    }

    /**
     * Non-blocking async retrieval of cached providers.
     */
    suspend fun getProvidersAsync(): List<ProviderEntity> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        getProviders()
    }

    fun saveStores(stores: List<StoreEntity>) {
        try {
            val type = Types.newParameterizedType(List::class.java, StoreEntity::class.java)
            val adapter = moshi.adapter<List<StoreEntity>>(type)
            cacheManager.saveStoresCache(adapter.toJson(stores))
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
        }
    }

    fun getStores(): List<StoreEntity> {
        return try {
            val raw = cacheManager.getStoresCacheRaw()
            if (raw.isEmpty() || raw == "[]") return emptyList()
            val type = Types.newParameterizedType(List::class.java, StoreEntity::class.java)
            val adapter = moshi.adapter<List<StoreEntity>>(type)
            adapter.fromJson(raw) ?: emptyList()
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
            emptyList()
        }
    }

    /**
     * Non-blocking async retrieval of cached stores.
     */
    suspend fun getStoresAsync(): List<StoreEntity> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        getStores()
    }

    fun saveProperties(properties: List<PropertyEntity>) {
        try {
            val type = Types.newParameterizedType(List::class.java, PropertyEntity::class.java)
            val adapter = moshi.adapter<List<PropertyEntity>>(type)
            val raw = adapter.toJson(properties)
            val encrypted = SecurityCryptoUtils.encrypt(raw)
            context.getSharedPreferences("YS_Properties_Cache", Context.MODE_PRIVATE)
                .edit().putString("KEY_PROPERTIES_CACHE", encrypted).apply()
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
        }
    }

    fun getProperties(): List<PropertyEntity> {
        return try {
            val stored = context.getSharedPreferences("YS_Properties_Cache", Context.MODE_PRIVATE)
                .getString("KEY_PROPERTIES_CACHE", "[]") ?: "[]"
            if (stored.isEmpty() || stored == "[]") return emptyList()
            val raw = if (stored.trimStart().startsWith("[")) stored else SecurityCryptoUtils.decrypt(stored)
            if (raw.isEmpty() || raw == "[]") return emptyList()
            val type = Types.newParameterizedType(List::class.java, PropertyEntity::class.java)
            val adapter = moshi.adapter<List<PropertyEntity>>(type)
            adapter.fromJson(raw) ?: emptyList()
        } catch (e: Exception) {
            SafeLog.warnHandled("MapDao", e)
            emptyList()
        }
    }

    /**
     * Non-blocking async retrieval of cached properties.
     */
    suspend fun getPropertiesAsync(): List<PropertyEntity> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        getProperties()
    }
}

class MapDatabase private constructor(context: Context) {
    val mapDao: MapDao = MapDao(context)

    companion object {
        @Volatile
        private var INSTANCE: MapDatabase? = null

        fun getInstance(context: Context): MapDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = MapDatabase(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }
}
