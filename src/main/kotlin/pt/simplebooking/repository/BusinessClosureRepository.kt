package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BusinessClosureMapper
import pt.simplebooking.models.bo.BusinessClosure

@Repository
class BusinessClosureRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BUSINESS_CLOSURES)
    }

    fun findByBusinessId(businessId: String): List<BusinessClosure> =
        collection
            .whereEqualTo(
                FirestoreConstants.Fields.BusinessClosure.BUSINESS_ID,
                businessId
            )
            .get()
            .get()
            .documents
            .map { document ->
                BusinessClosureMapper.fromMap(
                    id = document.id,
                    map = document.data
                )
            }
            .filter { it.deletedAt == null }
}
