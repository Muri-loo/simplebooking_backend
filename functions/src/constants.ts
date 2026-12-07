export const TIMEZONE = "Europe/Lisbon"
// Cloud Functions
export const REGIONS = {
    callable: "europe-southwest1",
    scheduled: "europe-west1",
} as const;

// Firestore Collections
export const COLLECTIONS = {
    availabilityExceptions: "availability_exceptions",
    bookableResources: "bookable_resources",
    bookings: "bookings",
    businessClosures: "business_closures",
    businessLocks: "business_locks",
    businessShops: "business_shops",
    pushTokens: "push_tokens",
    recurringBookingSeries: "recurring_booking_series",
    resourceLocks: "resource_locks",
    serviceCatalogs: "service_catalogs",
    termsOfService: "terms_of_service",
    termsPrivacy: "terms_privacy",
} as const;

// Firestore Fields
export const AVAILABILITY_EXCEPTION_FIELDS = {
    startAt: "startAt",
    endAt: "endAt",
    resourceId: "resourceId",
    reason: "reason",
    businessId: "businessId",
    deletedAt: "deletedAt",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
} as const;

export const BOOKABLE_RESOURCE_FIELDS = {
    uid: "uid",
    name: "name",
    emailResource: "emailResource",
    active: "active",
    businessId: "businessId",
    photoUrl: "photoUrl",
    deletedAt: "deletedAt",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
    sunday: "sunday",
    monday: "monday",
    tuesday: "tuesday",
    wednesday: "wednesday",
    thursday: "thursday",
    friday: "friday",
    saturday: "saturday",
} as const;

export const BOOKING_FIELDS = {
    resourceId: "resourceId",
    businessId: "businessId",
    customerName: "customerName",
    customerEmail: "customerEmail",
    customerPhone: "customerPhone",
    origin: "origin",
    startAt: "startAt",
    endAt: "endAt",
    durationMinutes: "durationMinutes",
    serviceId: "serviceId",
    serviceName: "serviceName",
    listPrice: "listPrice",
    discount: "discount",
    deletedAt: "deletedAt",
    resourceEmail: "resourceEmail",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
    smsReminderSentAt: "smsReminderSentAt",
    customerEmailSentAt: "customerEmailSentAt",
    resourceEmailSentAt: "resourceEmailSentAt",
    recurringSeriesId: "recurringSeriesId",
    recurrenceIndex: "recurrenceIndex",
} as const;

export const PUSH_TOKEN_FIELDS = {
    uid: "uid",
    email: "email",
    token: "token",
    platform: "platform",
    createdAt: "createdAt",
    lastSeenAt: "lastSeenAt",
} as const;

export const BUSINESS_CLOSURE_FIELDS = {
    businessId: "businessId",
    name: "name",
    startDate: "startDate",
    endDate: "endDate",
    deletedAt: "deletedAt",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
} as const;

export const BUSINESS_SHOP_FIELDS = {
    name: "name",
    slug: "slug",
    imageUrl: "imageUrl",
    zipCode: "zipCode",
    address: "address",
    locality: "locality",
    floor: "floor",
    phone: "phone",
    preferredCommunicationMethod: "preferredCommunicationMethod",
    closedDays: "closedDays",
    deletedAt: "deletedAt",
    updatedAt: "updatedAt",
} as const;

export const BUSINESS_LOCK_FIELDS = {
    updatedAt: "updatedAt",
} as const;

export const RESOURCE_LOCK_FIELDS = {
    updatedAt: "updatedAt",
} as const;

export const RECURRING_BOOKING_SERIES_FIELDS = {
    id: "id",
    businessId: "businessId",
    resourceId: "resourceId",
    customerName: "customerName",
    serviceId: "serviceId",
    dayOfWeek: "dayOfWeek",
    startTime: "startTime",
    startDate: "startDate",
    recurrenceType: "recurrenceType",
    monthlyWeek: "monthlyWeek",
    status: "status",
    occurrenceCount: "occurrenceCount",
    lastOccurrenceStart: "lastOccurrenceStart",
    needsAttention: "needsAttention",
    deletedAt: "deletedAt",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
    cancelledAt: "cancelledAt",
    cancelledFrom: "cancelledFrom",
} as const;

export const SERVICE_CATALOG_FIELDS = {
    businessId: "businessId",
    services: "services",
    createdAt: "createdAt",
    updatedAt: "updatedAt",
    deletedAt: "deletedAt",
} as const;

export const TERMS_OF_SERVICE_FIELDS = {
    title: "title",
    index: "index",
    content: "content",
} as const;

export const TERMS_PRIVACY_FIELDS = {
    title: "title",
    index: "index",
    content: "content",
} as const;
