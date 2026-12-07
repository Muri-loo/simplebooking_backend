import {HttpsError} from "firebase-functions/v2/https";

/** Throws a `not-found` callable error. */
export function throwNotFound(
    message = "Resource not found.",
): never {
    throw new HttpsError("not-found", message);
}

