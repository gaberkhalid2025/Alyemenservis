package com.example.data.repositories

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.toRoomEntity
import com.example.data.models.InstantRequestEntity
import com.example.data.models.RequestOfferEntity
import com.example.utils.SafeLog
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal fun cacheInstantRequestLocal(
    context: Context?,
    scope: CoroutineScope,
    entity: InstantRequestEntity
) {
    context ?: return
    scope.launch {
        try {
            AppDatabase.getInstance(context).requestDao().insertRequest(entity.toRoomEntity())
        } catch (ignoredErr: Exception) {
            SafeLog.warnHandled("InstantRequestRepository", ignoredErr)
        }
    }
}

internal fun cacheInstantRequestsLocal(
    context: Context?,
    scope: CoroutineScope,
    list: List<InstantRequestEntity>
) {
    context ?: return
    scope.launch {
        try {
            AppDatabase.getInstance(context).requestDao().insertRequests(list.map { it.toRoomEntity() })
        } catch (ignoredErr: Exception) {
            SafeLog.warnHandled("InstantRequestRepository", ignoredErr)
        }
    }
}

internal fun cacheOfferLocal(
    context: Context?,
    scope: CoroutineScope,
    offer: RequestOfferEntity
) {
    context ?: return
    scope.launch {
        try {
            AppDatabase.getInstance(context).offerDao().insertOffer(offer.toRoomEntity())
        } catch (ignoredErr: Exception) {
            SafeLog.warnHandled("InstantRequestRepository", ignoredErr)
        }
    }
}

internal fun rejectCompetingOffersBatch(
    firestore: FirebaseFirestore,
    requestRef: DocumentReference,
    requestId: String,
    acceptedOfferId: String
) {
    requestRef.collection("offers")
        .whereEqualTo("status", "PENDING")
        .limit(FirebaseOptimizationManager.URGENT_REQUEST_PAGE_SIZE.toLong())
        .get()
        .addOnSuccessListener { snap ->
            if (!snap.isEmpty) {
                val rejectBatch = firestore.batch()
                var hasRejects = false
                snap.documents.forEach { doc ->
                    if (doc.id != acceptedOfferId) {
                        rejectBatch.update(doc.reference, "status", "REJECTED")
                        rejectBatch.set(
                            firestore.collection("request_offers").document(doc.id),
                            mapOf("status" to "REJECTED"),
                            SetOptions.merge()
                        )
                        hasRejects = true
                    }
                }
                if (hasRejects) {
                    rejectBatch.commit().addOnFailureListener { err ->
                        SafeLog.warnHandled("InstantRequestRepository", err)
                    }
                }
            }
        }
        .addOnFailureListener { err ->
            SafeLog.warnHandled("InstantRequestRepository", err)
        }
}
