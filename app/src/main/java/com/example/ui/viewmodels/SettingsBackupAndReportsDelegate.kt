package com.example.ui.viewmodels

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal class SettingsBackupAndReportsDelegate(private val vm: SettingsViewModel) {

    private fun isAdminAuthorized(): Boolean =
        com.example.utils.AdminSecurityManager.hasAdminPermission(vm.mainViewModel.adminViewModel.adminRole.value)

    fun exportComplaintsToCSV() = exportComplaintsToCsvInternal(vm)

    fun exportComplaintsToPDF() = exportComplaintsToPdfInternal(vm)

    fun exportPerformanceReportToPDF() = exportPerformanceReportToPdfInternal(vm)

    fun createSystemBackup(onComplete: (Boolean, String) -> Unit) {
        if (!isAdminAuthorized()) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: إنشاء النسخ الاحتياطي متاح للإدارة فقط")
            onComplete(false, "Unauthorized")
            return
        }
        val providersSnap = vm.mainViewModel.homeViewModel._providers.value
        val bookingsSnap = vm.mainViewModel.bookingViewModel._bookings.value
        val categoriesSnap = vm.mainViewModel.homeViewModel._categories.value
        val storesSnap = vm.mainViewModel.adminViewModel._stores.value
        val propsSnap = vm.mainViewModel.adminViewModel._properties.value

        vm.viewModelScope.launch(Dispatchers.IO) {
            try {
                val root = JSONObject()

                val provArray = JSONArray()
                providersSnap.forEach { prov ->
                    val obj = JSONObject()
                    obj.put("id", prov.id)
                    obj.put("name", prov.name)
                    obj.put("phone", prov.phone)
                    obj.put("customCategoryName", prov.customCategoryName)
                    obj.put("cityId", prov.cityId)
                    obj.put("localNeighborhood", prov.localNeighborhood)
                    obj.put("isAvailable", prov.isAvailable)
                    obj.put("rating", prov.rating.toDouble())
                    obj.put("numReviews", prov.numReviews)
                    provArray.put(obj)
                }
                root.put("providers", provArray)

                val bookArray = JSONArray()
                bookingsSnap.forEach { b ->
                    val obj = JSONObject()
                    obj.put("id", b.id)
                    obj.put("customerPhone", b.customerPhone)
                    obj.put("customerName", b.customerName)
                    obj.put("customerArea", b.customerArea)
                    obj.put("providerId", b.providerId)
                    obj.put("providerName", b.providerName)
                    obj.put("dateString", b.dateString)
                    obj.put("timeString", b.timeString)
                    obj.put("serviceType", b.serviceType)
                    obj.put("status", b.status)
                    bookArray.put(obj)
                }
                root.put("bookings", bookArray)

                val catArray = JSONArray()
                categoriesSnap.forEach { c ->
                    val obj = JSONObject()
                    obj.put("id", c.id)
                    obj.put("name", c.name)
                    obj.put("icon", c.icon)
                    obj.put("parentId", c.parentId)
                    obj.put("isMainCategory", c.isMainCategory)
                    catArray.put(obj)
                }
                root.put("categories", catArray)

                val storeArray = JSONArray()
                storesSnap.forEach { s ->
                    val obj = JSONObject()
                    obj.put("id", s.id)
                    obj.put("name", s.name)
                    obj.put("description", s.description)
                    obj.put("phone", s.phone)
                    obj.put("ownerName", s.ownerName)
                    obj.put("cityId", s.cityId)
                    obj.put("localNeighborhood", s.localNeighborhood)
                    obj.put("isActive", s.isActive)
                    storeArray.put(obj)
                }
                root.put("stores", storeArray)

                val propArray = JSONArray()
                propsSnap.forEach { p ->
                    val obj = JSONObject()
                    obj.put("id", p.id)
                    obj.put("title", p.title)
                    obj.put("description", p.description)
                    obj.put("price", p.price)
                    obj.put("phone", p.phone)
                    obj.put("cityId", p.cityId)
                    obj.put("ownerName", p.ownerName)
                    obj.put("isActive", p.isActive)
                    propArray.put(obj)
                }
                root.put("properties", propArray)

                val jsonStr = root.toString()
                val byteSize = jsonStr.toByteArray(Charsets.UTF_8).size
                if (byteSize > 850_000) {
                    withContext(Dispatchers.Main) {
                        vm.mainViewModel.triggerNotification("⚠️ حجم النسخة يتجاوز حد وثيقة السحابة (850 كيلوبايت)؛ يرجى تصديرها محلياً أو تقسيمها.")
                        onComplete(false, "Backup payload too large for single Firestore doc ($byteSize bytes)")
                    }
                    return@launch
                }

                val backupId = "backup_" + System.currentTimeMillis()
                val backupData = hashMapOf(
                    "id" to backupId,
                    "timestamp" to Timestamp.now(),
                    "data" to jsonStr,
                    "summary" to "Providers: ${providersSnap.size}, Bookings: ${bookingsSnap.size}, Categories: ${categoriesSnap.size}, Stores: ${storesSnap.size}"
                )
                vm.db.collection("database_backups").document(backupId).set(backupData).await()
                withContext(Dispatchers.Main) {
                    vm.mainViewModel.triggerNotification("💾 تم إنشاء النسخة الاحتياطية السحابية وحفظها بنجاح!")
                    onComplete(true, jsonStr)
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("SettingsBackupDelegate", "Backup creation failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    vm.mainViewModel.triggerNotification("❌ فشل حفظ النسخة الاحتياطية: ${e.localizedMessage ?: "خطأ في الاتصال"}")
                    onComplete(false, e.message ?: "Unknown error")
                }
            }
        }
    }

    fun restoreSystemFromBackup(jsonStr: String, onComplete: (Boolean, String) -> Unit) {
        if (!isAdminAuthorized()) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: استعادة النسخ الاحتياطية متاحة للإدارة فقط")
            onComplete(false, "Unauthorized")
            return
        }
        if (jsonStr.isBlank() || jsonStr.length > 5_000_000) {
            onComplete(false, "ملف النسخة الاحتياطية فارغ أو يتجاوز الحجم المسموح")
            return
        }
        vm.viewModelScope.launch(Dispatchers.IO) {
            try {
                val root = JSONObject(jsonStr)
                val ops = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()

                if (root.has("providers")) {
                    val array = root.getJSONArray("providers")
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val phone = obj.optString("phone", id).trim()
                        val data = hashMapOf<String, Any>(
                            "id" to id,
                            "name" to obj.optString("name", ""),
                            "phone" to phone,
                            "customCategoryName" to obj.optString("customCategoryName", ""),
                            "cityId" to obj.optString("cityId", ""),
                            "localNeighborhood" to obj.optString("localNeighborhood", ""),
                            "isAvailable" to obj.optBoolean("isAvailable", true),
                            "rating" to obj.optDouble("rating", 4.5).toFloat(),
                            "numReviews" to obj.optInt("numReviews", 1),
                            "updatedAt" to System.currentTimeMillis()
                        )
                        ops.add(vm.db.collection("providers").document(id) to data)
                    }
                }

                if (root.has("bookings")) {
                    val array = root.getJSONArray("bookings")
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val data = hashMapOf<String, Any>(
                            "id" to id,
                            "customerPhone" to obj.optString("customerPhone", ""),
                            "customerName" to obj.optString("customerName", ""),
                            "customerArea" to obj.optString("customerArea", ""),
                            "providerId" to obj.optString("providerId", ""),
                            "providerName" to obj.optString("providerName", ""),
                            "dateString" to obj.optString("dateString", ""),
                            "timeString" to obj.optString("timeString", ""),
                            "serviceType" to obj.optString("serviceType", ""),
                            "status" to obj.optString("status", "PENDING"),
                            "updatedAt" to System.currentTimeMillis()
                        )
                        ops.add(vm.db.collection("bookings").document(id) to data)
                    }
                }

                if (root.has("categories")) {
                    val array = root.getJSONArray("categories")
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val data = hashMapOf<String, Any>(
                            "id" to id,
                            "name" to obj.optString("name", ""),
                            "icon" to obj.optString("icon", ""),
                            "parentId" to obj.optString("parentId", ""),
                            "isMainCategory" to obj.optBoolean("isMainCategory", true)
                        )
                        ops.add(vm.db.collection("categories").document(id) to data)
                    }
                }

                if (root.has("stores")) {
                    val array = root.getJSONArray("stores")
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val data = hashMapOf<String, Any>(
                            "id" to id,
                            "name" to obj.optString("name", ""),
                            "description" to obj.optString("description", ""),
                            "phone" to obj.optString("phone", ""),
                            "ownerName" to obj.optString("ownerName", ""),
                            "cityId" to obj.optString("cityId", ""),
                            "localNeighborhood" to obj.optString("localNeighborhood", ""),
                            "isActive" to obj.optBoolean("isActive", true),
                            "updatedAt" to System.currentTimeMillis()
                        )
                        ops.add(vm.db.collection("stores").document(id) to data)
                    }
                }

                if (root.has("properties")) {
                    val array = root.getJSONArray("properties")
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id", "").trim()
                        if (id.isBlank()) continue
                        val data = hashMapOf<String, Any>(
                            "id" to id,
                            "title" to obj.optString("title", ""),
                            "description" to obj.optString("description", ""),
                            "price" to obj.optDouble("price", 0.0),
                            "phone" to obj.optString("phone", ""),
                            "cityId" to obj.optString("cityId", ""),
                            "ownerName" to obj.optString("ownerName", ""),
                            "isActive" to obj.optBoolean("isActive", true),
                            "updatedAt" to System.currentTimeMillis()
                        )
                        ops.add(vm.db.collection("properties").document(id) to data)
                    }
                }

                ops.chunked(450).forEach { chunk ->
                    val batch = vm.db.batch()
                    chunk.forEach { (ref, payload) ->
                        batch.set(ref, payload, SetOptions.merge())
                    }
                    batch.commit().await()
                }

                withContext(Dispatchers.Main) {
                    vm.mainViewModel.triggerNotification("💚 تم استعادة قاعدة البيانات بدمج آمن ومزامنتها سحابياً!")
                    onComplete(true, "Success")
                }
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("SettingsBackupDelegate", "Backup restore failed: ${e.message}")
                withContext(Dispatchers.Main) {
                    vm.mainViewModel.triggerNotification("❌ فشلت عملية الاستعادة: ${e.localizedMessage ?: "بيانات غير صالحة"}")
                    onComplete(false, e.message ?: "Unknown parsing error")
                }
            }
        }
    }

    fun exportSelectedCollectionsAsJson(selectedCollections: List<String>, onResult: (String) -> Unit) {
        if (!isAdminAuthorized()) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: التصدير متاح للإدارة فقط")
            onResult("{}")
            return
        }
        vm.viewModelScope.launch {
            val rootJson = JSONObject()
            if (selectedCollections.isEmpty()) {
                onResult("{}")
                return@launch
            }
            var completedCount = 0
            selectedCollections.forEach { col ->
                vm.db.collection(col).limit(500).get().addOnSuccessListener { snapshot ->
                    val arr = JSONArray()
                    snapshot?.documents?.forEach { doc ->
                        val obj = JSONObject()
                        doc.data?.forEach { (k, v) ->
                            if (v != null && k != "passwordHash" && k != "password") {
                                obj.put(k, v.toString())
                            }
                        }
                        obj.put("id", doc.id)
                        arr.put(obj)
                    }
                    rootJson.put(col, arr)
                    completedCount++
                    if (completedCount == selectedCollections.size) {
                        onResult(rootJson.toString(4))
                    }
                }.addOnFailureListener {
                    completedCount++
                    if (completedCount == selectedCollections.size) {
                        onResult(rootJson.toString(4))
                    }
                }
            }
        }
    }

    fun saveBackupToLocalStorage(context: Context, jsonStr: String, fileName: String): String {
        val safeName = if (fileName.endsWith(".json")) fileName else "$fileName.json"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/json")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/YemenServicesBackups")
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonStr.toByteArray(Charsets.UTF_8))
                    }
                    return "${Environment.DIRECTORY_DOWNLOADS}/YemenServicesBackups/$safeName"
                }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsBackupAndReportsDelegate", ignoredErr) }
        }
        return try {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
            val backupFolder = File(baseDir, "YemenServicesBackups").apply { mkdirs() }
            val targetFile = File(backupFolder, safeName)
            targetFile.writeText(jsonStr, Charsets.UTF_8)
            targetFile.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    fun setSecondaryFirebaseConfig(
        projectId: String,
        apiKey: String,
        appId: String,
        storageBucket: String,
        isEnabled: Boolean
    ) {
        if (!isAdminAuthorized()) {
            vm.mainViewModel.triggerNotification("⛔ غير مصرح: تعديل إعدادات الخادم الثانوي متاح للإدارة فقط")
            return
        }
        val map = mapOf(
            "secondary_projectId" to projectId,
            "secondary_apiKey" to apiKey,
            "secondary_appId" to appId,
            "secondary_storageBucket" to storageBucket,
            "secondary_enabled" to isEnabled
        )
        vm.db.collection("admin_settings").document("secondary_firebase").set(map)
        vm.mainViewModel.triggerNotification(
            if (isEnabled) "🟢 تم تفعيل المزامنة المزدوجة مع حساب Firebase الثانوي بنجاح!" else "🔴 تم إيقاف المزامنة مع الحساب الثانوي"
        )
    }
}
