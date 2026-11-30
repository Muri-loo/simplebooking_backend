package pt.simplebooking.repository

import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.SetOptions
import com.google.cloud.firestore.Transaction
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants

@Repository
class BookingLockRepository(
    private val firestore: Firestore,
) {
    private val businessLocks by lazy {
        firestore.collection(FirestoreConstants.Collections.BUSINESS_LOCKS)
    }

    private val resourceLocks by lazy {
        firestore.collection(FirestoreConstants.Collections.RESOURCE_LOCKS)
    }

    fun readBusinessLock(
        transaction: Transaction,
        businessId: String,
    ) {
        transaction.get(businessLocks.document(businessId)).get()
    }

    fun touchBusinessLock(
        transaction: Transaction,
        businessId: String,
    ) {
        transaction.set(
            businessLocks.document(businessId),
            mapOf("updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        )
    }

    fun readResourceLock(
        transaction: Transaction,
        resourceId: String,
    ) {
        transaction.get(resourceLocks.document(resourceId)).get()
    }

    fun touchResourceLock(
        transaction: Transaction,
        resourceId: String,
    ) {
        transaction.set(
            resourceLocks.document(resourceId),
            mapOf("updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        )
    }
}
