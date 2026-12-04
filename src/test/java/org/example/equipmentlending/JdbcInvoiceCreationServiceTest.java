package org.example.equipmentlending;

import java.lang.reflect.InvocationTargetException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.lang.reflect.Proxy;


import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Invoice;
import org.example.equipmentlending.repository.JdbcInvoiceRepository;
import org.example.equipmentlending.service.JdbcInvoiceCreationService;

public class JdbcInvoiceCreationServiceTest {
    public static void main(String[] args) throws Exception {
        ConnectionFactory factory = new ConnectionFactory();
        int chargeId = JdbcPaymentServiceTest.createFixtures(factory);

        try {
            LocalDate issuedDate = LocalDate.of(2026, 12, 4);
            Invoice created = new JdbcInvoiceCreationService(factory)
                .createInvoice(chargeId, issuedDate);

            check(created.getId() != null && created.getId() > 0,
                "Created invoice must have a generated ID.");
            check(created.getCharge().getId() == chargeId,
                "Created invoice belongs to the wrong charge.");
            check(issuedDate.equals(created.getIssuedDate()), "Wrong issue date.");
            check(!created.isSent() && created.getLastSendAttemptAt() == null,
                "Creating an invoice must leave it unsent with no send attempt.");

            // A separate connection can see the invoice only after it is committed.
            try (Connection connection = factory.openConnection()) {
                Invoice stored = new JdbcInvoiceRepository(connection)
                    .findByChargeId(chargeId)
                    .orElseThrow(() -> new AssertionError("Invoice was not committed."));

                check(created.getId().equals(stored.getId()), "Wrong stored invoice ID.");
                check(issuedDate.equals(stored.getIssuedDate()), "Wrong stored issue date.");
                check(!stored.isSent() && stored.getLastSendAttemptAt() == null,
                    "Stored invoice should be unsent with no send attempt.");
            }
            // Give the existing invoice a sent status and a known attempt time.
            LocalDateTime attempt = issuedDate.atTime(10, 30);
            try (Connection connection = factory.openConnection()) {
                connection.setAutoCommit(false);
                try {
                    created.recordSendAttempt(attempt);
                    created.markAsSent();
                    new JdbcInvoiceRepository(connection).save(created);
                    connection.commit();
                } catch (Exception failure) {
                    connection.rollback();
                    throw failure;
                }
            }

            // A different requested date makes an accidental overwrite visible.
            Invoice repeated = new JdbcInvoiceCreationService(factory)
                .createInvoice(chargeId, issuedDate.plusDays(1));

            check(created.getId().equals(repeated.getId()), "Repeat request returned a different invoice.");
            check(issuedDate.equals(repeated.getIssuedDate()), "Repeat request changed the issue date.");
            check(repeated.isSent(), "Repeat request cleared the sent status.");
            check(attempt.equals(repeated.getLastSendAttemptAt()), "Repeat request changed the send timestamp.");

            try (Connection connection = factory.openConnection()) {
                Invoice stored = new JdbcInvoiceRepository(connection).findByChargeId(chargeId)
                    .orElseThrow(() -> new AssertionError("Original invoice disappeared."));

                check(created.getId().equals(stored.getId()), "Stored invoice was replaced.");
                check(issuedDate.equals(stored.getIssuedDate()), "Stored issue date changed.");
                check(stored.isSent() && attempt.equals(stored.getLastSendAttemptAt()),
                    "Stored send history changed.");
            }

            System.out.println("PASS: repeat creation preserved the invoice ID, issue date, and send history.");
        } finally {
            JdbcPaymentServiceTest.cleanup(factory, chargeId);
        }
        testConcurrentCreation(factory);
        System.out.println("PASS: first request committed one unsent invoice with a generated ID.");
    }

    private static void testConcurrentCreation(ConnectionFactory factory) throws Exception {
        int chargeId = JdbcPaymentServiceTest.createFixtures(factory);
        try {
            LocalDate dateA = LocalDate.of(2026, 12, 4);
            LocalDate dateB = dateA.plusDays(1);
            CountDownLatch atChargeLock = new CountDownLatch(2);
            ConnectionFactory coordinated = coordinateChargeLock(factory, atChargeLock);

            try (Connection connection = factory.openConnection()) {
                check(new JdbcInvoiceRepository(connection).findByChargeId(chargeId).isEmpty(),
                    "Test setup: charge already has an invoice.");
            }

            Invoice first;
            Invoice second;
            try (var executor = Executors.newFixedThreadPool(2)) {
                var requestA = executor.submit(() ->
                    new JdbcInvoiceCreationService(coordinated).createInvoice(chargeId, dateA));
                var requestB = executor.submit(() ->
                    new JdbcInvoiceCreationService(coordinated).createInvoice(chargeId, dateB));

                // A duplicate-key error or any other worker failure must fail the test.
                first = requestA.get(30, TimeUnit.SECONDS);
                second = requestB.get(30, TimeUnit.SECONDS);
            }

            check(atChargeLock.getCount() == 0, "Both requests must reach the charge lock.");
            check(first.getId() != null && first.getId() > 0, "Expected a generated invoice ID.");
            check(first.getId().equals(second.getId()), "Requests returned different invoices.");
            check(first.getCharge().getId() == chargeId && second.getCharge().getId() == chargeId,
                "A request returned an invoice for the wrong charge.");

            LocalDate winningDate = first.getIssuedDate();
            check(dateA.equals(winningDate) || dateB.equals(winningDate),
                "Issue date must come from one of the two requests.");
            check(winningDate.equals(second.getIssuedDate()),
                "The second caller received a different issue date.");

            try (Connection connection = factory.openConnection()) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT COUNT(*) FROM invoices WHERE charge_id = ?")) {
                    statement.setInt(1, chargeId);
                    try (ResultSet rows = statement.executeQuery()) {
                        check(rows.next() && rows.getInt(1) == 1,
                            "Expected exactly one committed invoice for this charge.");
                    }
                }

                Invoice stored = new JdbcInvoiceRepository(connection).findByChargeId(chargeId)
                    .orElseThrow(() -> new AssertionError("Committed invoice was not found."));
                check(first.getId().equals(stored.getId()), "Stored invoice ID differs.");
                check(winningDate.equals(stored.getIssuedDate()), "Stored issue date differs.");
                check(!stored.isSent() && stored.getLastSendAttemptAt() == null,
                    "Concurrent creation should leave the invoice unsent with no send attempt.");
            }
        } finally {
            JdbcPaymentServiceTest.cleanup(factory, chargeId);
        }

        System.out.println("PASS: concurrent creation returned the same invoice to both "
            + "callers and committed exactly one unsent invoice.");
    }

    private static ConnectionFactory coordinateChargeLock(ConnectionFactory factory, CountDownLatch atChargeLock) {
        return new ConnectionFactory() {
            @Override
            public Connection openConnection() throws SQLException {
                Connection real = factory.openConnection();

                return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[] { Connection.class },
                    (proxy, method, args) -> {
                        if (method.getName().equals("prepareStatement")
                                && args != null && args.length > 0
                                && args[0] instanceof String sql) {
                            String normalized = sql.replace("`", "")
                                .replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);

                            if (normalized.contains("from student_charges ")
                                    && normalized.contains("for update")) {
                                atChargeLock.countDown();
                                try {
                                    if (!atChargeLock.await(10, TimeUnit.SECONDS)) {
                                        throw new SQLException(
                                            "Both requests did not reach the charge lock.");
                                    }
                                } catch (InterruptedException interrupted) {
                                    Thread.currentThread().interrupt();
                                    throw new SQLException("Charge-lock wait interrupted.", interrupted);
                                }
                            }
                        }

                        try {
                            return method.invoke(real, args);
                        } catch (InvocationTargetException failure) {
                            throw failure.getCause();
                        }
                    });
            }
        };
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}