package com.example.data.repositories

import com.example.data.LocalAppCacheManager
import com.example.domain.entities.DoctorItem
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class MedicalRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: LocalAppCacheManager
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listAdapter = moshi.adapter<List<DoctorItem>>(
        Types.newParameterizedType(List::class.java, DoctorItem::class.java)
    )

    private fun getCachedDoctors(ownerId: String): List<DoctorItem> {
        return try {
            val raw = cacheManager.getDoctorsCacheRaw(ownerId)
            if (raw.isNotBlank() && raw != "[]") {
                listAdapter.fromJson(raw) ?: emptyList()
            } else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCachedDoctors(ownerId: String, doctors: List<DoctorItem>) {
        try {
            cacheManager.saveDoctorsCache(ownerId, listAdapter.toJson(doctors))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("MedicalRepository", ignoredErr) }
    }

    fun getDoctors(ownerId: String): Flow<List<DoctorItem>> = callbackFlow {
        val cleanOwnerId = ownerId.trim()
        if (cleanOwnerId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val cached = getCachedDoctors(cleanOwnerId)
        if (cached.isNotEmpty()) {
            trySend(cached)
        }

        val listener = firestore.collection("doctors")
            .whereEqualTo("ownerId", cleanOwnerId)
            .limit(100)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) {
                    trySend(getCachedDoctors(cleanOwnerId))
                    return@addSnapshotListener
                }
                val list = snapshot.documents.mapNotNull { doc ->
                    val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
                    if (isDel) return@mapNotNull null
                    DoctorItem(
                        id = doc.id,
                        name = doc.getString("name") ?: "",
                        specialty = doc.getString("specialty") ?: "",
                        workingHours = doc.getString("workingHours") ?: ""
                    )
                }
                saveCachedDoctors(cleanOwnerId, list)
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    suspend fun addDoctor(ownerId: String, doctor: DoctorItem): Result<String> {
        return try {
            val docId = doctor.id.ifBlank { java.util.UUID.randomUUID().toString() }
            val currentUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            val ownerUid = currentUser?.uid.orEmpty()
            val emailPhone = currentUser?.email
                ?.substringBefore("@")
                ?.removePrefix("user_")
                ?.removePrefix("usr_")
                ?.takeIf { it.any(Char::isDigit) }
                ?.let { com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it).filter(Char::isDigit) }
                .orEmpty()
            val data = buildMap<String, Any> {
                put("id", docId)
                put("ownerId", ownerId.trim())
                put("storeId", ownerId.trim())
                if (ownerUid.isNotBlank()) put("ownerUid", ownerUid)
                if (emailPhone.length >= 7) put("phone", emailPhone)
                put("name", doctor.name.trim())
                put("specialty", doctor.specialty.trim())
                put("workingHours", doctor.workingHours.trim())
                put("createdAt", System.currentTimeMillis())
            }
            firestore.collection("doctors").document(docId).set(data).await()
            Result.success(docId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteDoctor(id: String): Result<Unit> {
        if (id.isBlank()) return Result.failure(IllegalArgumentException("Doctor ID is blank"))
        return try {
            firestore.collection("doctors").document(id)
                .update(
                    mapOf(
                        "isDeleted" to true,
                        "deleted" to true,
                        "deletedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
