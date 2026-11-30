package pt.simplebooking.mapper.firestore

import com.google.cloud.Timestamp
import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.BusinessShop
import java.time.Instant

object BusinessShopMapper {

    fun fromMap(id: String?, map: Map<String, Any>): BusinessShop =
        BusinessShop(
            id = id,
            closedDays = map.closedDays(Firestore.Fields.BusinessShop.CLOSED_DAYS),
            deletedAt = map.instant(Firestore.Fields.BusinessShop.DELETED_AT)
        )

    private fun Map<String, Any>.closedDays(key: String): List<Int> =
        (this[key] as? List<*>)
            .orEmpty()
            .mapNotNull { (it as? Number)?.toInt() }

    private fun Map<String, Any>.instant(key: String): Instant? =
        (this[key] as? Timestamp)?.let {
            Instant.ofEpochSecond(it.seconds, it.nanos.toLong())
        }
}
