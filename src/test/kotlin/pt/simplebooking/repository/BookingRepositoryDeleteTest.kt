package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.WriteResult
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BookingMapper
import pt.simplebooking.models.bo.Booking
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BookingRepositoryDeleteTest {

    private lateinit var repository: BookingRepository

    private val mockFirestore = mockk<Firestore>()
    private val bookingLockRepository = mockk<BookingLockRepository>()
    private val bookingsCollection = mockk<CollectionReference>()
    private val bookingReference = mockk<DocumentReference>()
    private val bookingFuture = mockk<ApiFuture<DocumentSnapshot>>()
    private val bookingSnapshot = mockk<DocumentSnapshot>()
    private val deleteFuture = mockk<ApiFuture<WriteResult>>()
    private val deleteResult = mockk<WriteResult>()

    @BeforeEach
    fun setup() {
        repository = BookingRepository(mockFirestore, bookingLockRepository)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.BOOKINGS)
        } returns bookingsCollection
        every { bookingsCollection.document(BOOKING_ID) } returns bookingReference

        every { bookingReference.get() } returns bookingFuture
        every { bookingFuture.get() } returns bookingSnapshot
        every { bookingSnapshot.exists() } returns true
        every { bookingSnapshot.id } returns BOOKING_ID
        every { bookingSnapshot.data } returns BookingMapper.toMap(booking())

        every { bookingReference.delete() } returns deleteFuture
        every { deleteFuture.get() } returns deleteResult
    }

    @Test
    fun shouldDeleteBookingDocument() {
        repository.delete(BOOKING_ID)

        verify(exactly = 1) { bookingReference.delete() }
    }

    @Test
    fun shouldReturnBookingWhenItExists() {
        val booking = repository.findById(BOOKING_ID)

        assertEquals(BOOKING_ID, booking?.id)
        assertEquals(BUSINESS_ID, booking?.businessId)
        assertEquals(RESOURCE_ID, booking?.resourceId)
    }

    @Test
    fun shouldReturnNullWhenBookingDoesNotExist() {
        every { bookingSnapshot.exists() } returns false

        assertNull(repository.findById(BOOKING_ID))
    }

    private fun booking() = Booking(
        id = BOOKING_ID,
        businessId = BUSINESS_ID,
        resourceId = RESOURCE_ID,
        startAt = START_AT,
        durationMinutes = 30
    )

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val BOOKING_ID = "booking-1"

        val START_AT: Instant = Instant.parse("2027-01-01T10:00:00Z")
    }
}
