package pt.simplebooking.mapper.firestore

import com.google.cloud.Timestamp
import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.BusinessShop
import java.time.Instant

object BusinessShopMapper {

    fun fromMap(id: String, map: Map<String, Any>): BusinessShop =
        BusinessShop(
            id = id,
            name = map.string(Firestore.Fields.BusinessShop.NAME),
            slug = map.string(Firestore.Fields.BusinessShop.SLUG),
            imageUrl = map.string(Firestore.Fields.BusinessShop.IMAGE_URL),
            zipCode = map.string(Firestore.Fields.BusinessShop.ZIP_CODE),
            address = map.string(Firestore.Fields.BusinessShop.ADDRESS),
            locality = map.string(Firestore.Fields.BusinessShop.LOCALITY),
            floor = map.string(Firestore.Fields.BusinessShop.FLOOR),
            closedDays = map.closedDays(Firestore.Fields.BusinessShop.CLOSED_DAYS),
            isPremium = map.boolean(Firestore.Fields.BusinessShop.IS_PREMIUM),
            deletedAt = map.instant(Firestore.Fields.BusinessShop.DELETED_AT)
        )

    private fun Map<String, Any>.string(key: String): String? =
        this[key] as? String

    private fun Map<String, Any>.closedDays(key: String): List<Int> =
        (this[key] as? List<*>)
            .orEmpty()
            .mapNotNull { (it as? Number)?.toInt() }

    private fun Map<String, Any>.boolean(key: String): Boolean =
        this[key] as? Boolean ?: false

    private fun Map<String, Any>.instant(key: String): Instant? =
        (this[key] as? Timestamp)?.let {
            Instant.ofEpochSecond(it.seconds, it.nanos.toLong())
        }
}
