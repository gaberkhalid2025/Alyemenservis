package com.example.data.repositories

import com.example.utils.*

import android.content.Context
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.data.local.MapDatabase
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

sealed class RealtimeSyncEvent {
    data class NewItemAdded(val title: String, val category: String) : RealtimeSyncEvent()
}

class RealtimeSyncRepository(context: Context) {
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    fun observeProvidersRealtime(
        onNewItemDetected: ((String) -> Unit)? = null,
        onError: ((Throwable?) -> Unit)? = null
    ): Flow<List<ProviderEntity>> = callbackFlow {
        var isInitialSnapshot = true
        val listener: ListenerRegistration = firestore.collection("providers")
            .whereEqualTo("isDeleted", false)
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    SafeLog.warn("RealtimeSync", "Providers listener error: ${error?.message ?: "null snapshot"}")
                    onError?.invoke(error)
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(ProviderEntity::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }.sortedByDescending { it.createdAt }

                if (!isInitialSnapshot) {
                    snapshot.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED }
                        .mapNotNull { runCatching { it.document.toObject(ProviderEntity::class.java) }.getOrNull() }
                        .maxByOrNull { it.createdAt }
                        ?.let { newest -> onNewItemDetected?.invoke("فني جديد: ${newest.name}") }
                }
                isInitialSnapshot = false

                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    fun observeStoresRealtime(
        onNewItemDetected: ((String) -> Unit)? = null,
        onError: ((Throwable?) -> Unit)? = null
    ): Flow<List<StoreEntity>> = callbackFlow {
        var isInitialSnapshot = true
        val listener: ListenerRegistration = firestore.collection("stores")
            .whereEqualTo("isDeleted", false)
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    SafeLog.warn("RealtimeSync", "Stores listener error: ${error?.message ?: "null snapshot"}")
                    onError?.invoke(error)
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(StoreEntity::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }.sortedByDescending { it.createdAt }

                if (!isInitialSnapshot) {
                    snapshot.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED }
                        .mapNotNull { runCatching { it.document.toObject(StoreEntity::class.java) }.getOrNull() }
                        .maxByOrNull { it.createdAt }
                        ?.let { newest ->
                            val isRest = newest.sectionId.contains("restaurant", ignoreCase = true) ||
                                    newest.name.contains("مطعم") || newest.name.contains("كافيه")
                            val label = if (isRest) "مطعم جديد: ${newest.name}" else "محل جديد: ${newest.name}"
                            onNewItemDetected?.invoke(label)
                        }
                }
                isInitialSnapshot = false

                trySend(list)
            }

        awaitClose { listener.remove() }
    }

    fun observePropertiesRealtime(
        onNewItemDetected: ((String) -> Unit)? = null,
        onError: ((Throwable?) -> Unit)? = null
    ): Flow<List<PropertyEntity>> = callbackFlow {
        var isInitialSnapshot = true
        val listener: ListenerRegistration = firestore.collection("properties")
            .whereEqualTo("isDeleted", false)
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(200)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    SafeLog.warn("RealtimeSync", "Properties listener error: ${error?.message ?: "null snapshot"}")
                    onError?.invoke(error)
                    return@addSnapshotListener
                }

                val list = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(PropertyEntity::class.java)?.copy(id = doc.id)
                    } catch (e: Exception) {
                        null
                    }
                }.sortedByDescending { it.createdAt }

                if (!isInitialSnapshot) {
                    snapshot.documentChanges
                        .filter { it.type == DocumentChange.Type.ADDED }
                        .mapNotNull { runCatching { it.document.toObject(PropertyEntity::class.java) }.getOrNull() }
                        .maxByOrNull { it.createdAt }
                        ?.let { newest -> onNewItemDetected?.invoke("عقار جديد: ${newest.title}") }
                }
                isInitialSnapshot = false

                trySend(list)
            }

        awaitClose { listener.remove() }
    }
}
