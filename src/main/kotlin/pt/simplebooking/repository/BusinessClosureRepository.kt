package pt.simplebooking.repository

import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Repository
import pt.simplebooking.config.CacheNames
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BusinessClosureMapper
import pt.simplebooking.models.bo.BusinessClosure
import java.time.LocalDate

@Repository
class BusinessClosureRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BUSINESS_CLOSURES)
    }

    fun findByBusinessIdAndDate(businessId: String, date: LocalDate): List<BusinessClosure> =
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
            .filter { it.covers(date) && it.deletedAt == null }

    @Cacheable(value = [CacheNames.BUSINESS_CLOSURES_BY_BUSINESS], key = "#businessId")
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

    fun findById(closureId: String): BusinessClosure {
        val document = collection
            .document(closureId)
            .get()
            .get()

        if (document.exists().not())
            throw IllegalArgumentException("Business closure with ID $closureId not found")

        return BusinessClosureMapper.fromMap(
            id = document.id,
            map = document.data.orEmpty()
        )
    }

    fun create(closure: BusinessClosure): BusinessClosure {
        val document = collection.document()
        val data = BusinessClosureMapper.toMap(closure) + mapOf(
            FirestoreConstants.Fields.BusinessClosure.CREATED_AT to
                    FieldValue.serverTimestamp(),
            FirestoreConstants.Fields.BusinessClosure.UPDATED_AT to
                    FieldValue.serverTimestamp()
        )

        document.set(data).get()

        return closure.copy(id = document.id)
    }

    fun delete(closureId: String) {
        collection.document(closureId)
            .delete()
            .get()
    }
}
