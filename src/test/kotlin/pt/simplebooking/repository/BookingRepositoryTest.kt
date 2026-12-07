package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import com.google.cloud.firestore.QueryDocumentSnapshot
import com.google.cloud.firestore.QuerySnapshot
import com.google.cloud.firestore.Transaction
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BookingMapper
import pt.simplebooking.models.bo.Booking
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BookingRepositoryTest {

    private lateinit var repository: BookingRepository

    private val mockFirestore = mockk<Firestore>()
    private val bookingLockRepository = mockk<BookingLockRepository>()
    private val bookingsCollection = mockk<CollectionReference>()
    private val bookingReference = mockk<DocumentReference>()
    private val conflictQuery = mockk<Query>()
    private val queryFuture = mockk<ApiFuture<QuerySnapshot>>()
    private val querySnapshot = mockk<QuerySnapshot>()
    private val transaction = mockk<Transaction>()
    private val transactionResultFuture = mockk<ApiFuture<CreateBookingResult>>()
    private val transactionResult = slot<CreateBookingResult>()
    private val storedBooking = slot<Map<String, Any>>()

    @BeforeEach
    fun setup() {
        repository = BookingRepository(mockFirestore, bookingLockRepository)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.BOOKINGS)
        } returns bookingsCollection
        every { bookingsCollection.document() } returns bookingReference
        every { bookingReference.id } returns BOOKING_ID

        every {
            bookingsCollection.whereEqualTo(
                FirestoreConstants.Fields.Booking.RESOURCE_ID,
                RESOURCE_ID
            )
        } returns conflictQuery
        every {
            conflictQuery.whereGreaterThanOrEqualTo(
                FirestoreConstants.Fields.Booking.START_AT,
                any()
            )
        } returns conflictQuery
        every {
            conflictQuery.whereLessThan(
                FirestoreConstants.Fields.Booking.START_AT,
                any()
            )
        } returns conflictQuery
        every { conflictQuery.get() } returns queryFuture

        every { transaction.get(conflictQuery) } returns queryFuture
        every { queryFuture.get() } returns querySnapshot
        every { querySnapshot.documents } returns emptyList()

        every { transaction.set(bookingReference, capture(storedBooking)) } returns transaction
        every { bookingLockRepository.readResourceLock(transaction, RESOURCE_ID) } just runs
        every { bookingLockRepository.touchBusinessLock(transaction, BUSINESS_ID) } just runs
        every { bookingLockRepository.touchResourceLock(transaction, RESOURCE_ID) } just runs

        every { transactionResultFuture.get() } answers { transactionResult.captured }
        every { mockFirestore.runTransaction<CreateBookingResult>(any()) } answers {
            transactionResult.captured = firstArg<
                Transaction.Function<CreateBookingResult>
                >().updateCallback(transaction)
            transactionResultFuture
        }
    }

    @Test
    fun shouldCreateBookingWhenSlotIsFree() {
        val result = repository.create(booking())

        assertIs<CreateBookingResult.Created>(result)
        assertEquals(BOOKING_ID, result.bookingId)
        assertEquals(RESOURCE_ID, storedBooking.captured[RESOURCE_ID_FIELD])
        assertEquals(RESOURCE_EMAIL, storedBooking.captured[RESOURCE_EMAIL_FIELD])

        verifyOrder {
            bookingLockRepository.readResourceLock(transaction, RESOURCE_ID)
            transaction.get(conflictQuery)
        }
        verify(exactly = 1) { bookingLockRepository.touchResourceLock(transaction, RESOURCE_ID) }
        verify(exactly = 1) { bookingLockRepository.touchBusinessLock(transaction, BUSINESS_ID) }
    }

    @Test
    fun shouldReturnConflictWithoutWritingWhenSlotIsTaken() {
        every { querySnapshot.documents } returns listOf(
            conflictingDocument(
                Booking(
                    id = CONFLICTING_BOOKING_ID,
                    resourceId = RESOURCE_ID,
                    startAt = START_AT,
                    durationMinutes = 30
                )
            )
        )

        val result = repository.create(booking())

        assertIs<CreateBookingResult.Conflict>(result)
        assertEquals(START_AT, result.conflictingStartAt)
        verify(exactly = 0) { transaction.set(any(), any()) }
        verify(exactly = 0) { bookingLockRepository.touchResourceLock(any(), any()) }
        verify(exactly = 0) { bookingLockRepository.touchBusinessLock(any(), any()) }
    }

    @Test
    fun shouldIgnoreDeletedBookingsWhenCheckingForConflicts() {
        every { querySnapshot.documents } returns listOf(
            conflictingDocument(
                Booking(
                    id = "deleted-booking",
                    resourceId = RESOURCE_ID,
                    startAt = START_AT,
                    durationMinutes = 30,
                    deletedAt = START_AT
                )
            )
        )

        val result = repository.create(booking())

        assertIs<CreateBookingResult.Created>(result)
    }

    @Test
    fun shouldFindOverlappingBookingsAndIgnoreDeletedBookings() {
        every { querySnapshot.documents } returns listOf(
            conflictingDocument(
                Booking(
                    id = CONFLICTING_BOOKING_ID,
                    resourceId = RESOURCE_ID,
                    startAt = START_AT,
                    durationMinutes = 30
                )
            ),
            conflictingDocument(
                Booking(
                    id = "deleted-booking",
                    resourceId = RESOURCE_ID,
                    startAt = START_AT,
                    durationMinutes = 30,
                    deletedAt = START_AT
                )
            )
        )

        val bookings = repository.findOverlappingBookings(
            resourceId = RESOURCE_ID,
            startAt = START_AT.minusSeconds(60),
            endAt = START_AT.plusSeconds(60 * 60)
        )

        assertEquals(1, bookings.size)
        assertEquals(CONFLICTING_BOOKING_ID, bookings.single().id)
    }

    private fun conflictingDocument(booking: Booking): QueryDocumentSnapshot {
        val document = mockk<QueryDocumentSnapshot>()
        every { document.id } returns requireNotNull(booking.id)
        every { document.data } returns BookingMapper.toMap(booking)
        return document
    }

    private fun booking() = Booking(
        businessId = BUSINESS_ID,
        resourceId = RESOURCE_ID,
        resourceEmail = RESOURCE_EMAIL,
        serviceId = "service-1",
        startAt = START_AT,
        durationMinutes = 30
    )

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val RESOURCE_EMAIL = "professional@example.com"
        const val BOOKING_ID = "booking-1"
        const val CONFLICTING_BOOKING_ID = "booking-0"
        const val RESOURCE_ID_FIELD = FirestoreConstants.Fields.Booking.RESOURCE_ID
        const val RESOURCE_EMAIL_FIELD = FirestoreConstants.Fields.Booking.RESOURCE_EMAIL

        val START_AT: Instant = Instant.parse("2027-01-01T10:00:00Z")
    }
}
