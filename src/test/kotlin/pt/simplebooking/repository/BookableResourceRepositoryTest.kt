package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.cloud.Timestamp
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.QueryDocumentSnapshot
import com.google.cloud.firestore.QuerySnapshot
import com.google.cloud.firestore.WriteResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.BookableResourceEditableField
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.bo.WeeklySchedule
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BookableResourceRepositoryTest {

    private lateinit var repository: BookableResourceRepository

    private val mockFirestore = mockk<Firestore>()
    private val resourceCollection = mockk<CollectionReference>()
    private val resourceQuery = mockk<Query>()
    private val resourceFuture = mockk<ApiFuture<QuerySnapshot>>()
    private val resourceSnapshot = mockk<QuerySnapshot>()
    private val resourceDocument = mockk<QueryDocumentSnapshot>()
    private val businessQuery = mockk<Query>()
    private val businessFuture = mockk<ApiFuture<QuerySnapshot>>()
    private val businessSnapshot = mockk<QuerySnapshot>()
    private val resourceReference = mockk<DocumentReference>()
    private val writeFuture = mockk<ApiFuture<WriteResult>>()
    private val updateFields = slot<Map<String, Any>>()

    @BeforeEach
    fun setup() {
        repository = BookableResourceRepository(mockFirestore)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.BOOKABLE_RESOURCES)
        } returns resourceCollection

        every {
            resourceCollection.whereEqualTo(
                FirestoreConstants.Fields.BookableResource.UID,
                USER_ID
            )
        } returns resourceQuery

        every { resourceQuery.limit(1) } returns resourceQuery
        every { resourceQuery.get() } returns resourceFuture
        every { resourceFuture.get() } returns resourceSnapshot

        every {
            resourceCollection.whereEqualTo(
                FirestoreConstants.Fields.BookableResource.BUSINESS_ID,
                BUSINESS_ID
            )
        } returns businessQuery

        every {
            businessQuery.whereEqualTo(
                FirestoreConstants.Fields.BookableResource.ACTIVE,
                true
            )
        } returns businessQuery

        every {
            businessQuery.orderBy(FirestoreConstants.Fields.BookableResource.NAME)
        } returns businessQuery

        every { businessQuery.get() } returns businessFuture
        every { businessFuture.get() } returns businessSnapshot
    }

    @Test
    fun shouldMapTheStoredDocumentIntoABookableResource() {
        // Arrange
        every { resourceSnapshot.documents } returns listOf(resourceDocument)
        every { resourceDocument.id } returns RESOURCE_ID
        every { resourceDocument.data } returns storedDocument

        // Act
        val resource = repository.findByUid(USER_ID)

        // Assert
        assertEquals(expectedResource, resource)
    }

    @Test
    fun shouldReturnNullWhenNoResourceMatches() {
        every { resourceSnapshot.documents } returns emptyList()

        assertNull(repository.findByUid(USER_ID))
    }

    @Test
    fun shouldMapActiveResourcesForBusiness() {
        every { businessSnapshot.documents } returns listOf(resourceDocument)
        every { resourceDocument.id } returns RESOURCE_ID
        every { resourceDocument.data } returns storedDocument

        val resources = repository.findByBusinessId(BUSINESS_ID)

        assertEquals(listOf(expectedResource), resources)
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoResources() {
        every { businessSnapshot.documents } returns emptyList()

        assertEquals(emptyList(), repository.findByBusinessId(BUSINESS_ID))
    }

    @Test
    fun shouldSaveEditableFieldsAndUpdateTimestamp() {
        every { resourceCollection.document(RESOURCE_ID) } returns resourceReference
        every {
            resourceReference.update(capture(updateFields))
        } returns writeFuture
        every { writeFuture.get() } returns mockk<WriteResult>()

        repository.save(
            expectedResource.copy(
                name = "Updated name",
                photoUrl = "gs://bucket/new-photo.jpg",
                schedule = WeeklySchedule(
                    monday = listOf(TimeSlot(start = "10:00", end = "18:00"))
                )
            )
        )

        assertEquals("Updated name", updateFields.captured["name"])
        assertEquals(
            "gs://bucket/new-photo.jpg",
            updateFields.captured["photoUrl"]
        )
        assertEquals(
            listOf(mapOf("start" to "10:00", "end" to "18:00")),
            updateFields.captured["monday"]
        )
        assertEquals(emptyList<Any>(), updateFields.captured["tuesday"])
        assertEquals(
            true,
            updateFields.captured["updatedAt"] is FieldValue
        )
        verify(exactly = 1) {
            resourceReference.update(any<Map<String, Any>>())
        }
    }

    @Test
    fun shouldSaveOnlyRequestedEditableFields() {
        every { resourceCollection.document(RESOURCE_ID) } returns resourceReference
        every {
            resourceReference.update(capture(updateFields))
        } returns writeFuture
        every { writeFuture.get() } returns mockk<WriteResult>()

        repository.save(
            expectedResource.copy(
                name = "Updated name",
                photoUrl = "gs://bucket/new-photo.jpg",
                schedule = WeeklySchedule(
                    monday = listOf(TimeSlot(start = "10:00", end = "18:00"))
                )
            ),
            setOf(BookableResourceEditableField.NAME)
        )

        assertEquals(setOf("name", "updatedAt"), updateFields.captured.keys)
        assertEquals("Updated name", updateFields.captured["name"])
    }

    @Test
    fun shouldRejectSavingResourceWithoutId() {
        kotlin.test.assertFailsWith<IllegalArgumentException> {
            repository.save(BookableResource(name = "Updated name"))
        }
    }

    private companion object {
        const val BUSINESS_ID = "9rUlQpKhQaPy4zOLTlir"
        const val USER_ID = "0GkfW3VcZiOkkTjBT40RTpTDCDk1"
        const val RESOURCE_ID = "resource-doc-1"
        const val CREATED_AT_MILLIS = 1_763_309_087_000L
        const val UPDATED_AT_MILLIS = 1_763_391_419_000L

        val storedDocument = mapOf<String, Any>(
            "uid" to USER_ID,
            "name" to "Rodrigo Camões Sintra",
            "emailResource" to "rodrigocamoessintra2@gmail.com",
            "active" to true,
            "businessId" to BUSINESS_ID,
            "photoUrl" to "gs://bucket/businesses/$BUSINESS_ID/photo.jpg",
            "createdAt" to Timestamp.ofTimeSecondsAndNanos(
                CREATED_AT_MILLIS / 1000,
                0
            ),
            "updatedAt" to Timestamp.ofTimeSecondsAndNanos(
                UPDATED_AT_MILLIS / 1000,
                0
            ),
            "monday" to listOf(mapOf("start" to "09:00", "end" to "20:00")),
            "tuesday" to emptyList<Any>(),
            "wednesday" to emptyList<Any>(),
            "thursday" to emptyList<Any>(),
            "friday" to emptyList<Any>(),
            "saturday" to emptyList<Any>(),
            "sunday" to emptyList<Any>()
        )

        val expectedResource = BookableResource(
            id = RESOURCE_ID,
            uid = USER_ID,
            name = "Rodrigo Camões Sintra",
            emailResource = "rodrigocamoessintra2@gmail.com",
            active = true,
            businessId = BUSINESS_ID,
            photoUrl = "gs://bucket/businesses/$BUSINESS_ID/photo.jpg",
            createdAt = Instant.ofEpochMilli(CREATED_AT_MILLIS),
            updatedAt = Instant.ofEpochMilli(UPDATED_AT_MILLIS),
            deletedAt = null,
            schedule = WeeklySchedule(
                monday = listOf(TimeSlot(start = "09:00", end = "20:00"))
            )
        )
    }
}
