package org.example.equipmentlending;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.lang.reflect.Proxy;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.*;
import org.example.equipmentlending.repository.*;
import org.example.equipmentlending.service.JdbcPaymentService;

public class JdbcPaymentServiceTest {
    private static final int STUDENT_ID = 2_000_000_210;
    private static final int STAFF_ID = 2_000_000_211;
    private static final int ITEM_ID = 2_000_000_212;
    private static final int LOAN_ID = 2_000_000_213;

    public static void main(String[] args) throws Exception {
        testMoneyValidation();
        ConnectionFactory factory = new ConnectionFactory();
        int chargeId = createFixtures(factory);

        try {
            testPartialPayment(factory, chargeId);
            testOverpaymentRejected(factory, chargeId);
            testFullPayment(factory, chargeId);
            testPaymentOnPaidChargeRejected(factory, chargeId);
        } finally {
            cleanup(factory, chargeId);
        }

        testMissingStaffRejected(factory);
        testPaymentRollback(factory);
        testConcurrentPayments(factory);
        testFractionalCentimeRejected(factory);

        System.out.println("All payment service tests passed.");
    }

    private static void testPartialPayment(
            ConnectionFactory factory, int chargeId) throws Exception {

        LocalDate paymentDate = LocalDate.of(2026, 12, 2);
        String receiptReference = "PAYMENT-SERVICE-TEST-001";

        Payment payment = new JdbcPaymentService(factory).recordPayment(
            chargeId,
            new BigDecimal("5.00"),
            paymentDate,
            receiptReference,
            STAFF_ID
        );

        check(payment.getId() != null && payment.getId() > 0,
            "Payment must have a generated ID.");

        // A separate connection verifies that the transaction committed.
        try (Connection connection = factory.openConnection()) {
            StudentCharge charge = new JdbcChargeRepository(connection)
                .findById(chargeId)
                .orElseThrow(() -> new AssertionError(
                    "Charge was not found."
                ));

            check(charge.getPayments().size() == 1,
                "Expected exactly one payment.");

            check(charge.getTotalPaid().compareTo(
                    new BigDecimal("5.00")) == 0,
                "Total paid should be 5.00 MAD.");

            check(charge.getRemainingAmount().compareTo(
                    new BigDecimal("10.00")) == 0,
                "Remaining amount should be 10.00 MAD.");

            check(!charge.isPaid(),
                "A partially paid charge must remain unpaid.");

            Payment stored = charge.getPayments().get(0);

            check(payment.getId().equals(stored.getId()),
                "Stored payment ID does not match.");

            check(stored.getAmount().compareTo(
                    new BigDecimal("5.00")) == 0,
                "Payment amount was not preserved.");

            check(paymentDate.equals(stored.getPaymentDate()),
                "Payment date was not preserved.");

            check(receiptReference.equals(stored.getReceiptReference()),
                "Receipt reference was not preserved.");

            check(stored.getProcessedBy().getId() == STAFF_ID,
                "Processing staff was not preserved.");
        }

        System.out.println(
            "PASS: partial payment committed with a generated ID."
        );
        System.out.println(
            "PASS: 5.00 MAD paid, 10.00 MAD remaining, charge still unpaid."
        );
        System.out.println(
            "PASS: payment date, receipt, and processing staff preserved."
        );
    }

    public  static int createFixtures(
            ConnectionFactory factory) throws Exception {

        try (Connection connection = factory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                JdbcStudentRepository students =
                    new JdbcStudentRepository(connection);
                JdbcStaffRepository staff =
                    new JdbcStaffRepository(connection);
                JdbcItemRepository items =
                    new JdbcItemRepository(connection);
                JdbcLoanRepository loans =
                    new JdbcLoanRepository(connection);
                JdbcChargeRepository charges =
                    new JdbcChargeRepository(connection);

                check(students.findById(STUDENT_ID).isEmpty(),
                    "Test student ID is already in use.");
                check(staff.findById(STAFF_ID).isEmpty(),
                    "Test staff ID is already in use.");
                check(items.findById(ITEM_ID).isEmpty(),
                    "Test item ID is already in use.");
                check(loans.findById(LOAN_ID).isEmpty(),
                    "Test loan ID is already in use.");

                Student student = new Student(
                    "Payment Test Student",
                    true,
                    "payment-test@example.com",
                    STUDENT_ID
                );

                Staff processor = new Staff("Payment Test Staff", STAFF_ID);

                Item item = new Item(
                    ItemType.LAPTOP,
                    ITEM_ID,
                    "Payment Test Laptop",
                    ItemCondition.GOOD,
                    "Test Shelf",
                    ItemStatus.ON_LOAN
                );

                Loan loan = new Loan(
                    LOAN_ID,
                    student,
                    item,
                    processor,
                    LocalDate.of(2026, 11, 1)
                );

                StudentCharge charge = new StudentCharge(
                    loan,
                    ChargeType.LATE_FEE,
                    new BigDecimal("15.00"),
                    "Payment service test charge."
                );

                students.save(student);
                staff.save(processor);
                items.save(item);
                loans.save(loan);
                charges.save(charge);

                check(charge.getId() != null && charge.getId() > 0,
                    "Charge must have a generated ID.");

                connection.commit();
                return charge.getId();
            } catch (Exception | AssertionError failure) {
                try {
                    connection.rollback();
                } catch (Exception rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }
    }

    public static void cleanup(
            ConnectionFactory factory, int chargeId) throws Exception {

        try (Connection connection = factory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                // Capture internal member IDs before deleting role rows.
                int studentMemberId = findMemberId(
                    connection,
                    "SELECT member_id FROM students WHERE id = ?",
                    STUDENT_ID
                );
                int staffMemberId = findMemberId(
                    connection,
                    "SELECT member_id FROM staff WHERE id = ?",
                    STAFF_ID
                );
                delete(connection, 
                    "DELETE FROM invoices WHERE charge_id = ?", chargeId);
                delete(connection,
                    "DELETE FROM payments WHERE charge_id = ?", chargeId);
                delete(connection,
                    "DELETE FROM student_charges WHERE id = ?", chargeId);
                delete(connection,
                    "DELETE FROM loans WHERE id = ?", LOAN_ID);
                delete(connection,
                    "DELETE FROM items WHERE id = ?", ITEM_ID);
                delete(connection,
                    "DELETE FROM students WHERE id = ?", STUDENT_ID);
                delete(connection,
                    "DELETE FROM staff WHERE id = ?", STAFF_ID);
                delete(connection,
                    "DELETE FROM members WHERE id = ?", studentMemberId);
                delete(connection,
                    "DELETE FROM members WHERE id = ?", staffMemberId);

                connection.commit();
            } catch (Exception | AssertionError failure) {
                try {
                    connection.rollback();
                } catch (Exception rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        }

        System.out.println("PASS: payment test data cleaned up.");
    }

    private static int findMemberId(
            Connection connection, String sql, int roleId) throws Exception {

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, roleId);

            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new AssertionError(
                        "Test member role was not found: " + roleId
                    );
                }
                return result.getInt("member_id");
            }
        }
    }

    private static void delete(
            Connection connection, String sql, int id) throws Exception {

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            statement.executeUpdate();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void testOverpaymentRejected(ConnectionFactory factory, int chargeId) throws Exception {

        Integer originalPaymentId;

        try (Connection connection = factory.openConnection()) {
            StudentCharge charge = new JdbcChargeRepository(connection)
                .findById(chargeId)
                .orElseThrow(() -> new AssertionError("Charge was not found."));

            check(charge.getPayments().size() == 1,
                "This test requires the original partial payment.");

            originalPaymentId = charge.getPayments().get(0).getId();
        }

        try {
            new JdbcPaymentService(factory).recordPayment(
                chargeId,
                new BigDecimal("11.00"),
                LocalDate.of(2026, 12, 2),
                "PAYMENT-SERVICE-OVERPAYMENT",
                STAFF_ID
            );

            throw new AssertionError("Overpayment should have been rejected.");
        } catch (IllegalArgumentException exception) {
            check("Payment exceeds the remaining amount."
                    .equals(exception.getMessage()),
                "Unexpected rejection: " + exception.getMessage());
        }

        try (Connection connection = factory.openConnection()) {
            StudentCharge charge = new JdbcChargeRepository(connection)
                .findById(chargeId)
                .orElseThrow(() -> new AssertionError("Charge was not found."));

            check(charge.getPayments().size() == 1,
                "Rejected overpayment created another payment.");

            check(originalPaymentId.equals(
                    charge.getPayments().get(0).getId()),
                "The original payment was replaced.");

            check(charge.getTotalPaid().compareTo(
                    new BigDecimal("5.00")) == 0,
                "Rejected overpayment changed the total paid.");

            check(charge.getRemainingAmount().compareTo(
                    new BigDecimal("10.00")) == 0,
                "Rejected overpayment changed the remaining balance.");

            check(!charge.isPaid(),
                "Rejected overpayment marked the charge as paid.");
        }

        System.out.println(
            "PASS: overpayment rejected; original payment and balance preserved."
        );
    }

    private static void testFullPayment(ConnectionFactory factory, int chargeId) throws Exception {

        Payment finalPayment = new JdbcPaymentService(factory).recordPayment(
            chargeId,
            new BigDecimal("10.00"),
            LocalDate.of(2026, 12, 2),
            "PAYMENT-SERVICE-FINAL",
            STAFF_ID
        );

        check(finalPayment.getId() != null && finalPayment.getId() > 0,
            "Final payment must have a generated ID.");

        try (Connection connection = factory.openConnection()) {
            StudentCharge charge = new JdbcChargeRepository(connection)
                .findById(chargeId)
                .orElseThrow(() -> new AssertionError("Charge was not found."));

            var payments = charge.getPayments();

            check(payments.size() == 2,
                "Expected exactly two payments.");

            check(payments.stream().allMatch(
                    payment -> payment.getId() != null && payment.getId() > 0),
                "Both payments must have generated IDs.");

            check(!payments.get(0).getId().equals(payments.get(1).getId()),
                "Payments must have distinct IDs.");

            Payment storedFinalPayment = payments.stream()
                .filter(payment -> finalPayment.getId().equals(payment.getId()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                    "Final payment was not persisted."
                ));

            check(storedFinalPayment.getAmount().compareTo(
                    new BigDecimal("10.00")) == 0,
                "Final payment amount should be 10.00 MAD.");

            check(charge.getTotalPaid().compareTo(
                    new BigDecimal("15.00")) == 0,
                "Total paid should be 15.00 MAD.");

            check(charge.getRemainingAmount().compareTo(BigDecimal.ZERO) == 0,
                "Remaining balance should be zero.");

            check(charge.isPaid(),
                "Fully paid charge must be marked as paid.");
        }

        System.out.println(
            "PASS: final payment committed; two payments, zero balance, charge paid."
        );
    }

    private static void testPaymentOnPaidChargeRejected(ConnectionFactory factory, int chargeId) throws Exception {

        try {
            new JdbcPaymentService(factory).recordPayment(
                chargeId,
                new BigDecimal("1.00"),
                LocalDate.of(2026, 12, 2),
                "PAYMENT-SERVICE-ALREADY-PAID",
                STAFF_ID
            );

            throw new AssertionError(
                "Payment on a fully paid charge should have been rejected."
            );
        } catch (IllegalStateException exception) {
            check("Charge is already fully paid.".equals(exception.getMessage()),
                "Unexpected rejection: " + exception.getMessage());
        }

        try (Connection connection = factory.openConnection()) {
            StudentCharge charge = new JdbcChargeRepository(connection)
                .findById(chargeId)
                .orElseThrow(() -> new AssertionError("Charge was not found."));

            check(charge.getPayments().size() == 2,
                "Rejected payment changed the number of payments.");

            check(charge.getTotalPaid().compareTo(
                    new BigDecimal("15.00")) == 0,
                "Rejected payment changed the total paid.");

            check(charge.getRemainingAmount().compareTo(BigDecimal.ZERO) == 0,
                "Remaining balance must still be zero.");

            check(charge.isPaid(),
                "Charge must remain fully paid.");
        }

        System.out.println(
            "PASS: payment on a paid charge rejected; payments and balance unchanged."
        );
    }

    private static void testMissingStaffRejected(ConnectionFactory factory) throws Exception {

        int chargeId = createFixtures(factory);
        int missingStaffId = STAFF_ID + 100;

        try {
            try (Connection connection = factory.openConnection()) {
                check(new JdbcStaffRepository(connection)
                        .findById(missingStaffId).isEmpty(),
                    "Missing-staff test ID is already in use.");
            }

            try {
                new JdbcPaymentService(factory).recordPayment(
                    chargeId,
                    new BigDecimal("5.00"),
                    LocalDate.of(2026, 12, 2),
                    "PAYMENT-SERVICE-MISSING-STAFF",
                    missingStaffId
                );

                throw new AssertionError(
                    "Payment with missing processing staff should be rejected."
                );
            } catch (IllegalArgumentException exception) {
                check(("Processing staff not found: " + missingStaffId)
                        .equals(exception.getMessage()),
                    "Unexpected rejection: " + exception.getMessage());
            }

            try (Connection connection = factory.openConnection()) {
                StudentCharge charge = new JdbcChargeRepository(connection)
                    .findById(chargeId)
                    .orElseThrow(() -> new AssertionError(
                        "Charge was not found."
                    ));

                check(charge.getPayments().isEmpty(),
                    "Rejected payment created a payment.");

                check(charge.getTotalPaid().compareTo(BigDecimal.ZERO) == 0,
                    "Total paid must remain zero.");

                check(charge.getRemainingAmount().compareTo(
                        new BigDecimal("15.00")) == 0,
                    "Remaining balance must stay 15.00 MAD.");

                check(!charge.isPaid(),
                    "Charge must remain unpaid.");
            }

            System.out.println(
                "PASS: missing processing staff rejected; charge unchanged."
            );
        } finally {
            cleanup(factory, chargeId);
        }
    }

    private static void testPaymentRollback(ConnectionFactory factory) throws Exception {

        int chargeId = createFixtures(factory);
        AtomicBoolean paymentWasInserted = new AtomicBoolean(false);
        AtomicBoolean rollbackCompleted = new AtomicBoolean(false);
        String failureMessage = "Deliberate payment commit failure.";

        ConnectionFactory failingFactory = new ConnectionFactory() {
            @Override
            public Connection openConnection() throws SQLException {
                Connection real = factory.openConnection();

                return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[] { Connection.class },
                    (proxy, method, args) -> {
                        if (method.getName().equals("commit")) {
                            // Check inside the transaction before forcing failure.
                            try (PreparedStatement statement = real.prepareStatement(
                                    "SELECT COUNT(*) FROM payments WHERE charge_id = ?")) {
                                statement.setInt(1, chargeId);

                                try (var result = statement.executeQuery()) {
                                    if (result.next() && result.getInt(1) == 1) {
                                        paymentWasInserted.set(true);
                                    }
                                }
                            }

                            // Do not call the real commit.
                            throw new SQLException(failureMessage);
                        }

                        try {
                            Object result = method.invoke(real, args);

                            if (method.getName().equals("rollback")) {
                                rollbackCompleted.set(true);
                            }

                            return result;
                        } catch (InvocationTargetException exception) {
                            throw exception.getCause();
                        }
                    }
                );
            }
        };

        try {
            try {
                // Paying the full amount also tests rollback of is_paid.
                new JdbcPaymentService(failingFactory).recordPayment(
                    chargeId,
                    new BigDecimal("15.00"),
                    LocalDate.of(2026, 12, 2),
                    "PAYMENT-SERVICE-ROLLBACK",
                    STAFF_ID
                );

                throw new AssertionError(
                    "The deliberate commit failure should reach the caller."
                );
            } catch (IllegalStateException exception) {
                boolean expectedFailureFound = false;

                for (Throwable cause = exception;
                        cause != null;
                        cause = cause.getCause()) {

                    if (cause instanceof SQLException
                            && failureMessage.equals(cause.getMessage())) {
                        expectedFailureFound = true;
                        break;
                    }
                }

                check(expectedFailureFound,
                    "Expected the deliberate commit failure, but got: " + exception);
            }

            check(paymentWasInserted.get(),
                "The test must fail after the payment was inserted.");

            check(rollbackCompleted.get(),
                "The service did not complete rollback.");

            // Use the normal factory and a fresh connection.
            try (Connection connection = factory.openConnection()) {
                StudentCharge charge = new JdbcChargeRepository(connection)
                    .findById(chargeId)
                    .orElseThrow(() -> new AssertionError(
                        "Charge was not found after rollback."
                    ));

                check(charge.getPayments().isEmpty(),
                    "Rolled-back payment still exists.");

                check(charge.getTotalPaid().compareTo(BigDecimal.ZERO) == 0,
                    "Total paid must remain zero.");

                check(charge.getRemainingAmount().compareTo(
                        new BigDecimal("15.00")) == 0,
                    "Remaining balance must remain 15.00 MAD.");

                check(!charge.isPaid(),
                    "Charge must remain unpaid.");

                // Check the stored flag directly as well.
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT is_paid FROM student_charges WHERE id = ?")) {
                    statement.setInt(1, chargeId);

                    try (var result = statement.executeQuery()) {
                        check(result.next(), "Charge row was not found.");
                        check(!result.getBoolean("is_paid"),
                            "Stored paid flag was not rolled back.");
                    }
                }
            }

            System.out.println(
                "PASS: commit failure rolled back the payment and paid status; "
                    + "15.00 MAD remains unpaid."
            );
        } finally {
            cleanup(factory, chargeId);
        }
    }

    private static void testConcurrentPayments(ConnectionFactory factory) throws Exception {

        int chargeId = createFixtures(factory);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {
            try (var executor = Executors.newFixedThreadPool(2)) {
                var first = executor.submit(() -> attemptConcurrentPayment(
                    factory, chargeId, "PAYMENT-CONCURRENT-001", ready, start
                ));

                var second = executor.submit(() -> attemptConcurrentPayment(
                    factory, chargeId, "PAYMENT-CONCURRENT-002", ready, start
                ));

                try {
                    check(ready.await(10, TimeUnit.SECONDS),
                        "Both payment tasks did not become ready.");

                    start.countDown();

                    boolean firstSucceeded = first.get(30, TimeUnit.SECONDS);
                    boolean secondSucceeded = second.get(30, TimeUnit.SECONDS);

                    check(firstSucceeded != secondSucceeded,
                        "Expected exactly one success and one overpayment rejection.");
                } finally {
                    start.countDown();
                    first.cancel(true);
                    second.cancel(true);
                }
            }

            try (Connection connection = factory.openConnection()) {
                StudentCharge charge = new JdbcChargeRepository(connection)
                    .findById(chargeId)
                    .orElseThrow(() -> new AssertionError(
                        "Charge was not found."
                    ));

                check(charge.getPayments().size() == 1,
                    "Concurrent requests must create exactly one payment.");

                Payment payment = charge.getPayments().get(0);

                check(payment.getId() != null && payment.getId() > 0,
                    "Stored payment must have a generated ID.");

                check(payment.getAmount().compareTo(
                        new BigDecimal("10.00")) == 0,
                    "Stored payment should be 10.00 MAD.");

                check(charge.getTotalPaid().compareTo(
                        new BigDecimal("10.00")) == 0,
                    "Total paid should be 10.00 MAD.");

                check(charge.getRemainingAmount().compareTo(
                        new BigDecimal("5.00")) == 0,
                    "Remaining balance should be 5.00 MAD.");

                check(!charge.isPaid(),
                    "Charge must remain partially paid.");
            }

            System.out.println(
                "PASS: concurrent payments produced one success, "
                    + "one overpayment rejection, and one stored payment."
            );
        } finally {
            cleanup(factory, chargeId);
        }
    }

    private static boolean attemptConcurrentPayment(
            ConnectionFactory factory,
            int chargeId,
            String receiptReference,
            CountDownLatch ready,
            CountDownLatch start) throws Exception {

        ready.countDown();

        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("Payment start signal timed out.");
        }

        try {
            new JdbcPaymentService(factory).recordPayment(
                chargeId,
                new BigDecimal("10.00"),
                LocalDate.of(2026, 12, 2),
                receiptReference,
                STAFF_ID
            );

            return true;
        } catch (IllegalArgumentException exception) {
            if ("Payment exceeds the remaining amount."
                    .equals(exception.getMessage())) {
                return false;
            }

            // Unexpected failures must fail the test.
            throw exception;
        }
    }

    private static void testMoneyValidation() {
        Student student = new Student(
            "Money Test Student", true, "money-test@example.com", STUDENT_ID
        );
        Staff staff = new Staff("Money Test Staff", STAFF_ID);

        Item item = new Item(
            ItemType.LAPTOP,
            ITEM_ID,
            "Money Test Laptop",
            ItemCondition.GOOD,
            "Test Shelf",
            ItemStatus.ON_LOAN
        );

        Loan loan = new Loan(
            LOAN_ID, student, item, staff, LocalDate.of(2026, 11, 1)
        );
        LocalDate paymentDate = LocalDate.of(2026, 12, 2);

        String[] accepted = {
            "0.01",
            "5",
            "5.00",
            "5.000",
            "9999999999.99"
        };

        for (String value : accepted) {
            BigDecimal amount = new BigDecimal(value);
            BigDecimal expected = amount.setScale(
                2, java.math.RoundingMode.UNNECESSARY
            );

            Payment newPayment = new Payment(
                amount, paymentDate, "MONEY-TEST", staff
            );
            Payment restoredPayment = new Payment(
                amount, paymentDate, "MONEY-TEST", staff, 1
            );

            StudentCharge newCharge = new StudentCharge(
                loan, ChargeType.LATE_FEE, amount, "Money validation test."
            );
            StudentCharge restoredCharge = new StudentCharge(
                1, loan, ChargeType.LATE_FEE, amount, "Money validation test."
            );

            // BigDecimal.equals checks both value and scale.
            check(expected.equals(newPayment.getAmount()),
                "New payment did not preserve/normalize " + value);
            check(expected.equals(restoredPayment.getAmount()),
                "Restored payment did not preserve/normalize " + value);
            check(expected.equals(newCharge.getAmount()),
                "New charge did not preserve/normalize " + value);
            check(expected.equals(restoredCharge.getAmount()),
                "Restored charge did not preserve/normalize " + value);
        }

        BigDecimal[] rejected = {
            null,
            new BigDecimal("0"),
            new BigDecimal("-0.01"),
            new BigDecimal("5.001"),
            new BigDecimal("0.001"),
            new BigDecimal("10000000000.00")
        };

        for (BigDecimal amount : rejected) {
            expectInvalidMoney(
                () -> new Payment(
                    amount, paymentDate, "MONEY-TEST", staff
                ),
                "New Payment accepted " + amount
            );

            expectInvalidMoney(
                () -> new Payment(
                    amount, paymentDate, "MONEY-TEST", staff, 1
                ),
                "Restored Payment accepted " + amount
            );

            expectInvalidMoney(
                () -> new StudentCharge(
                    loan, ChargeType.LATE_FEE, amount, "Money validation test."
                ),
                "New StudentCharge accepted " + amount
            );

            expectInvalidMoney(
                () -> new StudentCharge(
                    1, loan, ChargeType.LATE_FEE, amount,
                    "Money validation test."
                ),
                "Restored StudentCharge accepted " + amount
            );
        }

        System.out.println(
            "PASS: both payment and charge constructors enforce money limits "
                + "and precision without rounding."
        );
    }

    private static void expectInvalidMoney(Runnable action, String message) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }

        throw new AssertionError(message);
    }

    private static void testFractionalCentimeRejected(ConnectionFactory factory) throws Exception {

        int chargeId = createFixtures(factory);

        try {
            try {
                new JdbcPaymentService(factory).recordPayment(
                    chargeId,
                    new BigDecimal("5.001"),
                    LocalDate.of(2026, 12, 2),
                    "PAYMENT-SERVICE-INVALID-PRECISION",
                    STAFF_ID
                );

                throw new AssertionError(
                    "A payment containing fractional centimes must be rejected."
                );
            } catch (IllegalArgumentException exception) {
                check(
                    "Payment amount must not contain fractions of a centime."
                        .equals(exception.getMessage()),
                    "Unexpected rejection: " + exception.getMessage()
                );
            }

            // Reload through a separate connection.
            try (Connection connection = factory.openConnection()) {
                StudentCharge charge = new JdbcChargeRepository(connection)
                    .findById(chargeId)
                    .orElseThrow(() -> new AssertionError(
                        "Charge was not found."
                    ));

                check(charge.getPayments().isEmpty(),
                    "Rejected payment was saved.");

                check(charge.getTotalPaid().compareTo(BigDecimal.ZERO) == 0,
                    "Total paid must remain zero.");

                check(charge.getRemainingAmount().compareTo(
                        new BigDecimal("15.00")) == 0,
                    "Remaining balance must stay 15.00 MAD.");

                check(!charge.isPaid(),
                    "Charge must remain unpaid.");
            }

            System.out.println(
                "PASS: fractional-centime payment rejected; "
                    + "no payment saved and charge unchanged."
            );
        } finally {
            cleanup(factory, chargeId);
        }
    }
}