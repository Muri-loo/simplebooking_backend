package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.AvailabilityExceptionMapper
import pt.simplebooking.models.bo.AvailabilityException
import java.time.Instant
import java.util.Date

@Repository
class AvailabilityExceptionRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.AVAILABILITY_EXCEPTIONS)
    }

    fun findByBusinessId(businessId: String): List<AvailabilityException> =
        collection
            .whereEqualTo(
                FirestoreConstants.Fields.AvailabilityException.BUSINESS_ID,
                businessId
            )
            .get()
            .get()
            .documents
            .map { AvailabilityExceptionMapper.fromMap(id = it.id, map = it.data) }
            .filter { it.deletedAt == null }
            .sortedBy { it.startAt }

    fun findById(exceptionId: String): AvailabilityException? {
        val document = collection
            .document(exceptionId)
            .get()
            .get()

        if (!document.exists()) {
            return null
        }

        return AvailabilityExceptionMapper.fromMap(
            id = document.id,
            map = document.data.orEmpty()
        )
    }

    fun delete(exceptionId: String) {
        collection.document(exceptionId)
            .delete()
            .get()
    }

    /**
     * Bounded on both sides so the query never walks the resource's whole
     * exception history: an exception can only overlap the slot if it ends
     * after the slot starts and starts before the slot ends.
     */
    fun findOverlappingExceptions(
        resourceId: String,
        startAt: Instant,
        endAt: Instant,
    ): List<AvailabilityException> {
        val query = collection
            .whereEqualTo(
                FirestoreConstants.Fields.AvailabilityException.RESOURCE_ID,
                resourceId
            )
            .whereGreaterThan(
                FirestoreConstants.Fields.AvailabilityException.END_AT,
                Date.from(startAt)
            )
            .whereLessThan(
                FirestoreConstants.Fields.AvailabilityException.START_AT,
                Date.from(endAt)
            )
            .orderBy(FirestoreConstants.Fields.AvailabilityException.END_AT)
            .orderBy(FirestoreConstants.Fields.AvailabilityException.START_AT)

        return query.get().get()
            .documents
            .map { AvailabilityExceptionMapper.fromMap(id = it.id, map = it.data) }
            .filter { it.overlaps(startAt, endAt) }
    }
}
