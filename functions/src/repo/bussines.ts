import { db } from "../config/firebase.js";
import { COLLECTIONS } from "../constants.js";
import type { Business } from "../utils/Types.js";

export async function getBusinessById(businessId: string): Promise<Business | null> {
    const snapshot = await db
        .collection(COLLECTIONS.businessShops)
        .doc(businessId)
        .get();

    if (!snapshot.exists) return null;

    return { id: snapshot.id, ...snapshot.data() } as Business;
}