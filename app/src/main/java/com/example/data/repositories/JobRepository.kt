package com.example.data.repositories

import com.example.data.LocalAppCacheManager
import com.example.domain.entities.JobPostItem
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

class JobRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val cacheManager: LocalAppCacheManager
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listAdapter = moshi.adapter<List<JobPostItem>>(
        Types.newParameterizedType(List::class.java, JobPostItem::class.java)
    )

    private fun getCachedJobs(ownerId: String): List<JobPostItem> {
        return try {
            val raw = cacheManager.getJobsCacheRaw(ownerId)
            if (raw.isNotBlank() && raw != "[]") {
                listAdapter.fromJson(raw) ?: emptyList()
            } else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveCachedJobs(ownerId: String, jobs: List<JobPostItem>) {
        try {
            cacheManager.saveJobsCache(ownerId, listAdapter.toJson(jobs))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("JobRepository", ignoredErr) }
    }

    fun getJobs(ownerId: String, ownerPhone: String = ""): Flow<List<JobPostItem>> = callbackFlow {
        val cleanOwnerId = ownerId.trim()
        val normPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(ownerPhone)
        if (cleanOwnerId.isBlank() && normPhone.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val cacheKey = cleanOwnerId.ifBlank { normPhone }
        val cached = getCachedJobs(cacheKey)
        if (cached.isNotEmpty()) {
            trySend(cached)
        }

        val ownerMap = linkedMapOf<String, JobPostItem>()
        val phoneMap = linkedMapOf<String, JobPostItem>()

        fun emitMerged() {
            val merged = LinkedHashMap<String, JobPostItem>(ownerMap.size + phoneMap.size)
            ownerMap.forEach { (k, v) -> merged[k] = v }
            phoneMap.forEach { (k, v) -> merged.putIfAbsent(k, v) }
            val result = merged.values.toList()
            saveCachedJobs(cacheKey, result)
            trySend(result)
        }

        fun mapDoc(doc: com.google.firebase.firestore.DocumentSnapshot): JobPostItem? {
            val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
            if (isDel) return null
            return JobPostItem(
                id = doc.id,
                title = doc.getString("title") ?: doc.getString("jobTitle") ?: "",
                companyName = doc.getString("companyName") ?: "",
                salary = doc.getString("salary") ?: doc.getString("salaryRange") ?: "",
                requirements = doc.getString("requirements") ?: doc.getString("jobRequirements") ?: "",
                applicantsCount = doc.getLong("applicantsCount")?.toInt() ?: 0
            )
        }

        val ownerListener = if (cleanOwnerId.isNotBlank()) {
            firestore.collection(com.example.utils.AppConstants.COL_JOBS)
                .whereEqualTo("ownerId", cleanOwnerId)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error != null || snapshot == null) {
                        if (ownerMap.isEmpty() && phoneMap.isEmpty()) trySend(getCachedJobs(cacheKey))
                        return@addSnapshotListener
                    }
                    ownerMap.clear()
                    snapshot.documents.forEach { doc -> mapDoc(doc)?.let { ownerMap[it.id] = it } }
                    emitMerged()
                }
        } else null

        val phoneVariants = if (normPhone.length >= 7) {
            listOf(normPhone, "0$normPhone", "+967$normPhone", "00967$normPhone").distinct()
        } else emptyList()

        val phoneListener = if (phoneVariants.isNotEmpty()) {
            firestore.collection(com.example.utils.AppConstants.COL_JOBS)
                .whereIn("phone", phoneVariants)
                .limit(50)
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        phoneMap.clear()
                        snapshot.documents.forEach { doc -> mapDoc(doc)?.let { phoneMap[it.id] = it } }
                        emitMerged()
                    }
                }
        } else null

        awaitClose {
            ownerListener?.remove()
            phoneListener?.remove()
        }
    }

    suspend fun postJob(
        ownerId: String,
        job: JobPostItem,
        phone: String = "",
        cityId: String = "",
        neighborhood: String = ""
    ): Result<String> {
        return try {
            val docId = job.id.ifBlank { java.util.UUID.randomUUID().toString() }
            val currentUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
            val ownerUid = currentUser?.uid.orEmpty()
            val emailPhone = currentUser?.email
                ?.substringBefore("@")
                ?.removePrefix("user_")
                ?.removePrefix("usr_")
                ?.takeIf { it.any(Char::isDigit) }
                ?.let { com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it).filter(Char::isDigit) }
                .orEmpty()
            val resolvedPhone = phone.trim().ifBlank { emailPhone }
            val data = buildMap<String, Any> {
                put("id", docId)
                put("sectionId", "jobs")
                put("ownerId", ownerId.trim())
                if (ownerUid.isNotBlank()) put("ownerUid", ownerUid)
                put("title", job.title.trim())
                put("jobTitle", job.title.trim())
                put("companyName", job.companyName.trim())
                put("salary", job.salary.trim())
                put("salaryRange", job.salary.trim())
                put("requirements", job.requirements.trim())
                put("jobRequirements", job.requirements.trim())
                put("phone", resolvedPhone)
                put("cityId", cityId.trim())
                put("address", neighborhood.trim())
                put("applicantsCount", job.applicantsCount)
                put("isActive", true)
                put("isApproved", true)
                put("isDeleted", false)
                put("isBlocked", false)
                put("createdAt", System.currentTimeMillis())
                put("updatedAt", System.currentTimeMillis())
            }
            firestore.collection(com.example.utils.AppConstants.COL_JOBS).document(docId).set(data).await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "jobs")
            Result.success(docId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateJob(job: JobPostItem): Result<Unit> {
        val docId = job.id.trim()
        if (docId.isBlank()) return Result.failure(IllegalArgumentException("Job ID is blank"))
        return try {
            val updates = mapOf(
                "title" to job.title.trim(),
                "jobTitle" to job.title.trim(),
                "companyName" to job.companyName.trim(),
                "salary" to job.salary.trim(),
                "salaryRange" to job.salary.trim(),
                "requirements" to job.requirements.trim(),
                "jobRequirements" to job.requirements.trim(),
                "updatedAt" to System.currentTimeMillis()
            )
            firestore.collection(com.example.utils.AppConstants.COL_JOBS).document(docId).update(updates).await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "jobs")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteJob(id: String): Result<Unit> {
        if (id.isBlank()) return Result.failure(IllegalArgumentException("Job ID is blank"))
        return try {
            firestore.collection(com.example.utils.AppConstants.COL_JOBS).document(id).delete().await()
            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(firestore, "jobs", includeFullRefresh = true)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
