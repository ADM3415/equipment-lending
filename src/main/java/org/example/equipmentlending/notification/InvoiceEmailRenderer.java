package org.example.equipmentlending.notification;

import org.example.equipmentlending.model.Invoice;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Renders billing details without modifying the invoice or sending mail. */
public final class InvoiceEmailRenderer {
    private InvoiceEmailRenderer() {}
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMMM uuuu", Locale.ENGLISH);
    public static String reference(Invoice invoice) {
        if (invoice == null || invoice.getId() == null) throw new IllegalArgumentException("A saved invoice is required.");
        return String.format(Locale.ROOT, "INV-%06d", invoice.getId());
    }
    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }
    private static String money(BigDecimal value) {
        return value.setScale(2).toPlainString() + " MAD";
    }
    private static String type(Invoice invoice) {
        return switch (invoice.getCharge().getChargeType()) {
            case LATE_FEE -> "Late fee";
            case DAMAGE -> "Damage charge";
            case LOSS -> "Loss charge";
        };
    }
    private static String status(Invoice invoice) {
        var c = invoice.getCharge();
        return c.getRemainingAmount().signum() == 0 ? "Paid in full" : c.getTotalPaid().signum() > 0 ? "Partially paid" : "Payment pending";
    }
    private static String instructions(Invoice invoice) {
        return invoice.getCharge().getRemainingAmount().signum() == 0
            ? "No further payment is required for this charge. Please retain this notice for your records."
            : "Please contact the equipment lending office to settle your remaining balance. Quote your invoice reference in any correspondence.";
    }
    private static String row(String label, String value) {
        return "<tr><td style=\"padding:12px 0;border-bottom:1px solid #e2e8f0;color:#526477;font-size:14px;vertical-align:top;\">" + escape(label)
            + "</td><td align=\"right\" style=\"padding:12px 0 12px 12px;border-bottom:1px solid #e2e8f0;color:#14283d;font-size:14px;font-weight:bold;vertical-align:top;\">" + escape(value) + "</td></tr>";
    }
    public static String plainText(Invoice invoice) {
        var c = invoice.getCharge();
        return "Equipment Lending | " + reference(invoice) + "\n\nDear " + c.getLoan().getStudent().getName() + ",\n\n"
            + "Please find your invoice details below.\n\nIssue date: " + DATE.format(invoice.getIssuedDate())
            + "\nStudent ID: " + c.getLoan().getStudent().getId() + "\nCharge reference: #" + c.getId() + "\nLoan reference: #" + c.getLoan().getId()
            + "\nEquipment: " + c.getLoan().getItem().getName() + "\nCharge type: " + type(invoice) + "\nDescription: " + c.getDescription()
            + "\n\nOriginal charge: " + money(c.getAmount()) + "\nPayments recorded: " + money(c.getTotalPaid())
            + "\nOutstanding balance: " + money(c.getRemainingAmount()) + "\nStatus: " + status(invoice)
            + "\n\n" + instructions(invoice) + "\n\nEquipment Lending Team\nSystem-generated billing notification.";
    }
    public static String html(Invoice invoice) {
        var c = invoice.getCharge();
        var loan = c.getLoan();
        String details = row("Invoice reference", reference(invoice)) + row("Issue date", DATE.format(invoice.getIssuedDate()))
            + row("Student ID", String.valueOf(loan.getStudent().getId())) + row("Charge reference", "#" + c.getId())
            + row("Loan reference", "#" + loan.getId()) + row("Equipment", loan.getItem().getName()) + row("Charge type", type(invoice));
        return """
            <!doctype html><html lang="en"><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Equipment Lending invoice</title></head>
            <body style="margin:0;padding:0;background:#edf1f5;font-family:Arial,Helvetica,sans-serif;color:#14283d;">
            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#edf1f5;"><tr><td align="center" style="padding:24px 12px;">
            <!--[if mso]><table role="presentation" width="600"><tr><td><![endif]-->
            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="max-width:600px;background:#ffffff;border-radius:12px;overflow:hidden;">
            <tr><td bgcolor="#14283d" style="padding:30px 28px;color:#ffffff;">
            <table role="presentation" cellspacing="0" cellpadding="0"><tr><td bgcolor="#087d78" style="padding:12px;color:#ffffff;font-size:16px;font-weight:bold;border-radius:8px;">EL</td><td style="padding-left:12px;color:#ffffff;font-size:17px;font-weight:bold;">Equipment Lending<br><span style="font-size:11px;font-weight:normal;color:#b9cad9;">EQUIPMENT MANAGEMENT SERVICES</span></td></tr></table>
            <p style="margin:28px 0 8px;color:#5eead4;font-size:11px;font-weight:bold;letter-spacing:2px;">BILLING NOTIFICATION</p>
            <h1 style="margin:0;font-size:29px;line-height:1.2;color:#ffffff;">Your invoice is ready.</h1>
            <p style="margin:10px 0 0;color:#b9cad9;font-size:14px;">%s</p></td></tr>
            <tr><td style="padding:28px;">
            <p style="margin:0 0 12px;font-size:16px;">Dear %s,</p>
            <p style="margin:0 0 24px;font-size:14px;line-height:1.6;color:#526477;">Please find the billing details for your equipment loan below.</p>
            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#eff7f6;border:1px solid #d4e8e5;border-radius:8px;"><tr><td style="padding:22px;"><p style="margin:0;color:#526477;font-size:13px;">Outstanding balance</p><p style="margin:8px 0;font-size:30px;font-weight:bold;color:#14283d;overflow-wrap:anywhere;">%s</p><p style="margin:0;color:#086c68;font-size:13px;font-weight:bold;">%s</p></td></tr></table>
            <h2 style="font-size:17px;margin:28px 0 6px;">Invoice details</h2>
            <table width="100%%" cellspacing="0" cellpadding="0" aria-label="Invoice details">%s</table>
            <h2 style="font-size:17px;margin:28px 0 8px;">Charge breakdown</h2>
            <p style="font-size:14px;line-height:1.6;color:#526477;margin:0 0 10px;overflow-wrap:anywhere;">%s</p>
            <table width="100%%" cellspacing="0" cellpadding="0" aria-label="Charge breakdown">%s%s<tr><td style="padding:16px 0;font-size:15px;font-weight:bold;">Total due</td><td align="right" style="padding:16px 0 16px 8px;font-size:19px;font-weight:bold;color:#087d78;">%s</td></tr></table>
            <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="border:1px solid #dce4ea;border-radius:8px;"><tr><td style="padding:16px;"><p style="font-size:14px;font-weight:bold;margin:0 0 8px;">Payment information</p><p style="font-size:14px;line-height:1.6;color:#526477;margin:0;">%s</p></td></tr></table>
            <p style="font-size:14px;line-height:1.6;margin:24px 0 0;color:#526477;">Thank you for your cooperation.<br><strong style="color:#14283d;">Equipment Lending Team</strong></p>
            </td></tr><tr><td bgcolor="#14283d" align="center" style="padding:24px;color:#b9cad9;font-size:12px;line-height:1.7;"><strong style="color:#ffffff;">Equipment Lending</strong><br>This is a system-generated billing notification.</td></tr></table>
            <!--[if mso]></td></tr></table><![endif]-->
            </td></tr></table></body></html>
            """.formatted(reference(invoice), escape(loan.getStudent().getName()), money(c.getRemainingAmount()), status(invoice), details,
                escape(c.getDescription()).replace("\n", "<br>"), row("Original charge", money(c.getAmount())), row("Payments recorded", money(c.getTotalPaid())), money(c.getRemainingAmount()), instructions(invoice));
    }
}
