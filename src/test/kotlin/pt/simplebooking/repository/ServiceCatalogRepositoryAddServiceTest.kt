package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.api.core.ApiFutures
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.models.bo.ServiceItem
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ServiceCatalogRepositoryAddServiceTest {

    private lateinit var repository: ServiceCatalogRepository

    private val mockFirestore = mockk<Firestore>()
    private val catalogCollection = mockk<CollectionReference>()
    private val catalogReference = mockk<DocumentReference>()
    private val catalogFuture = mockk<ApiFuture<DocumentSnapshot>>()
    private val catalogSnapshot = mockk<DocumentSnapshot>()
    private val transaction = mockk<Transaction>()
    private val setFields = slot<Map<String, Any>>()
    private val updateFields = slot<Map<String, Any>>()

    @BeforeEach
    fun setup() {
        repository = ServiceCatalogRepository(mockFirestore)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.SERVICE_CATALOGS)
        } returns catalogCollection

        every { catalogCollection.document(BUSINESS_ID) } returns catalogReference
        every { catalogReference.get() } returns catalogFuture
        every { catalogFuture.get() } returns catalogSnapshot

        every { transaction.get(catalogReference) } returns catalogFuture
        every {
            transaction.set(catalogReference, capture(setFields))
        } returns transaction
        every {
            transaction.update(catalogReference, capture(updateFields))
        } returns transaction

        every { mockFirestore.runTransaction<Unit>(any()) } answers {
            firstArg<Transaction.Function<Unit>>().updateCallback(transaction)
            ApiFutures.immediateFuture(Unit)
        }

        every { catalogSnapshot.exists() } returns true
        every {
            catalogSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns existingServices
    }

    @Test
    fun shouldAppendServiceToCurrentCatalogInsideTransaction() {
        // Act
        repository.addService(BUSINESS_ID, newService)

        // Assert
        assertEquals(
            existingServices + newServiceMap,
            updateFields.captured[FirestoreConstants.Fields.ServiceCatalog.SERVICES]
        )
        assertTrue(
            updateFields.captured[FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT] is FieldValue
        )
        verify(exactly = 0) {
            transaction.set(any(), any<Map<String, Any>>())
        }
    }

    @Test
    fun shouldCreateCatalogWithServiceWhenDocumentDoesNotExist() {
        // Arrange
        every { catalogSnapshot.exists() } returns false

        // Act
        repository.addService(BUSINESS_ID, newService)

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
            transaction.update(any(), any<Map<String, Any>>())
        }
    }

    @Test
    fun shouldAppendServiceWhenCatalogHasNoServicesField() {
        // Arrange
        every {
            catalogSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns null

        // Act
        repository.addService(BUSINESS_ID, newService)

        // Assert
        assertEquals(
            listOf(newServiceMap),
            updateFields.captured[FirestoreConstants.Fields.ServiceCatalog.SERVICES]
        )
    }

    @Test
    fun shouldReturnInvalidCatalogWhenServicesAreNotAList() {
        // Arrange
        every {
            catalogSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns "not-a-list"

        // Act & Assert
        assertFailsWith<IllegalArgumentException> {
            repository.addService(BUSINESS_ID, newService)
        }
        verify(exactly = 0) {
            transaction.update(any(), any<Map<String, Any>>())
        }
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
