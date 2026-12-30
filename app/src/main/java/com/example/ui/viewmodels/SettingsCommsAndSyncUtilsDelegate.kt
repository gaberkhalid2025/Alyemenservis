package com.example.ui.viewmodels

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.utils.Conflict
import com.example.utils.ConflictResolver
import com.example.utils.FullSyncManager
import com.example.utils.OfflineQueueManager
import com.example.utils.Resolution
import kotlinx.coroutines.launch

internal class SettingsCommsAndSyncUtilsDelegate(private val vm: SettingsViewModel) {

    fun toggleChatParticipant(participantType: SettingsViewModel.ChatParticipantType) {
        val role = vm.getAdminViewModel?.invoke()?.adminRole?.value ?: vm.appState._adminRole.value
        if (!com.example.utils.AdminSecurityManager.hasSupervisorPermission(role)) {
            vm.triggerNotification?.invoke("⛔ غير مصرح: تعديل إعدادات مشاركي الدردشة متاح للإدارة فقط")
            return
        }
        val current = vm._blockedChatParticipants.value
        vm._blockedChatParticipants.value = if (participantType in current) {
            current - participantType
        } else {
            current + participantType
        }
        try {
            vm.db.collection("settings").document("chat_participants")
                ?.set(mapOf("blocked" to vm._blockedChatParticipants.value.map { it.name }))
        } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("SettingsCommsAndSyncUtilsDelegate", ignoredErr) }
    }

    fun isChatBlockedFor(participantType: SettingsViewModel.ChatParticipantType): Boolean {
        return participantType in vm._blockedChatParticipants.value ||
            SettingsViewModel.ChatParticipantType.ALL in vm._blockedChatParticipants.value
    }

    fun canParticipateInChat(participantType: SettingsViewModel.ChatParticipantType): Boolean {
        return !isChatBlockedFor(participantType)
    }

    fun startVoiceCall(name: String, role: String) {
        vm._activeVoiceCall.value = Pair(name, role)
    }

    fun endVoiceCall() {
        vm._activeVoiceCall.value = null
    }

    fun triggerManualSync(context: Context, onComplete: ((Boolean) -> Unit)? = null) {
        vm.viewModelScope.launch {
            try {
                val syncMgr = FullSyncManager(context)
                val success = syncMgr.syncAllSettings()
                if (success) {
                    vm.triggerToast("🔄 تم استكمال المزامنة بنجاح")
                } else {
                    vm.triggerToast("⚠️ تعذرت المزامنة المباشرة مع السحابة")
                }
                onComplete?.invoke(success)
            } catch (e: Exception) {
                com.example.utils.SafeLog.error("SettingsViewModel", "Error in triggerManualSync", e)
                onComplete?.invoke(false)
            }
        }
    }

    fun resolveConflict(context: Context, conflict: Conflict, resolution: Resolution) {
        try {
            ConflictResolver(context).resolveConflict(conflict, resolution)
            vm.triggerToast("✅ تم حل التعارض بنجاح")
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("SettingsViewModel", "Error resolving conflict", e)
        }
    }

    fun retryOfflineQueue(context: Context) {
        try {
            OfflineQueueManager(context).retryFailedRequests()
            vm.triggerToast("🚀 جاري إعادة إرسال العمليات المتبقية...")
        } catch (e: Exception) {
            com.example.utils.SafeLog.error("SettingsViewModel", "Error retrying offline queue", e)
        }
    }
}
