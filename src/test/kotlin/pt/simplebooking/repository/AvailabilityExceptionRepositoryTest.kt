package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.cloud.Timestamp
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.QueryDocumentSnapshot
import com.google.cloud.firestore.QuerySnapshot
import com.google.cloud.firestore.WriteResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AvailabilityExceptionRepositoryTest {

    private lateinit var repository: AvailabilityExceptionRepository

    private val mockFirestore = mockk<Firestore>()
    private val exceptionsCollection = mockk<CollectionReference>()
    private val exceptionsQuery = mockk<Query>()
    private val queryFuture = mockk<ApiFuture<QuerySnapshot>>()
    private val querySnapshot = mockk<QuerySnapshot>()
    private val earlierDocument = mockk<QueryDocumentSnapshot>()
    private val laterDocument = mockk<QueryDocumentSnapshot>()
    private val deletedDocument = mockk<QueryDocumentSnapshot>()
    private val exceptionReference = mockk<DocumentReference>()
    private val documentFuture = mockk<ApiFuture<DocumentSnapshot>>()
    private val documentSnapshot = mockk<DocumentSnapshot>()
    private val deleteFuture = mockk<ApiFuture<WriteResult>>()

    @BeforeEach
    fun setup() {
        repository = AvailabilityExceptionRepository(mockFirestore)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.AVAILABILITY_EXCEPTIONS)
        } returns exceptionsCollection

        every {
            exceptionsCollection.whereEqualTo(
                FirestoreConstants.Fields.AvailabilityException.BUSINESS_ID,
                BUSINESS_ID
            )
        } returns exceptionsQuery

        every { exceptionsQuery.get() } returns queryFuture
        every { queryFuture.get() } returns querySnapshot

        every { exceptionsCollection.document(EXCEPTION_ID) } returns exceptionReference
        every { exceptionReference.get() } returns documentFuture
        every { documentFuture.get() } returns documentSnapshot
    }

    @Test
    fun shouldReturnNonDeletedExceptionsOrderedByStartAt() {
        every { querySnapshot.documents } returns listOf(
            laterDocument,
            deletedDocument,
            earlierDocument
        )
        every { earlierDocument.id } returns EARLIER_ID
        every { earlierDocument.data } returns exceptionDocument(
            startAt = "2026-12-24T09:00:00Z",
            endAt = "2026-12-24T12:00:00Z"
        )
        every { laterDocument.id } returns LATER_ID
        every { laterDocument.data } returns exceptionDocument(
            startAt = "2026-12-25T09:00:00Z",
            endAt = "2026-12-25T12:00:00Z"
        )
        every { deletedDocument.id } returns DELETED_ID
        every { deletedDocument.data } returns exceptionDocument(
            startAt = "2026-12-23T09:00:00Z",
            endAt = "2026-12-23T12:00:00Z",
            deletedAt = Timestamp.ofTimeSecondsAndNanos(DELETED_AT_EPOCH_SECONDS, 0)
        )

        val exceptions = repository.findByBusinessId(BUSINESS_ID)

        assertEquals(listOf(EARLIER_ID, LATER_ID), exceptions.map { it.id })
        assertEquals(
            Instant.parse("2026-12-24T09:00:00Z"),
            exceptions.first().startAt
        )
        verify(exactly = 1) {
            exceptionsCollection.whereEqualTo(
                FirestoreConstants.Fields.AvailabilityException.BUSINESS_ID,
                BUSINESS_ID
            )
        }
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoExceptions() {
        every { querySnapshot.documents } returns emptyList()

        assertEquals(emptyList(), repository.findByBusinessId(BUSINESS_ID))
    }

    @Test
    fun shouldReturnExceptionById() {
        every { documentSnapshot.exists() } returns true
        every { documentSnapshot.id } returns EXCEPTION_ID
        every { documentSnapshot.data } returns exceptionDocument(
            startAt = "2026-12-24T09:00:00Z",
            endAt = "2026-12-24T12:00:00Z"
        )

        val exception = repository.findById(EXCEPTION_ID)

        assertEquals(EXCEPTION_ID, exception?.id)
        assertEquals(BUSINESS_ID, exception?.businessId)
        assertEquals(RESOURCE_ID, exception?.resourceId)
        assertEquals(Instant.parse("2026-12-24T09:00:00Z"), exception?.startAt)
        assertEquals(Instant.parse("2026-12-24T12:00:00Z"), exception?.endAt)
    }

    @Test
    fun shouldReturnNullWhenExceptionDoesNotExist() {
        every { documentSnapshot.exists() } returns false

        assertNull(repository.findById(EXCEPTION_ID))
    }

    @Test
    fun shouldDeleteException() {
        every { exceptionReference.delete() } returns deleteFuture
        every { deleteFuture.get() } returns mockk()

        repository.delete(EXCEPTION_ID)

        verify(exactly = 1) { exceptionReference.delete() }
    }

    private fun exceptionDocument(
        startAt: String,
        endAt: String,
        deletedAt: Timestamp? = null
    ): Map<String, Any> = buildMap {
        put(FirestoreConstants.Fields.AvailabilityException.BUSINESS_ID, BUSINESS_ID)
        put(FirestoreConstants.Fields.AvailabilityException.RESOURCE_ID, RESOURCE_ID)
        put(
            FirestoreConstants.Fields.AvailabilityException.START_AT,
            timestamp(startAt)
        )
        put(
            FirestoreConstants.Fields.AvailabilityException.END_AT,
            timestamp(endAt)
        )
        put(FirestoreConstants.Fields.AvailabilityException.REASON, "Holiday")
        deletedAt?.let {
            put(FirestoreConstants.Fields.AvailabilityException.DELETED_AT, it)
        }
    }

    private fun timestamp(instant: String): Timestamp {
        val value = Instant.parse(instant)
        return Timestamp.ofTimeSecondsAndNanos(value.epochSecond, value.nano)
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val EXCEPTION_ID = "exception-1"
        const val EARLIER_ID = "exception-earlier"
        const val LATER_ID = "exception-later"
        const val DELETED_ID = "exception-deleted"
        const val DELETED_AT_EPOCH_SECONDS = 1_766_000_000L
    }
}
