package com.example.ui.screens.chat

import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.animation.*
import com.example.ui.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import com.example.NetworkUtils
import com.example.ui.screens.dashboard.components.UnifiedEmptyState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.models.ChannelType
import com.example.data.models.ChatChannel
import com.example.utils.DateFormatter
import com.example.utils.VisualThemePalette
import java.util.*

@Composable
fun ChatListScreen(
    currentUserId: String,
    currentUserName: String,
    themeColors: VisualThemePalette,
    chatListViewModel: ChatListViewModel = hiltViewModel(),
    onChannelClick: (ChatChannel) -> Unit,
    onBackClick: () -> Unit,
    onStartSupportChat: (() -> Unit)? = null
) {
    val channels by chatListViewModel.channels.collectAsStateWithLifecycle()
    val selectedFilter by chatListViewModel.selectedFilter.collectAsStateWithLifecycle()
    val searchQuery by chatListViewModel.searchQuery.collectAsStateWithLifecycle()
    val isLoading by chatListViewModel.isLoading.collectAsStateWithLifecycle()

    androidx.activity.compose.BackHandler(enabled = true, onBack = onBackClick)

    var channelToDelete by remember { mutableStateOf<ChatChannel?>(null) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    val isEn = isEnglish()

    val filters = remember(isEn) {
        listOf(
            Pair("ALL", trText("الكل", "All", isEn)),
            Pair("UNREAD", trText("غير مقروءة 🔔", "Unread 🔔", isEn)),
            Pair("SUPPORT", trText("الدعم الفني 🛠️", "Support 🛠️", isEn)),
            Pair("TECHNICIANS", trText("الفنيين 🧰", "Technicians 🧰", isEn)),
            Pair("STORES", trText("المتاجر 🏬", "Stores 🏬", isEn)),
            Pair("RESTAURANTS", trText("المطاعم 🍽️", "Restaurants 🍽️", isEn))
        )
    }

    LaunchedEffect(currentUserId) {
        if (currentUserId.isNotBlank()) {
            chatListViewModel.loadUserChannels(currentUserId)
            chatListViewModel.setUserPresence(currentUserId, true)
        }
    }

    val filteredChannels = remember(channels, selectedFilter, searchQuery, currentUserId) {
        val list = channels.filter { channel ->
            val otherUserId = channel.participants.firstOrNull { it != currentUserId } ?: ""
            val otherName = channel.participantNames[otherUserId] ?: ""
            val matchesSearch = searchQuery.isBlank() ||
                    otherName.contains(searchQuery, ignoreCase = true) ||
                    channel.lastMessage.contains(searchQuery, ignoreCase = true) ||
                    channel.title.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "UNREAD" -> channel.getUnreadFor(currentUserId) > 0
                "SUPPORT" -> channel.type == ChannelType.SUPPORT ||
                        channel.relatedEntityType == "SUPPORT" ||
                        channel.title.contains("دعم", ignoreCase = true) ||
                        channel.description.contains("دعم", ignoreCase = true)
                "TECHNICIANS" -> channel.type == ChannelType.PROVIDER ||
                        channel.relatedEntityType == "TECHNICIAN" ||
                        channel.relatedEntityType == "URGENT_REQUEST" ||
                        channel.relatedEntityType == "BOOKING"
                "STORES" -> channel.type == ChannelType.STORE ||
                        channel.relatedEntityType == "STORE" ||
                        channel.title.contains("متجر", ignoreCase = true)
                "RESTAURANTS" -> channel.relatedEntityType == "RESTAURANT" ||
                        channel.title.contains("مطعم", ignoreCase = true) ||
                        channel.title.contains("كافيه", ignoreCase = true)
                else -> true
            }

            val hasMessages = channel.lastMessage.isNotBlank() || channel.lastMessageTime > 0L // FIXED: Only display channels with actual messages

            matchesSearch && matchesFilter && hasMessages
        }
        
        // Deduplicate support channels if user has multiple legacy ones
        list.distinctBy { ch ->
            if (ch.type == ChannelType.SUPPORT || ch.id.startsWith("support_") || ch.title.contains("الدعم الفني")) "SUPPORT_MAIN_CHANNEL"
            else ch.id
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themeColors.surface)
                .border(1.dp, themeColors.border)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(themeColors.textPrimary.copy(alpha = 0.08f), CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("رجوع", "Back"), tint = themeColors.textPrimary)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("المحادثات والرسائل", "Chats & Messages"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.textPrimary
                )
                Text(
                    text = tr("تواصل فوري وآمن 🔒", "Instant & secure messaging 🔒"),
                    fontSize = 11.sp,
                    color = themeColors.accent
                )
            }

            if (channels.isNotEmpty()) {
                Box {
                    IconButton(onClick = { showTopMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = tr("خيارات", "Options"), tint = themeColors.textPrimary)
                    }
                    DropdownMenu(
                        expanded = showTopMenu,
                        onDismissRequest = { showTopMenu = false },
                        modifier = Modifier.background(themeColors.surface)
                    ) {
                        DropdownMenuItem(
                            text = { Text(tr("حذف جميع المحادثات", "Delete All Chats"), color = Color(0xFFE53935), fontSize = 13.sp) },
                            onClick = {
                                showTopMenu = false
                                showDeleteAllDialog = true
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE53935)) }
                        )
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { chatListViewModel.setSearchQuery(it) },
            placeholder = { Text(tr("بحث في المحادثات...", "Search chats..."), fontSize = 12.sp, color = themeColors.textSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = tr("بحث", "Search"), tint = themeColors.textSecondary) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary,
                focusedBorderColor = themeColors.primary,
                unfocusedBorderColor = themeColors.border,
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        // Filter Pills
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filters, key = { it.first }) { (key, title) ->
                val isSelected = selectedFilter == key
                Surface(
                    color = if (isSelected) themeColors.primary else themeColors.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) themeColors.primary else themeColors.border),
                    modifier = Modifier.clickable { chatListViewModel.setFilter(key) }
                ) {
                    Text(
                        text = title,
                        fontSize = 12.sp,
                        color = if (isSelected) Color.White else themeColors.textPrimary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        HorizontalDivider(color = themeColors.border, thickness = 1.dp, modifier = Modifier.padding(vertical = 6.dp))

        val context = LocalContext.current
        val isOnline = remember(channels) { NetworkUtils.isNetworkAvailable(context) }

        // Channels List
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = themeColors.primary)
                    Text(
                        text = tr("جاري تحميل المحادثات... ⏳", "Loading chats... ⏳"),
                        fontSize = 13.sp,
                        color = themeColors.textSecondary
                    )
                }
            }
        } else if (!isOnline && filteredChannels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                UnifiedEmptyState(
                    title = tr("لا يوجد اتصال بالإنترنت", "No Internet Connection"),
                    description = tr("تعذر تحميل قائمة المحادثات. يرجى التأكد من اتصالك بالإنترنت والضغط على إعادة المحاولة.", "Could not load chats. Please check your connection and retry."),
                    iconText = "📡",
                    actionLabel = tr("إعادة المحاولة 🔄", "Retry 🔄"),
                    onActionClick = {
                        if (currentUserId.isNotBlank()) {
                            chatListViewModel.loadUserChannels(currentUserId)
                        }
                    },
                    themeColors = themeColors
                )
            }
        } else if (filteredChannels.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                UnifiedEmptyState(
                    title = if (searchQuery.isNotBlank()) tr("لا توجد نتائج بحث مطابقة", "No matching chats found") else tr("لا توجد رسائل حالياً", "No messages yet"),
                    description = if (searchQuery.isNotBlank()) tr("جرب البحث باسم آخر أو كلمة مختلفة.", "Try searching with a different name or keyword.") else tr("تواصل بأمان مع الفنيين ومزودي الخدمات أو فريق الدعم الفني.", "Message technicians, service providers, or support securely."),
                    iconText = "💬",
                    actionLabel = if (onStartSupportChat != null && searchQuery.isBlank()) tr("بدء محادثة مع الدعم الفني 🛠️", "Chat with Support 🛠️") else null,
                    onActionClick = onStartSupportChat,
                    themeColors = themeColors
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredChannels, key = { it.id }) { channel ->
                    val otherUserId = channel.participants.firstOrNull { it != currentUserId } ?: ""
                    val otherName = channel.participantNames[otherUserId] ?: channel.title.ifBlank { tr("مستخدم", "User") }
                    val otherPhoto = channel.participantPhotos[otherUserId] ?: channel.groupAvatarUrl
                    val unread = channel.getUnreadFor(currentUserId)

                    ChannelItemCard(
                        channel = channel,
                        otherUserId = otherUserId,
                        otherName = otherName,
                        otherPhoto = otherPhoto,
                        unreadCount = unread,
                        chatListViewModel = chatListViewModel,
                        themeColors = themeColors,
                        onClick = { onChannelClick(channel) },
                        onDeleteClick = { channelToDelete = channel }
                    )
                }
            }
        }
    }

    // Single Channel Delete Dialog
    channelToDelete?.let { targetChannel ->
        AlertDialog(
            onDismissRequest = { channelToDelete = null },
            title = { Text(tr("حذف المحادثة", "Delete Chat"), color = themeColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = { Text(tr("هل أنت متأكد من رغبتك في حذف هذه المحادثة بالكامل؟ لا يمكن التراجع بعد الحذف.", "Are you sure you want to delete this conversation? This cannot be undone."), color = themeColors.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        chatListViewModel.deleteChannel(targetChannel.id)
                        channelToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) {
                    Text(tr("حذف الآن", "Delete"), color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { channelToDelete = null }) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary)
                }
            },
            containerColor = themeColors.surface
        )
    }

    // Delete All Channels Dialog
    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text(tr("حذف جميع المحادثات", "Delete All Chats"), color = themeColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = { Text(tr("سيتم حذف كافة المحادثات والرسائل الخاصة بك بشكل نهائي. هل تريد الاستمرار؟", "All of your chats and messages will be permanently deleted. Continue?"), color = themeColors.textSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        chatListViewModel.deleteAllChannels(channels)
                        showDeleteAllDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935))
                ) {
                    Text(tr("نعم، حذف الكل", "Yes, Delete All"), color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary)
                }
            },
            containerColor = themeColors.surface
        )
    }
}
