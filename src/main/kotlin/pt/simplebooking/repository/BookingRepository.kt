package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Query
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BookingMapper
import pt.simplebooking.models.bo.Booking
import java.time.Instant
import java.util.Date

@Repository
class BookingRepository(
    private val firestore: Firestore,
    private val bookingLockRepository: BookingLockRepository,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BOOKINGS)
    }


    fun create(booking: Booking): CreateBookingResult {
        val businessId = requireNotNull(booking.businessId) {
            "businessId is required to create a booking"
        }
        val resourceId = requireNotNull(booking.resourceId) {
            "resourceId is required to create a booking"
        }
        val startAt = requireNotNull(booking.startAt) {
            "startAt is required to create a booking"
        }
        val endAt = requireNotNull(booking.endAt) {
            "endAt is required to create a booking"
        }

        val documentReference = collection.document()

        return firestore.runTransaction<CreateBookingResult> { transaction ->
            // Reading the lock makes concurrent creates for this resource
            // contend on the same document, so Firestore retries the loser
            // and the conflict check below runs against the latest state.
            bookingLockRepository.readResourceLock(transaction, resourceId)

            val conflict = transaction.get(overlappingBookingsQuery(resourceId, startAt, endAt))
                .get()
                .documents
                .map { BookingMapper.fromMap(id = it.id, map = it.data) }
                .firstOrNull { it.overlaps(startAt, endAt) }

            if (conflict != null) {
                return@runTransaction CreateBookingResult.Conflict(conflict.startAt)
            }

            transaction.set(documentReference, BookingMapper.toMap(booking))
            bookingLockRepository.touchBusinessLock(transaction, businessId)
            bookingLockRepository.touchResourceLock(transaction, resourceId)

            CreateBookingResult.Created(documentReference.id)
        }.get()
    }

    fun overlappingBookingsQuery(
        resourceId: String,
        startAt: Instant,
        endAt: Instant,
    ): Query = collection
        .whereEqualTo(
            FirestoreConstants.Fields.Booking.RESOURCE_ID,
            resourceId
        )
        .whereGreaterThanOrEqualTo(
            FirestoreConstants.Fields.Booking.START_AT,
            Date.from(startAt.minus(FirestoreConstants.Limits.MAX_BOOKING_DURATION))
        )
        .whereLessThan(
            FirestoreConstants.Fields.Booking.START_AT,
            Date.from(endAt)
        )

    fun findById(bookingId: String): Booking? =
        collection.document(bookingId)
            .get()
            .get()
            .takeIf { it.exists() }
            ?.let { BookingMapper.fromMap(id = it.id, map = it.data ?: emptyMap()) }

    fun delete(bookingId: String) {
        collection.document(bookingId).delete().get()
    }

    fun findOverlappingBookings(
        resourceId: String,
        startAt: Instant,
        endAt: Instant,
    ): List<Booking> =
        overlappingBookingsQuery(resourceId, startAt, endAt)
            .get()
            .get()
            .documents
            .map { BookingMapper.fromMap(id = it.id, map = it.data) }
            .filter { it.overlaps(startAt, endAt) }

    private fun Booking.overlaps(startAt: Instant, endAt: Instant): Boolean {
        val bookingStart = this.startAt
        val bookingEnd = this.endAt

        return deletedAt == null &&
                bookingStart != null &&
                bookingEnd != null &&
                bookingStart.isBefore(endAt) &&
                bookingEnd.isAfter(startAt)
    }
}

sealed interface CreateBookingResult {
    data class Created(val bookingId: String) : CreateBookingResult
    data class Conflict(val conflictingStartAt: Instant?) : CreateBookingResult
}
