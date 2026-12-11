package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.WriteResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.models.bo.ServiceItem
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServiceCatalogRepositoryWriteTest {

    private lateinit var repository: ServiceCatalogRepository

    private val mockFirestore = mockk<Firestore>()
    private val catalogCollection = mockk<CollectionReference>()
    private val catalogReference = mockk<DocumentReference>()
    private val documentFuture = mockk<ApiFuture<DocumentSnapshot>>()
    private val documentSnapshot = mockk<DocumentSnapshot>()
    private val writeFuture = mockk<ApiFuture<WriteResult>>()
    private val setFields = slot<Map<String, Any>>()
    private val updateFields = slot<Map<String, Any>>()

    @BeforeEach
    fun setup() {
        repository = ServiceCatalogRepository(mockFirestore)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.SERVICE_CATALOGS)
        } returns catalogCollection

        every {
            catalogCollection.document(BUSINESS_ID)
        } returns catalogReference

        every { catalogReference.get() } returns documentFuture
        every { documentFuture.get() } returns documentSnapshot
        every { documentSnapshot.exists() } returns true
        every {
            documentSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns existingServices

        every { catalogReference.set(capture(setFields)) } returns writeFuture
        every { catalogReference.update(capture(updateFields)) } returns writeFuture
        every { writeFuture.get() } returns mockk()
    }

    @Test
    fun shouldCreateCatalogDocumentWithServices() {
        // Act
        repository.createServiceCatalog(BUSINESS_ID, listOf(newService))

        // Assert
        assertEquals(
            BUSINESS_ID,
            setFields.captured[FirestoreConstants.Fields.ServiceCatalog.BUSINESS_ID]
        )
        assertEquals(
            listOf(newServiceMap),
            setFields.captured[FirestoreConstants.Fields.ServiceCatalog.SERVICES]
        )
        assertTrue(
            setFields.captured[FirestoreConstants.Fields.ServiceCatalog.CREATED_AT] is FieldValue
        )
        assertTrue(
            setFields.captured[FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT] is FieldValue
        )
        verify(exactly = 0) {
            catalogReference.update(any<Map<String, Any>>())
        }
    }

    @Test
    fun shouldUpdateCatalogServicesAndTimestamp() {
        // Act
        repository.updateServiceCatalog(BUSINESS_ID, listOf(newService))

        // Assert
        assertEquals(
            listOf(newServiceMap),
            updateFields.captured[FirestoreConstants.Fields.ServiceCatalog.SERVICES]
        )
        assertTrue(
            updateFields.captured[FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT] is FieldValue
        )
        verify(exactly = 0) {
            catalogReference.set(any())
        }
    }

    @Test
    fun shouldReturnNullWhenCatalogDoesNotExist() {
        // Arrange
        every { documentSnapshot.exists() } returns false

        // Act
        val services = repository.findByBusinessId(BUSINESS_ID)

        // Assert
        assertNull(services)
    }

    @Test
    fun shouldReturnServicesFromCatalog() {
        // Act
        val services = repository.findByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(
            listOf(
                ServiceItem(id = "service-1", name = "Haircut", price = 13),
                ServiceItem(id = "service-2", name = "Beard", price = 8)
            ),
            services
        )
    }

    @Test
    fun shouldReturnEmptyListWhenCatalogHasNoServicesField() {
        // Arrange
        every {
            documentSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns null

        // Act
        val services = repository.findByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(emptyList(), services)
    }

    private companion object {
        const val BUSINESS_ID = "business-123"

        val newService = ServiceItem(
            id = "service-new",
            name = "Shave",
            color = "green",
            durationMinutes = 30,
            price = 13
        )

        val newServiceMap = mapOf<String, Any>(
            "id" to "service-new",
            "name" to "Shave",
            "color" to "green",
            "durationMinutes" to 30,
            "price" to 13
        )

        val existingServices = listOf(
            mapOf<String, Any>(
                "id" to "service-1",
                "name" to "Haircut",
                "price" to 13
            ),
            mapOf<String, Any>(
                "id" to "service-2",
                "name" to "Beard",
                "price" to 8
            )
        )
    }
}
