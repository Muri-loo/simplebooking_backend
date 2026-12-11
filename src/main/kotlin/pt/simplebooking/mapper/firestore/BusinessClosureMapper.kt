package pt.simplebooking.mapper.firestore

import com.google.cloud.Timestamp
import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.BusinessClosure
import java.time.Instant
import java.time.LocalDate

object BusinessClosureMapper {

    fun fromMap(id: String?, map: Map<String, Any>): BusinessClosure =
        BusinessClosure(
            id = id,
            businessId = map.string(Firestore.Fields.BusinessClosure.BUSINESS_ID),
            name = map.string(Firestore.Fields.BusinessClosure.NAME),
            startDate = map.date(Firestore.Fields.BusinessClosure.START_DATE),
            endDate = map.date(Firestore.Fields.BusinessClosure.END_DATE),
            deletedAt = map.instant(Firestore.Fields.BusinessClosure.DELETED_AT)
        )

    fun toMap(closure: BusinessClosure): Map<String, Any> = buildMap {
        closure.businessId?.let {
            put(Firestore.Fields.BusinessClosure.BUSINESS_ID, it)
        }
        closure.name?.let {
            put(Firestore.Fields.BusinessClosure.NAME, it)
        }
        closure.startDate?.let {
            put(Firestore.Fields.BusinessClosure.START_DATE, it.toString())
        }
        closure.endDate?.let {
            put(Firestore.Fields.BusinessClosure.END_DATE, it.toString())
        }
    }

    private fun Map<String, Any>.string(key: String): String? = this[key] as? String

    private fun Map<String, Any>.date(key: String): LocalDate? =
        (this[key] as? String)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    private fun Map<String, Any>.instant(key: String): Instant? =
        (this[key] as? Timestamp)?.let {
            Instant.ofEpochSecond(it.seconds, it.nanos.toLong())
        }
}
