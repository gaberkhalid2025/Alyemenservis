package com.example.ui.viewmodels

import androidx.lifecycle.ViewModel
import com.example.ui.*
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

sealed class BaseUiState<out T> {
    object Idle : BaseUiState<Nothing>()
    object Loading : BaseUiState<Nothing>()
    data class Success<T>(val data: T) : BaseUiState<T>()
    data class Error(val message: String, val throwable: Throwable? = null) : BaseUiState<Nothing>()
    
    fun isLoading(): Boolean = this is Loading
    fun isSuccess(): Boolean = this is Success
    fun isError(): Boolean = this is Error
}

open class BaseViewModel : ViewModel() {

    open var appContext: android.content.Context? = null

    open val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    open val firestoreListeners = java.util.concurrent.CopyOnWriteArrayList<ListenerRegistration>()

    val coroutineExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        com.example.utils.SafeLog.error("BaseViewModel", "Unhandled coroutine error: ${throwable.message}", throwable)
        com.example.utils.AppErrorLogManager.logFirestoreError(
            "CoroutineUncaught",
            throwable.localizedMessage ?: "Unhandled Coroutine Exception",
            Exception(throwable)
        )
    }

    override fun onCleared() {
        super.onCleared()
        try {
            val iterator = firestoreListeners.iterator()
            while (iterator.hasNext()) {
                try {
                    iterator.next().remove()
                } catch (e: Exception) {
                    com.example.utils.SafeLog.warn("BaseViewModel", "Listener removal error: ${e.message}")
                }
            }
            firestoreListeners.clear()
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("BaseViewModel", "onCleared error: ${e.message}")
        }
    }

    fun launchSafe(
        onError: ((Throwable) -> Unit)? = null,
        block: suspend CoroutineScope.() -> Unit
    ): kotlinx.coroutines.Job = viewModelScope.launch(coroutineExceptionHandler) {
        try {
            block()
        } catch (e: Throwable) {
            com.example.utils.SafeLog.error("BaseViewModel", "launchSafe caught: ${e.message}", e)
            com.example.utils.AppErrorLogManager.logFirestoreError(
                "LaunchSafe",
                e.localizedMessage ?: "Error in launchSafe",
                Exception(e)
            )
            onError?.invoke(e)
        }
    }

    protected val _baseUiState = MutableStateFlow<BaseUiState<Any?>>(BaseUiState.Idle)
    val baseUiState: StateFlow<BaseUiState<Any?>> = _baseUiState.asStateFlow()
    
    protected fun setLoading() {
        _baseUiState.value = BaseUiState.Loading
    }
    
    protected fun setSuccess(data: Any? = null) {
        _baseUiState.value = BaseUiState.Success(data)
    }
    
    protected fun setError(message: String, throwable: Throwable? = null) {
        _baseUiState.value = BaseUiState.Error(message, throwable)
    }

    open fun com.google.firebase.firestore.Query.addSnapshotListenerReg(listener: (com.google.firebase.firestore.QuerySnapshot?, com.google.firebase.firestore.FirebaseFirestoreException?) -> Unit) {
        reg(this.addSnapshotListener(listener))
    }
    open fun com.google.firebase.firestore.DocumentReference.addSnapshotListenerReg(listener: (com.google.firebase.firestore.DocumentSnapshot?, com.google.firebase.firestore.FirebaseFirestoreException?) -> Unit) {
        reg(this.addSnapshotListener(listener))
    }

    open fun reg(listener: ListenerRegistration) {
        firestoreListeners.add(listener)
    }

    open val _toastMessage = MutableStateFlow<String?>(null)
    open val toastFlow: StateFlow<String?> = _toastMessage.asStateFlow()

    open fun triggerToast(msg: String) {
        _toastMessage.value = msg
    }

    open fun triggerNotification(msg: String) {
        _toastMessage.value = msg
    }

    open fun clearToast() {
        _toastMessage.value = null
    }

    protected fun sanitizeUserErrorMessage(errorMessage: String, throwable: Throwable?): String {
        val raw = throwable?.message.orEmpty().lowercase()
        val hint = when {
            "permission_denied" in raw || "permission denied" in raw -> "غير مصرح بتنفيذ هذا الإجراء."
            "unavailable" in raw || "network" in raw || "unable to resolve" in raw -> "يرجى التحقق من اتصال الإنترنت والمحاولة لاحقاً."
            "deadline" in raw || "timeout" in raw -> "استغرق الطلب وقتاً أطول من المعتاد، حاول مجدداً."
            else -> null
        }
        return if (hint != null) "⚠️ $errorMessage — $hint" else "⚠️ $errorMessage"
    }

    // دالة آمنة لعمليات Firestore مع معالجة الأخطاء
    protected open suspend fun <T> safeFirestoreCall(
        operation: suspend () -> T,
        onSuccess: (T) -> Unit = {},
        onError: (Exception) -> Unit = {},
        errorMessage: String = "حدث خطأ أثناء تنفيذ العملية"
    ) {
        try {
            val result = operation()
            onSuccess(result)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("BaseViewModel", "safeFirestoreCall: ${e.message}", e)
            com.example.utils.AppErrorLogManager.logFirestoreError("FirestoreCall", errorMessage, e)
            triggerNotification(sanitizeUserErrorMessage(errorMessage, e))
            onError(e)
        }
    }

    // دالة آمنة لعمليات Firestore مع Coroutine Context (Dispatchers.IO)
    protected open suspend fun <T> safeFirestoreCallWithCallback(
        operation: suspend () -> T,
        onSuccess: (T) -> Unit = {},
        onError: (Exception) -> Unit = {},
        errorMessage: String = "حدث خطأ أثناء تنفيذ العملية"
    ) {
        try {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                operation()
            }
            onSuccess(result)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("BaseViewModel", "Coroutine error: $errorMessage", e)
            com.example.utils.AppErrorLogManager.logFirestoreError("FirestoreCoroutineException", errorMessage, e)
            triggerNotification(sanitizeUserErrorMessage(errorMessage, e))
            onError(e)
        }
    }

    // دالة آمنة لعمليات Firestore مع callback
    protected open fun safeFirestoreCallWithCallback(
        operation: (onSuccess: () -> Unit, onFailure: (Exception) -> Unit) -> Unit,
        onSuccess: () -> Unit = {},
        onError: (Exception) -> Unit = {},
        errorMessage: String = "حدث خطأ أثناء تنفيذ العملية"
    ) {
        try {
            operation(
                {
                    onSuccess()
                },
                { exception ->
                    com.example.utils.AppErrorLogManager.logFirestoreError("FirestoreCallback", errorMessage, exception)
                    triggerNotification(sanitizeUserErrorMessage(errorMessage, exception))
                    onError(exception)
                }
            )
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("BaseViewModel", "Callback error: $errorMessage", e)
            com.example.utils.AppErrorLogManager.logFirestoreError("FirestoreException", errorMessage, e)
            triggerNotification(sanitizeUserErrorMessage(errorMessage, e))
            onError(e)
        }
    }

    // دالة لتحديث الحالة المحلية بأمان
    protected open fun <T> safeUpdateState(
        currentState: List<T>,
        newItem: T,
        filterCondition: (T) -> Boolean = { it == newItem }
    ): List<T> {
        return currentState.filter { !filterCondition(it) } + newItem
    }

    // دالة لعرض رسائل المزامنة
    protected open fun showSyncMessage(success: Boolean, action: String) {
        if (success) {
            triggerNotification("✅ تم $action بنجاح")
        } else {
            triggerNotification("⚠️ تم حفظ $action محلياً وسيتم المزامنة تلقائياً")
        }
    }

    open val _isRefreshing = MutableStateFlow(false)
    open val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    open fun setRefreshing(refreshing: Boolean) {
        _isRefreshing.value = refreshing
    }

    open val _uiErrorMessage = MutableStateFlow<String?>(null)
    open val uiErrorMessage: StateFlow<String?> = _uiErrorMessage.asStateFlow()

    open fun setUiError(message: String) {
        _uiErrorMessage.value = message
    }

    open fun clearUiError() {
        _uiErrorMessage.value = null
    }

    open suspend fun uploadImageStringOrUri(
        context: android.content.Context,
        input: String,
        storagePath: String,
        maxSizeBytes: Long = 300 * 1024L
    ): String {
        if (input.isBlank()) return ""
        if (input.startsWith("http://", ignoreCase = true)) return "https://" + input.substring(7)
        if (input.startsWith("https://", ignoreCase = true)) return input
        return try {
            if (input.startsWith("content://") || input.startsWith("file://")) {
                val uri = android.net.Uri.parse(input)
                val res = com.example.utils.FirebaseStorageUploader.uploadImageUri(
                    context, uri, storagePath, maxDimension = 800, maxSizeBytes = maxSizeBytes
                )
                val uploaded = res.getOrDefault("")
                if (uploaded.startsWith("content://") || uploaded.startsWith("file://")) "" else uploaded
            } else {
                com.example.utils.FirebaseStorageUploader.resolveBase64ToStorageUrl(
                    input, storagePath, maxDimension = 800, maxSizeBytes = maxSizeBytes
                ).ifBlank { input }
            }
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("BaseViewModel", "uploadImageStringOrUri fallback: ${e.message}")
            if (input.startsWith("content://") || input.startsWith("file://")) "" else input
        }
    }

    open fun getAuthEmailForPhone(phone: String): String {
        val cleanPhone = phone.replace("+", "").replace(" ", "")
        return "user_$cleanPhone@yemen-services.app"
    }

    open fun getDefaultStoresList(): List<com.example.data.StoreEntity> = emptyList()
    open fun getDefaultPropertiesList(): List<com.example.data.PropertyEntity> = emptyList()
}

class FirestorePaginationHelper<T : Any>(
    private val collection: String,
    private val limit: Int = 20,
    private val orderBy: String = "createdAt",
    private val descending: Boolean = true
) {
    private var lastDocument: com.google.firebase.firestore.DocumentSnapshot? = null
    private var hasMoreData = true
    
    suspend fun loadNextPage(
        db: com.google.firebase.firestore.FirebaseFirestore,
        mapper: (com.google.firebase.firestore.DocumentSnapshot) -> T?
    ): List<T> {
        if (!hasMoreData) return emptyList()
        
        try {
            var query = db.collection(collection)
                .orderBy(orderBy, if (descending) com.google.firebase.firestore.Query.Direction.DESCENDING else com.google.firebase.firestore.Query.Direction.ASCENDING)
                .limit(limit.toLong())
            
            lastDocument?.let {
                query = query.startAfter(it)
            }
            
            val snapshot = query.get().await()
            
            if (snapshot.documents.isEmpty()) {
                hasMoreData = false
                return emptyList()
            }
            
            val items = snapshot.documents.mapNotNull { mapper(it) }
            lastDocument = snapshot.documents.lastOrNull()
            hasMoreData = snapshot.documents.size == limit
            
            return items
            
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("FirestorePagination", "loadNextPage failed: ${e.message}")
            return emptyList()
        }
    }
    
    fun reset() {
        lastDocument = null
        hasMoreData = true
    }
}

