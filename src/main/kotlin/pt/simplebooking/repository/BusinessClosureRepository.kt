package pt.simplebooking.repository

import com.google.cloud.firestore.Firestore
import org.springframework.stereotype.Repository
import pt.simplebooking.config.Firestore as FirestoreConstants

@Repository
class BusinessClosureRepository(
    private val firestore: Firestore,
) {
    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.BUSINESS_CLOSURES)
    }
}
