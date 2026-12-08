package org.example.equipmentlending;
import org.example.equipmentlending.model.*;
import org.example.equipmentlending.notification.InvoiceEmailRenderer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.nio.file.Files;
import java.nio.file.Path;

public class InvoiceEmailRendererTest {
    private static void check(boolean ok, String reason) { if (!ok) throw new AssertionError(reason); }
    public static void main(String[] args) throws Exception {
        var date = LocalDate.of(2026,12,5);
        var staff = new Staff("Demo Staff", 201);
        var student = new Student("Demo & Student", true, "student@example.invalid", 101);
        var item = new Item(ItemType.LAPTOP, 401, "Laptop <01>", ItemCondition.GOOD, "Room A", ItemStatus.IN_STOCK);
        var loan = new Loan(4, student, item, staff, date.minusDays(30));
        var charge = new StudentCharge(44, loan, ChargeType.LATE_FEE, new BigDecimal("115.00"), "Late return: 23 day(s) at 5.00 MAD per day.");
        var invoice = new Invoice(1, charge, date);
        String html = InvoiceEmailRenderer.html(invoice);
        check(html.contains("Demo &amp; Student") && html.contains("Laptop &lt;01&gt;"), "HTML escaping");
        check(html.contains("115.00 MAD") && html.contains("Payment pending") && html.contains("INV-000001"), "Unpaid invoice");
        check(InvoiceEmailRenderer.plainText(invoice).contains("Outstanding balance: 115.00 MAD"), "Plain text fallback");
        if (args.length > 0) Files.writeString(Path.of(args[0]), html);
        charge.addPayment(new Payment(new BigDecimal("40.00"), date, "DEMO-1", staff));
        html = InvoiceEmailRenderer.html(invoice);
        check(html.contains("Partially paid") && html.contains("75.00 MAD") && html.contains("40.00 MAD"), "Partial payment");
        charge.addPayment(new Payment(new BigDecimal("75.00"), date, "DEMO-2", staff));
        html = InvoiceEmailRenderer.html(invoice);
        check(html.contains("Paid in full") && html.contains("0.00 MAD") && html.contains("No further payment"), "Paid invoice");
        check(!html.contains("settle your remaining balance"), "No payment demand on paid invoice");
        var loss = new Invoice(2, new StudentCharge(45, loan, ChargeType.LOSS, new BigDecimal("20.00"), "Loss <test>"), date);
        check(InvoiceEmailRenderer.html(loss).contains("Loss charge") && InvoiceEmailRenderer.html(loss).contains("Loss &lt;test&gt;"), "Other charge types");
        System.out.println("InvoiceEmailRendererTest PASS: unpaid, partial, paid, escaping, plain text and charge type.");
    }
}
