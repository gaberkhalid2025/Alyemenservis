package com.example.data.repositories

import com.example.data.CategoryEntity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await

/**
 * 🏷️ CategoryRepository
 * عزل منطق استرجاع وتحديث الفئات من Firestore باتباع Clean Architecture و Flow (قراءة من الذاكرة المخبأة أولاً لتقليل استهلاك Spark)
 */
class CategoryRepository(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) {

    fun observeCategories(): Flow<Result<List<CategoryEntity>>> = flow {
        try {
            val collectionRef = db.collection("categories")
            val cachedSnap = runCatching { collectionRef.get(Source.CACHE).await() }.getOrNull()
            val snapshot = if (cachedSnap != null && !cachedSnap.isEmpty) {
                cachedSnap
            } else {
                collectionRef.get().await()
            }
            val fetched = snapshot.documents.mapNotNull { doc ->
                try {
                    val obj = doc.toObject(CategoryEntity::class.java)
                    if (obj != null) {
                        if (obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                    } else null
                } catch (_: Exception) {
                    null
                }
            }.distinctBy { it.id }.sortedWith(
                compareByDescending<CategoryEntity> { it.isPinned }
                    .thenBy { it.order }
            )
            emit(Result.success(fetched))
        } catch (e: Exception) {
            emit(Result.failure(e))
        }
    }
}

