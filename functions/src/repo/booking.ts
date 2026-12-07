import {Timestamp} from "firebase-admin/firestore";

import {db} from "../config/firebase.js";
import {BOOKING_FIELDS, COLLECTIONS} from "../constants.js";
import type {Booking} from "../utils/Types.js";

async function findBookingByTimeInterval(startTime: Date, endTime: Date): Promise<Booking[]> {
    const snapshot = await db
        .collection(COLLECTIONS.bookings)
        .where(BOOKING_FIELDS.startAt, "<", endTime)
        .where(BOOKING_FIELDS.endAt, ">", startTime)
        .get();

    return snapshot.docs.map((doc) => ({
        id: doc.id,
        ...doc.data(),
        startAt: (doc.data()[BOOKING_FIELDS.startAt] as Timestamp).toDate(),
        endAt: (doc.data()[BOOKING_FIELDS.endAt] as Timestamp).toDate(),
    })) as Booking[];
}

async function updateBooking(
    bookingId: string,
    data: Partial<Booking>,
): Promise<void> {
    await db
        .collection(COLLECTIONS.bookings)
        .doc(bookingId)
        .update(data);
}


export {findBookingByTimeInterval, updateBooking};
