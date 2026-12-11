import type {DocumentSnapshot} from "firebase-admin/firestore";
import {onDocumentWritten, type Change, type FirestoreEvent} from "firebase-functions/v2/firestore";
import {
    BUSINESS_CLOSURE_FIELDS,
    BUSINESS_SHOP_FIELDS,
    COLLECTIONS,
    SERVICE_CATALOG_FIELDS,
} from "../../constants.js";
import {evictRedisKeys, redisSecrets} from "../../config/redis";

type WrittenEvent = FirestoreEvent<Change<DocumentSnapshot> | undefined>;

function uniqueStrings(values: unknown[]): string[] {
    return [...new Set(values.filter((value): value is string => typeof value === "string" && value.length > 0))];
}

async function evictChangedField(event: WrittenEvent, field: string, keyPrefix: string): Promise<void> {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    const values = uniqueStrings([before?.[field], after?.[field]]);

    await evictRedisKeys(values.map((value) => `${keyPrefix}${value}`));
}

export const evictBusinessSlug = onDocumentWritten(
    {document: `${COLLECTIONS.businessShops}/{businessId}`, secrets: redisSecrets, retry: true},
    (event) => evictChangedField(event, BUSINESS_SHOP_FIELDS.slug, "business-by-slug::"),
);

export const evictBusinessClosures = onDocumentWritten(
    {document: `${COLLECTIONS.businessClosures}/{closureId}`, secrets: redisSecrets, retry: true},
    (event) => evictChangedField(event, BUSINESS_CLOSURE_FIELDS.businessId, "closures-by-business::"),
);

export const evictServiceCatalog = onDocumentWritten(
    {document: `${COLLECTIONS.serviceCatalogs}/{catalogId}`, secrets: redisSecrets, retry: true},
    (event) => evictChangedField(event, SERVICE_CATALOG_FIELDS.businessId, "service-catalog-by-business::"),
);
