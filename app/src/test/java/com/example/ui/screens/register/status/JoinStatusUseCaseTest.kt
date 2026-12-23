package com.example.ui.screens.register.status

import com.example.data.*
import org.junit.Assert.*
import org.junit.Test

class JoinStatusUseCaseTest {
    
    private val useCase = JoinStatusUseCase()
    
    @Test
    fun `determineStatus - empty phone returns NoRequest`() {
        val result = useCase.determineStatus(
            joinPhone = "",
            pendingProviders = emptyList(),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )
        assertTrue(result is JoinStatus.NoRequest)
    }
    
    @Test
    fun `determineStatus - unknown phone returns PendingGeneric`() {
        val result = useCase.determineStatus(
            joinPhone = "779999999",
            pendingProviders = emptyList(),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )
        assertTrue(result is JoinStatus.PendingGeneric)
    }
    
    @Test
    fun `determineStatus - rejected provider returns Rejected`() {
        val pendingProvider = PendingProviderEntity(
            id = "test",
            name = "Test Provider",
            phone = "771234567",
            categoryId = "provider",
            area = "صنعاء",
            status = "REJECTED",
            reason = "مستندات غير واضحة"
        )
        
        val result = useCase.determineStatus(
            joinPhone = "771234567",
            pendingProviders = listOf(pendingProvider),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )
        
        assertTrue(result is JoinStatus.Rejected)
        assertEquals("مستندات غير واضحة", (result as JoinStatus.Rejected).reason)
    }

    @Test
    fun `determineStatus - newer pending retry overrides older rejected doc`() {
        val oldRejected = PendingProviderEntity(
            id = "771234567",
            name = "Old Store",
            phone = "771234567",
            categoryId = "STORE",
            area = "صنعاء",
            status = "REJECTED",
            reason = "صورة الهوية غير واضحة",
            timestamp = 1_700_000_000_000L
        )
        val newPending = PendingProviderEntity(
            id = "771234567_1700000500000",
            name = "New Store",
            phone = "771234567",
            categoryId = "STORE",
            area = "صنعاء",
            status = "PENDING",
            timestamp = 1_700_000_500_000L
        )

        val result = useCase.determineStatus(
            joinPhone = "771234567",
            pendingProviders = listOf(oldRejected, newPending),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )

        assertTrue(result is JoinStatus.PendingStore)
        assertEquals("New Store", (result as JoinStatus.PendingStore).store.name)
    }

    @Test
    fun `determineStatus - stale rejection notification does not override newer pending request`() {
        val newPending = PendingProviderEntity(
            id = "771234567_1700000900000",
            name = "Technician Retry",
            phone = "771234567",
            categoryId = "electrician",
            area = "صنعاء",
            status = "PENDING",
            timestamp = 1_700_000_900_000L
        )
        val oldRejectionNotif = NotificationEntity(
            id = "n1",
            title = "رفض طلب الانضمام",
            message = "نقص في البيانات",
            targetValue = "771234567",
            timestamp = 1_700_000_100_000L
        )

        val result = useCase.determineStatus(
            joinPhone = "771234567",
            pendingProviders = listOf(newPending),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = listOf(oldRejectionNotif)
        )

        assertTrue(result is JoinStatus.PendingTechnician)
    }

    @Test
    fun `determineStatus - approved client in registeredUsersList returns ActiveClient`() {
        val userMap = mapOf<String, Any>(
            "id" to "775554433",
            "name" to "أحمد علي",
            "phone" to "775554433",
            "isApproved" to true,
            "status" to "APPROVED"
        )

        val result = useCase.determineStatus(
            joinPhone = "775554433",
            pendingProviders = emptyList(),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList(),
            registeredUsersList = listOf(userMap)
        )

        assertTrue(result is JoinStatus.ActiveClient)
    }

    @Test
    fun `determineStatus - approved store returns ActiveStore with matching section`() {
        val activeStore = StoreEntity(
            id = "store_771112233",
            name = "اليسري للبهارات",
            phone = "771112233",
            ownerId = "771112233",
            sectionId = "stores",
            isActive = true,
            isApproved = true
        )

        val result = useCase.determineStatus(
            joinPhone = "771112233",
            pendingProviders = emptyList(),
            providers = emptyList(),
            stores = listOf(activeStore),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )

        assertTrue(result is JoinStatus.ActiveStore)
        assertEquals("stores", (result as JoinStatus.ActiveStore).businessType)
    }

    @Test
    fun `determineStatus - pending job seeker returns PendingJobSeeker`() {
        val seeker = PendingProviderEntity(
            id = "774443322",
            name = "خالد محمد",
            phone = "774443322",
            categoryId = "JOB_SEEKER",
            profession = "JOB_SEEKER",
            area = "عدن",
            status = "PENDING",
            timestamp = 1_700_000_500_000L
        )

        val result = useCase.determineStatus(
            joinPhone = "774443322",
            pendingProviders = listOf(seeker),
            providers = emptyList(),
            stores = emptyList(),
            properties = emptyList(),
            categories = emptyList(),
            notifications = emptyList()
        )

        assertTrue(result is JoinStatus.PendingJobSeeker)
    }
}
