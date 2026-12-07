import {getFirestore, Timestamp} from "firebase-admin/firestore";

import {COLLECTIONS} from "../constants";
import type {Booking} from "../utils/Types";

async function findBookingByTimeInterval(startTime: Date, endTime: Date): Promise<Booking[]> {
    const snapshot = await getFirestore()
        .collection(COLLECTIONS.bookings)
        .where("startAt", "<", endTime)
        .where("endAt", ">", startTime)
        .get();

    return snapshot.docs.map((doc) => ({
        id: doc.id,
        ...doc.data(),
        startAt: (doc.data().startAt as Timestamp).toDate(),
        endAt: (doc.data().endAt as Timestamp).toDate(),
    })) as Booking[];
}

async function updateBooking(
    bookingId: string,
    data: Partial<Booking>,
): Promise<void> {
    await getFirestore()
        .collection(COLLECTIONS.bookings)
        .doc(bookingId)
        .update(data);
}


export {findBookingByTimeInterval, updateBooking};
