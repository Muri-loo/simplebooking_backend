package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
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

    fun create(booking: Booking): String {
        val businessId = requireNotNull(booking.businessId) {
            "businessId is required to create a booking"
        }
        val resourceId = requireNotNull(booking.resourceId) {
            "resourceId is required to create a booking"
        }

        val documentReference = collection.document()

        firestore.runTransaction { transaction ->
            transaction.set(documentReference, BookingMapper.toMap(booking))
            bookingLockRepository.touchBusinessLock(transaction, businessId)
            bookingLockRepository.touchResourceLock(transaction, resourceId)
        }.get()

        return documentReference.id
    }

    fun findConflictingBooking(
        resourceId: String,
        startAt: Instant,
        endAt: Instant,
    ): Booking? {
        val query = collection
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

        return query.get().get()
            .documents
            .map { BookingMapper.fromMap(id = it.id, map = it.data) }
            .firstOrNull { it.overlaps(startAt, endAt) }
    }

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
