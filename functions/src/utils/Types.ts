import {FieldValue} from "firebase-admin/firestore";

export type CommunicationMethod = "sms" | "whatsapp";

export type Booking = {
    id: string;
    startAt: Date;
    endAt: Date;
    businessId?: string;
    resourceId?: string;
    customerName?: string;
    customerEmail?: string;
    customerPhone?: string;
    serviceId?: string;
    serviceName?: string;
    durationMinutes?: number;
    listPrice?: number;
    discount?: number;
    origin?: string;
    recurringSeriesId?: string;
    recurrenceIndex?: number;
    smsReminderSentAt: FieldValue;
};

export type Business = {
    id: string;
    name: string;
    slug?: string;
    preferredCommunicationMethod?: CommunicationMethod;
    closedDays?: unknown;
};

export type ReminderContext = {
    phone: string;
    customerName: string;
    businessName: string;
    startAt: number;
};
