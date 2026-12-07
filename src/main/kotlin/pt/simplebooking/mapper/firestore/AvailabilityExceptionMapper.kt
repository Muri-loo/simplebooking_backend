package pt.simplebooking.mapper.firestore

import com.google.cloud.Timestamp
import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.AvailabilityException
import java.time.Instant

object AvailabilityExceptionMapper {

    fun fromMap(id: String?, map: Map<String, Any>): AvailabilityException = AvailabilityException(
        id = id,
        businessId = map.string(Firestore.Fields.AvailabilityException.BUSINESS_ID),
        resourceId = map.string(Firestore.Fields.AvailabilityException.RESOURCE_ID),
        startAt = map.instant(Firestore.Fields.AvailabilityException.START_AT),
        endAt = map.instant(Firestore.Fields.AvailabilityException.END_AT),
        reason = map.string(Firestore.Fields.AvailabilityException.REASON),
        createdAt = map.instant(Firestore.Fields.AvailabilityException.CREATED_AT),
        updatedAt = map.instant(Firestore.Fields.AvailabilityException.UPDATED_AT),
        deletedAt = map.instant(Firestore.Fields.AvailabilityException.DELETED_AT)
    )

    private fun Map<String, Any>.string(key: String): String? = this[key] as? String

    private fun Map<String, Any>.instant(key: String): Instant? =
        (this[key] as? Timestamp)?.let {
            Instant.ofEpochSecond(it.seconds, it.nanos.toLong())
        }
}
