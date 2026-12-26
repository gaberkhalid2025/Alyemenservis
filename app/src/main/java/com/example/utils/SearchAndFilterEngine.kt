package com.example.utils

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import org.json.JSONArray
import java.util.Locale

/**
 * 🔍 Problem 12 Solution: Search & Filter Optimization Engine
 * Server-side Firestore queries, voice search, local search suggestions/history,
 * and multi-level filter specifications (price, rating, distance, availability) with Arabic normalization.
 */
object SearchAndFilterEngine {

    // 1. Multi-Level Filter Data Model
    data class FilterCriteria(
        val categoryId: String = "",
        val city: String = "",
        val minPrice: Double = 0.0,
        val maxPrice: Double = 1000000.0,
        val minRating: Double = 0.0,
        val maxDistanceKm: Double = 50.0,
        val onlyAvailable: Boolean = false,
        val sortBy: String = "rating" // "rating", "price_asc", "price_desc", "distance"
    )

    // 2. Build Server-Side Firestore Query with Arabic Normalization & Inequality Ordering Rules
    fun buildOptimizedFirestoreQuery(
        db: FirebaseFirestore,
        collectionName: String, // "providers" or "stores"
        searchQuery: String,
        criteria: FilterCriteria,
        lastVisible: DocumentSnapshot? = null
    ): Query {
        var query: Query = db.collection(collectionName)

        if (searchQuery.isNotBlank()) {
            val tokens = DialectSynonyms.expand(searchQuery).flatMap { it.split(" ") }.filter { it.length >= 2 }.distinct().take(10)
            if (tokens.isNotEmpty()) {
                query = query.whereArrayContainsAny("keywords", tokens)
            }
        }

        if (criteria.city.isNotBlank() && criteria.city != "الكل") {
            query = query.whereEqualTo("city", criteria.city)
        }

        if (criteria.categoryId.isNotBlank() && criteria.categoryId != "ALL") {
            query = query.whereEqualTo("categoryId", criteria.categoryId)
        }

        if (criteria.onlyAvailable) {
            query = query.whereEqualTo("isAvailable", true)
        }

        val hasPriceBounds = criteria.minPrice > 0.0 || criteria.maxPrice < 1000000.0
        val useRatingInequality = criteria.minRating > 0.0
        val usePriceInequality = !useRatingInequality && hasPriceBounds &&
            (criteria.sortBy == "price_asc" || criteria.sortBy == "price_desc" || criteria.sortBy == "distance")

        if (useRatingInequality) {
            query = query.whereGreaterThanOrEqualTo("rating", criteria.minRating)
        } else if (usePriceInequality) {
            if (criteria.minPrice > 0.0) {
                query = query.whereGreaterThanOrEqualTo("price", criteria.minPrice)
            }
            if (criteria.maxPrice < 1000000.0) {
                query = query.whereLessThanOrEqualTo("price", criteria.maxPrice)
            }
        }

        // Sorting with Firestore inequality constraint compliance
        query = if (useRatingInequality) {
            val byRating = query.orderBy("rating", Query.Direction.DESCENDING)
            when (criteria.sortBy) {
                "price_asc" -> byRating.orderBy("price", Query.Direction.ASCENDING)
                "price_desc" -> byRating.orderBy("price", Query.Direction.DESCENDING)
                else -> byRating
            }
        } else if (usePriceInequality) {
            val dir = if (criteria.sortBy == "price_desc") Query.Direction.DESCENDING else Query.Direction.ASCENDING
            query.orderBy("price", dir)
        } else {
            when (criteria.sortBy) {
                "price_asc" -> query.orderBy("price", Query.Direction.ASCENDING)
                "price_desc" -> query.orderBy("price", Query.Direction.DESCENDING)
                else -> query.orderBy("rating", Query.Direction.DESCENDING)
            }
        }

        if (lastVisible != null) {
            query = query.startAfter(lastVisible)
        }

        return query.limit(10) // Cursor pagination batch of 10 items for Free-Tier cost optimization
    }

    /**
     * Client-side enforcement for multi-field criteria (price range + maxDistanceKm)
     * that cannot all be expressed as simultaneous Firestore range inequalities.
     */
    fun matchesPriceAndDistance(
        price: Double,
        itemLat: Double,
        itemLng: Double,
        userLat: Double,
        userLng: Double,
        criteria: FilterCriteria
    ): Boolean {
        if (criteria.minPrice > 0.0 && price < criteria.minPrice) return false
        if (criteria.maxPrice < 1000000.0 && price > criteria.maxPrice) return false
        if (criteria.maxDistanceKm in 0.1..499.9 &&
            LandmarkAddress.isValid(itemLat, itemLng) &&
            LandmarkAddress.isValid(userLat, userLng)
        ) {
            val distKm = HaversinePrecisionNavigator.calculateDistance(userLat, userLng, itemLat, itemLng) / 1000.0
            if (distKm > criteria.maxDistanceKm) return false
        }
        return true
    }

    // 3. Search History & Suggestions Storage
    fun saveSearchHistoryQuery(context: Context, keyword: String) {
        if (keyword.isBlank()) return
        val prefs = context.getSharedPreferences("YS_Search_History_2026", Context.MODE_PRIVATE)
        val existing = getSearchHistory(context).toMutableList()
        existing.remove(keyword)
        existing.add(0, keyword)
        val top10 = existing.take(10)

        val jsonArray = JSONArray()
        top10.forEach { jsonArray.put(it) }
        prefs.edit().putString("KEY_SEARCH_HISTORY", jsonArray.toString()).apply()
    }

    fun getSearchHistory(context: Context): List<String> {
        val prefs = context.getSharedPreferences("YS_Search_History_2026", Context.MODE_PRIVATE)
        val raw = prefs.getString("KEY_SEARCH_HISTORY", "[]") ?: "[]"
        val list = mutableListOf<String>()
        try {
            val jsonArray = JSONArray(raw)
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
        } catch (e: Exception) {
            SafeLog.warnHandled("SearchAndFilterEngine", e)
        }
        return list
    }

    fun clearSearchHistory(context: Context) {
        context.getSharedPreferences("YS_Search_History_2026", Context.MODE_PRIVATE)
            .edit().remove("KEY_SEARCH_HISTORY").apply()
    }

    // 4. Voice Search Speech Recognizer Intent Builder
    fun createVoiceSearchIntent(): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA") // Standard Arabic recognizer fallback
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-YE") // Yemen dialect preference
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث للبحث عن خدمة أو مركز تجاري...")
        }
    }
}
