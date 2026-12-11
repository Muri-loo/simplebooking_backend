import {SendWhatsAppMessageCommand, SocialMessagingClient} from "@aws-sdk/client-socialmessaging";
import {FieldValue} from "firebase-admin/firestore";
import {logger} from "firebase-functions";
import {defineSecret, defineString} from "firebase-functions/params";
import {onSchedule} from "firebase-functions/v2/scheduler";
import {BOOKING_FIELDS, REGIONS, TIMEZONE} from "../../constants.js";
import {findBookingByTimeInterval, updateBooking} from "../../repo/booking.js";
import {getBusinessById} from "../../repo/bussines.js";
import type {ReminderContext} from "../../utils/Types";

const SNS_AWS_ACCESS_KEY_ID = defineSecret("SNS_AWS_ACCESS_KEY_ID");
const SNS_AWS_SECRET_ACCESS_KEY = defineSecret("SNS_AWS_SECRET_ACCESS_KEY");
const AWS_REGION = defineString("AWS_REGION", {default: "eu-north-1"});
const WHATSAPP_PHONE_NUMBER_ID = defineString("WHATSAPP_ORIGINATION_PHONE_NUMBER_ID");
const WHATSAPP_API_VERSION = defineString("WHATSAPP_META_API_VERSION", {default: "v20.0"});
const WHATSAPP_TEMPLATE_NAME = defineString("WHATSAPP_TEMPLATE_NAME", {default: "booking_reminder"});
const WHATSAPP_TEMPLATE_LANGUAGE = defineString("WHATSAPP_TEMPLATE_LANGUAGE", {default: "pt_PT"});

const COUNTRY_CODE = "351";
const NATIONAL_NUMBER_LENGTH = 9;
const DAY_MS = 24 * 60 * 60 * 1000;

function normalizePhone(phone: string): string | null {
    const digits = phone.replace(/\D/g, "");

    const withoutPrefix = digits.startsWith(`00${COUNTRY_CODE}`)
        ? digits.slice(2 + COUNTRY_CODE.length)
        : digits;

    const national = withoutPrefix.length === COUNTRY_CODE.length + NATIONAL_NUMBER_LENGTH
    && withoutPrefix.startsWith(COUNTRY_CODE)
        ? withoutPrefix.slice(COUNTRY_CODE.length)
        : withoutPrefix;

    return national.length === NATIONAL_NUMBER_LENGTH
        ? `+${COUNTRY_CODE}${national}`
        : null;
}

/** Lisbon calendar date (YYYY-MM-DD) of an instant. */
function localDate(instant: number): string {
    return new Intl.DateTimeFormat("en-CA", {
        timeZone: TIMEZONE,
        year: "numeric",
        month: "2-digit",
        day: "2-digit",
    }).format(new Date(instant));
}

/**
 * Returns tomorrow's Lisbon date plus a UTC range wide enough to contain it.
 * Lisbon is UTC or UTC+1, so querying three UTC days and filtering by local
 * date avoids timezone math.
 */
function tomorrowWindow(): { date: string; start: Date; end: Date } {
    const today = localDate(Date.now());
    const todayStart = new Date(`${today}T00:00:00.000Z`);

    return {
        date: new Date(todayStart.getTime() + DAY_MS).toISOString().slice(0, 10),
        start: todayStart,
        end: new Date(todayStart.getTime() + 3 * DAY_MS),
    };
}

function createClients(): SocialMessagingClient {
    return new SocialMessagingClient({
        region: AWS_REGION.value(),
        credentials: {
            accessKeyId: SNS_AWS_ACCESS_KEY_ID.value(),
            secretAccessKey: SNS_AWS_SECRET_ACCESS_KEY.value(),
        },
    });
}

async function sendWhatsApp(
    clients: SocialMessagingClient,
    context: ReminderContext,
): Promise<void> {
    const phoneNumberId = WHATSAPP_PHONE_NUMBER_ID.value().trim();

    if (!phoneNumberId) {
        throw new Error("WHATSAPP_ORIGINATION_PHONE_NUMBER_ID is not configured.");
    }

    const date = new Intl.DateTimeFormat("pt-PT", {
        day: "2-digit",
        month: "2-digit",
        year: "numeric",
        timeZone: TIMEZONE,
    }).format(new Date(context.startAt));
    const time = new Intl.DateTimeFormat("pt-PT", {
        hour: "2-digit",
        minute: "2-digit",
        timeZone: TIMEZONE,
    }).format(new Date(context.startAt));
    const payload = {
        messaging_product: "whatsapp",
        recipient_type: "individual",
        to: context.phone,
        type: "template",
        template: {
            name: WHATSAPP_TEMPLATE_NAME.value().trim(),
            language: {code: WHATSAPP_TEMPLATE_LANGUAGE.value().trim()},
            components: [{
                type: "body",
                parameters: [
                    {type: "text", text: context.businessName},
                    {type: "text", text: context.customerName},
                    {type: "text", text: date},
                    {type: "text", text: time},
                ],
            }],
        },
    };

    await clients.send(new SendWhatsAppMessageCommand({
        originationPhoneNumberId: phoneNumberId,
        metaApiVersion: WHATSAPP_API_VERSION.value().trim(),
        message: Buffer.from(JSON.stringify(payload), "utf8"),
    }));
}

export const sendBookingReminders = onSchedule(
    {
        schedule: "0 21 * * *",
        region: REGIONS.scheduled,
        timeZone: TIMEZONE,
        secrets: [
            SNS_AWS_ACCESS_KEY_ID,
            SNS_AWS_SECRET_ACCESS_KEY,
        ],
    },
    async () => {
        logger.info("Starting daily WhatsApp reminders.");

        // Computed per run: a warm instance must not reuse a previous day.
        const {date, start, end} = tomorrowWindow();

        const bookings = (await findBookingByTimeInterval(start, end))
            .filter((booking) => localDate(booking.startAt.getTime()) === date);

        logger.info(`Found ${bookings.length} bookings for ${date}.`);

        const clients = createClients();
        const totals = {sent: 0, skipped: 0, failed: 0};

        for (const booking of bookings) {
            if (booking.smsReminderSentAt) {
                totals.skipped++;
                continue;
            }

            const customerName = booking.customerName?.trim() ?? "";
            const phone = booking.customerPhone
                ? normalizePhone(booking.customerPhone)
                : null;

            if (!phone || !customerName || !booking.businessId) {
                totals.skipped++;
                continue;
            }

            try {
                const business = await getBusinessById(booking.businessId);

                if (!business) {
                    totals.skipped++;
                    continue;
                }

                await sendWhatsApp(clients, {
                    phone,
                    customerName,
                    businessName: business.name,
                    startAt: booking.startAt.getTime(),
                });
                await updateBooking(booking.id, {
                    [BOOKING_FIELDS.smsReminderSentAt]: FieldValue.serverTimestamp(),
                });
                totals.sent++;
            } catch (error) {
                totals.failed++;
                logger.error("Failed to send WhatsApp reminder.", {
                    bookingId: booking.id,
                    error: error instanceof Error
                        ? {message: error.message, stack: error.stack}
                        : error,
                });
            }
        }

        logger.info("Daily WhatsApp reminders completed.", {date, ...totals});
    },
);



