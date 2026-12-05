package pt.simplebooking.mapper.firestore

import com.google.cloud.Timestamp
import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.BookingOrigin
import java.time.Instant

object BookingMapper {

    fun fromMap(id: String?, map: Map<String, Any>): Booking = Booking(
        id = id,
        businessId = map.string(Firestore.Fields.Booking.BUSINESS_ID),
        resourceId = map.string(Firestore.Fields.Booking.RESOURCE_ID),
        resourceEmail = map.string(Firestore.Fields.Booking.RESOURCE_EMAIL),
        serviceId = map.string(Firestore.Fields.Booking.SERVICE_ID),
        recurringSeriesId = map.string(Firestore.Fields.Booking.RECURRING_SERIES_ID),
        serviceName = map.string(Firestore.Fields.Booking.SERVICE_NAME),
        customerName = map.string(Firestore.Fields.Booking.CUSTOMER_NAME),
        customerEmail = map.string(Firestore.Fields.Booking.CUSTOMER_EMAIL),
        customerPhone = map.string(Firestore.Fields.Booking.CUSTOMER_PHONE),
        origin = map.string(Firestore.Fields.Booking.ORIGIN)?.let { value ->
            BookingOrigin.entries.firstOrNull { it.value.equals(value, ignoreCase = true) }
        },
        startAt = map.instant(Firestore.Fields.Booking.START_AT),
        durationMinutes = (map[Firestore.Fields.Booking.DURATION_MINUTES] as? Number)?.toInt(),
        listPrice = map[Firestore.Fields.Booking.LIST_PRICE] as? Number,
        discount = map[Firestore.Fields.Booking.DISCOUNT] as? Number,
        createdAt = map.instant(Firestore.Fields.Booking.CREATED_AT),
        updatedAt = map.instant(Firestore.Fields.Booking.UPDATED_AT),
        deletedAt = map.instant(Firestore.Fields.Booking.DELETED_AT)
    )

    fun toMap(booking: Booking): Map<String, Any> = buildMap {
        putIfPresent(Firestore.Fields.Booking.BUSINESS_ID, booking.businessId)
        putIfPresent(Firestore.Fields.Booking.RESOURCE_ID, booking.resourceId)
        putIfPresent(Firestore.Fields.Booking.RESOURCE_EMAIL, booking.resourceEmail)
        putIfPresent(Firestore.Fields.Booking.SERVICE_ID, booking.serviceId)
        putIfPresent(Firestore.Fields.Booking.RECURRING_SERIES_ID, booking.recurringSeriesId)
        putIfPresent(Firestore.Fields.Booking.SERVICE_NAME, booking.serviceName)
        putIfPresent(Firestore.Fields.Booking.CUSTOMER_NAME, booking.customerName)
        putIfPresent(Firestore.Fields.Booking.CUSTOMER_EMAIL, booking.customerEmail)
        putIfPresent(Firestore.Fields.Booking.CUSTOMER_PHONE, booking.customerPhone)
        putIfPresent(Firestore.Fields.Booking.ORIGIN, booking.origin?.value)
        putIfPresent(Firestore.Fields.Booking.START_AT, booking.startAt?.toTimestamp())
        putIfPresent(Firestore.Fields.Booking.DURATION_MINUTES, booking.durationMinutes)
        putIfPresent(Firestore.Fields.Booking.LIST_PRICE, booking.listPrice)
        putIfPresent(Firestore.Fields.Booking.DISCOUNT, booking.discount)
        putIfPresent(Firestore.Fields.Booking.CREATED_AT, booking.createdAt?.toTimestamp())
        putIfPresent(Firestore.Fields.Booking.UPDATED_AT, booking.updatedAt?.toTimestamp())
        putIfPresent(Firestore.Fields.Booking.DELETED_AT, booking.deletedAt?.toTimestamp())
    }

    private fun MutableMap<String, Any>.putIfPresent(key: String, value: Any?) {
        if (value != null) put(key, value)
    }

    private fun Map<String, Any>.string(key: String): String? = this[key] as? String

    private fun Map<String, Any>.instant(key: String): Instant? =
        (this[key] as? Timestamp)?.let {
            Instant.ofEpochSecond(it.seconds, it.nanos.toLong())
        }

    private fun Instant.toTimestamp(): Timestamp =
        Timestamp.ofTimeSecondsAndNanos(epochSecond, nano)
}
