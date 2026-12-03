package pt.simplebooking.repository

import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.mapper.firestore.BookableResourceMapper
import pt.simplebooking.models.bo.BookableResource

@Repository
class BookableResourceRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BOOKABLE_RESOURCES)
    }

    fun findByUid(uid: String): BookableResource? {
        val document = collection
            .whereEqualTo(FirestoreConstants.Fields.BookableResource.UID, uid)
            .limit(1)
            .get()
            .get()
            .documents
            .firstOrNull()
            ?: return null

        return BookableResourceMapper.fromMap(
            id = document.id,
            map = document.data
        )
    }

    fun findById(resourceId: String): BookableResource? {
        val document = collection
            .document(resourceId)
            .get()
            .get()

        if (!document.exists()) {
            return null
        }

        return BookableResourceMapper.fromMap(
            id = document.id,
            map = document.data.orEmpty()
        )
    }

    fun findByBusinessId(businessId: String): List<BookableResource> {
        val query = collection
            .whereEqualTo(FirestoreConstants.Fields.BookableResource.BUSINESS_ID, businessId)
            .whereEqualTo(FirestoreConstants.Fields.BookableResource.ACTIVE, true)
            .orderBy(FirestoreConstants.Fields.BookableResource.NAME)
        return query.get().get()
            .documents
            .map { document ->
                BookableResourceMapper.fromMap(
                    id = document.id,
                    map = document.data
                )
            }
    }

    fun save(resource: BookableResource) {
        val resourceId = requireNotNull(resource.id) {
            "Resource ID is required to save a bookable resource"
        }

        val fields = BookableResourceMapper.editableFields(resource) +
            (FirestoreConstants.Fields.BookableResource.UPDATED_AT to
                FieldValue.serverTimestamp())

        collection.document(resourceId)
            .update(fields)
            .get()
    }

}
