package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Repository
import pt.simplebooking.config.CacheNames
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BusinessShopMapper
import pt.simplebooking.models.bo.BusinessShop

@Repository
class BusinessRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BUSINESS_SHOPS)
    }

    fun findById(businessId: String): BusinessShop? {
        val document = collection
            .document(businessId)
            .get()
            .get()

        if (!document.exists()) {
            return null
        }

        return BusinessShopMapper.fromMap(
            id = document.id,
            map = document.data.orEmpty()
        )
    }

    @Cacheable(value = [CacheNames.BUSINESS_BY_SLUG], key = "#slug")
    fun findBySlug(slug: String): BusinessShop? {
        val document = collection
            .whereEqualTo(FirestoreConstants.Fields.BusinessShop.SLUG, slug)
            .limit(1)
            .get()
            .get()
            .documents
            .firstOrNull()
            ?: return null

        return BusinessShopMapper.fromMap(
            id = document.id,
            map = document.data
        )
    }
}
