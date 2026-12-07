/**
 * Email templates for booking notifications.
 *
 * Email clients (Outlook's Word engine especially) ignore modern layout CSS, so the
 * tables reset their spacing with inline `border-collapse`/`border-spacing` and the
 * preheader keeps the proprietary `mso-hide` rule.
 */

export type BookingEmailDetails = {
    customerName: string;
    businessName: string;
    dateLabel: string;
    timeLabel: string;
    serviceName: string;
    durationLabel: string;
    priceLabel: string;
};

export type CustomerContact = { email: string; phone: string };

export type EmailContent = { subject: string; text: string; html: string };

type EmailLayout = {
    preheader: string;
    eyebrow: string;
    heading: string;
    intro: string;
    rows: string;
    footnote: string;
    businessName: string;
    dateLabel: string;
    timeLabel: string;
};

/** Escapes user-provided values before they are interpolated into the email HTML. */
function escapeHtml(value: string): string {
    return value
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

/** Formats the booking duration shown in both emails. */
export function formatDuration(minutes: unknown): string {
    if (typeof minutes !== "number" || !Number.isFinite(minutes) || minutes <= 0) return "";

    const rounded = Math.round(minutes);
    if (rounded < 60) return `${rounded} minutos`;

    const hours = Math.floor(rounded / 60);
    const rest = rounded % 60;
    const hoursLabel = hours === 1 ? "1 hora" : `${hours} horas`;

    return rest ? `${hoursLabel} e ${rest} minutos` : hoursLabel;
}

/** Formats the booking price, discount included, shown in both emails. */
export function formatPrice(listPrice: unknown, discount: unknown): string {
    if (typeof listPrice !== "number" || !Number.isFinite(listPrice)) return "";

    const total =
        listPrice -
        (typeof discount === "number" && Number.isFinite(discount) ? discount : 0);

    return new Intl.NumberFormat("pt-PT", {
        style: "currency",
        currency: "EUR",
    }).format(total);
}

function detailRow(label: string, value: string, last: boolean): string {
    const border = last ? "" : "border-bottom:1px solid #e9efeb;";

    return `<tr><td style="padding:14px 20px;font-size:13px;color:#6f7872;${border}">${escapeHtml(label)}</td><td style="text-align:right;padding:14px 20px;font-size:14px;color:#1f2722;font-weight:600;${border}">${escapeHtml(value)}</td></tr>`;
}

function detailRows(pairs: Array<[string, string]>): string {
    const visible = pairs.filter(([, value]) => Boolean(value));

    return visible
        .map(([label, value], index) => detailRow(label, value, index === visible.length - 1))
        .join("");
}

/** Outlook ignores `display:none`, so the preheader also needs the proprietary rule. */
const PREHEADER_HIDE = "mso-hide:all;";

/** Branded HTML shell shared by the customer and staff emails. */
function renderLayout(layout: EmailLayout): string {
    return `<!doctype html>
<html lang="pt">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${escapeHtml(layout.eyebrow)}</title>
</head>
<body style="margin:0;padding:0;background-color:#F5F8F3;">
<div style="display:none;max-height:0;overflow:hidden;opacity:0;${PREHEADER_HIDE}">${escapeHtml(layout.preheader)}</div>
<table role="presentation" style="width:100%;border-collapse:collapse;border-spacing:0;background-color:#F5F8F3;">
<tr><td style="text-align:center;padding:32px 16px;">
<table role="presentation" style="width:100%;border-collapse:collapse;border-spacing:0;max-width:600px;background-color:#ffffff;border:1px solid #e2e9e3;border-radius:18px;overflow:hidden;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;">
<tr><td style="background-color:#2f5d4a;padding:28px 32px;">
<div style="font-size:11px;letter-spacing:2.4px;text-transform:uppercase;color:#cfe3d8;font-weight:600;">Simple Booking</div>
<div style="font-size:22px;line-height:1.3;color:#ffffff;font-weight:600;padding-top:8px;">${escapeHtml(layout.businessName)}</div>
</td></tr>
<tr><td style="padding:32px 32px 0;">
<div style="font-size:12px;letter-spacing:1.6px;text-transform:uppercase;color:#467c62;font-weight:700;">${escapeHtml(layout.eyebrow)}</div>
<h1 style="margin:12px 0 0;font-size:28px;line-height:1.25;color:#1f2722;font-weight:600;">${layout.heading}</h1>
<p style="margin:14px 0 0;font-size:15px;line-height:1.65;color:#626b65;">${layout.intro}</p>
</td></tr>
<tr><td style="padding:24px 32px 0;">
<table role="presentation" style="width:100%;border-collapse:collapse;border-spacing:0;background-color:#F7FAF5;border:1px solid #e2e9e3;border-radius:14px;">
<tr>
<td style="width:55%;padding:20px 22px;border-right:1px solid #e2e9e3;">
<div style="font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6f7872;font-weight:600;">Data</div>
<div style="font-size:18px;line-height:1.35;color:#1f2722;font-weight:600;padding-top:6px;">${escapeHtml(layout.dateLabel)}</div>
</td>
<td style="width:45%;padding:20px 22px;">
<div style="font-size:11px;letter-spacing:1.4px;text-transform:uppercase;color:#6f7872;font-weight:600;">Hora</div>
<div style="font-size:18px;line-height:1.35;color:#1f2722;font-weight:600;padding-top:6px;">${escapeHtml(layout.timeLabel)}</div>
</td>
</tr>
</table>
</td></tr>
<tr><td style="padding:16px 32px 0;">
<table role="presentation" style="width:100%;border-collapse:collapse;border-spacing:0;border:1px solid #e2e9e3;border-radius:14px;">
${layout.rows}
</table>
</td></tr>
<tr><td style="text-align:center;padding:28px 32px 32px;">
<p style="margin:0;font-size:13px;line-height:1.6;color:#6f7872;">${escapeHtml(layout.footnote)}</p>
</td></tr>
<tr><td style="text-align:center;background-color:#F7FAF5;border-top:1px solid #e2e9e3;padding:20px 32px;">
<div style="font-size:13px;color:#4f5953;font-weight:600;">${escapeHtml(layout.businessName)}</div>
<div style="font-size:12px;color:#98a19b;padding-top:10px;">Enviado por Simple Booking</div>
</td></tr>
</table>
</td></tr>
</table>
</body>
</html>`;
}

/** Branded confirmation sent to the customer. */
export function buildCustomerEmail(details: BookingEmailDetails): EmailContent {
    const html = renderLayout({
        preheader: `A sua marcação em ${details.businessName} está confirmada para ${details.dateLabel} às ${details.timeLabel}.`,
        eyebrow: "Marcação confirmada",
        heading: `Está tudo pronto, ${escapeHtml(details.customerName)}.`,
        intro: `A sua marcação em <strong style="color:#343b36;">${escapeHtml(details.businessName)}</strong> está confirmada. Guarde os detalhes abaixo.`,
        rows: detailRows([
            ["Serviço", details.serviceName],
            ["Duração", details.durationLabel],
            ["Total", details.priceLabel],
        ]),
        footnote: "Precisa de alterar ou cancelar? Contacte o estabelecimento diretamente.",
        businessName: details.businessName,
        dateLabel: details.dateLabel,
        timeLabel: details.timeLabel,
    });

    const text = [
        `Olá ${details.customerName},`,
        "",
        `A sua marcação em ${details.businessName} está confirmada.`,
        "",
        `Data: ${details.dateLabel}`,
        `Hora: ${details.timeLabel}`,
        details.serviceName ? `Serviço: ${details.serviceName}` : null,
        details.durationLabel ? `Duração: ${details.durationLabel}` : null,
        details.priceLabel ? `Total: ${details.priceLabel}` : null,
        "",
        details.businessName,
        "",
        "Enviado por Simple Booking",
    ]
        .filter((line): line is string => line !== null)
        .join("\n");

    return { subject: "A sua marcação está confirmada", text, html };
}

/** Branded heads-up sent to the professional who will take the booking. */
export function buildStaffEmail(
    details: BookingEmailDetails,
    contact: CustomerContact,
): EmailContent {
    const html = renderLayout({
        preheader: `Nova marcação de ${details.customerName} para ${details.dateLabel} às ${details.timeLabel}.`,
        eyebrow: "Nova marcação",
        heading: "Tem uma nova marcação.",
        intro: `Entrou uma nova marcação em <strong style="color:#343b36;">${escapeHtml(details.businessName)}</strong>. Aqui estão os detalhes para se preparar.`,
        rows: detailRows([
            ["Cliente", details.customerName],
            ["Serviço", details.serviceName],
            ["Duração", details.durationLabel],
            ["Email", contact.email],
            ["Telefone", contact.phone],
            ["Total", details.priceLabel],
        ]),
        footnote: "O cliente recebeu automaticamente a confirmação por email.",
        businessName: details.businessName,
        dateLabel: details.dateLabel,
        timeLabel: details.timeLabel,
    });

    const text = [
        `Nova marcação de ${details.customerName}.`,
        "",
        `Estabelecimento: ${details.businessName}`,
        `Data: ${details.dateLabel}`,
        `Hora: ${details.timeLabel}`,
        details.serviceName ? `Serviço: ${details.serviceName}` : null,
        details.durationLabel ? `Duração: ${details.durationLabel}` : null,
        contact.email ? `Email: ${contact.email}` : null,
        contact.phone ? `Telefone: ${contact.phone}` : null,
        details.priceLabel ? `Total: ${details.priceLabel}` : null,
        "",
        "O cliente recebeu automaticamente a confirmação por email.",
        "",
        "Enviado por Simple Booking",
    ]
        .filter((line): line is string => line !== null)
        .join("\n");

    return { subject: "Nova marcação recebida", text, html };
}
