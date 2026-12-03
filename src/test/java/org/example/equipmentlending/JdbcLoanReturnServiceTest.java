package org.example.equipmentlending;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.time.LocalDate;

import java.math.BigDecimal;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import java.util.Locale;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.*;
import org.example.equipmentlending.repository.*;
import org.example.equipmentlending.service.JdbcItemRepairService;
import org.example.equipmentlending.service.JdbcLoanLossService;
import org.example.equipmentlending.service.JdbcLoanRegistrationService;
import org.example.equipmentlending.service.JdbcLoanReturnService;

public class JdbcLoanReturnServiceTest {
    private static final int STUDENT_ID = 2_000_000_110;
    private static final int STAFF_ID = 2_000_000_111;
    private static final int ITEM_ID = 2_000_000_112;
    private static final int LOAN_ID = 2_000_000_113;

    private static final LocalDate BORROW_DATE = LocalDate.of(2026, 11, 1);

    private static final LocalDate RETURN_DATE = BORROW_DATE.plusDays(3);

    public static void main(String[] args) throws Exception {
        ConnectionFactory factory = new ConnectionFactory();

        createFixtures(factory);

        try {
            JdbcLoanReturnService service = new JdbcLoanReturnService(factory);

            Loan returned = service.returnLoan(
                    LOAN_ID,
                    MemberType.STUDENT,
                    STUDENT_ID,
                    STAFF_ID,
                    RETURN_DATE,
                    ItemCondition.GOOD,
                    "Returned in good condition.");

            check(returned.getId() == LOAN_ID,
                    "Service returned the wrong loan.");

            check(returned.getStatus() == LoanStatus.RETURNED,
                    "Returned object should have RETURNED status.");

            // A fresh connection verifies that the service committed.
            try (Connection connection = factory.openConnection()) {
                JdbcLoanRepository loans = new JdbcLoanRepository(connection);
                JdbcItemRepository items = new JdbcItemRepository(connection);
                JdbcChargeRepository charges = new JdbcChargeRepository(connection);

                Loan stored = loans.findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Loan was not found after returning it."));

                check(stored.getStatus() == LoanStatus.RETURNED,
                        "Returned status was not committed.");

                check(RETURN_DATE.equals(stored.getReturnDate()),
                        "Wrong return date.");

                check(stored.getReturnCondition() == ItemCondition.GOOD,
                        "Wrong return condition.");

                check(
                        "Returned in good condition."
                                .equals(stored.getReturnDescription()),
                        "Wrong return description.");

                check(stored.getReturnedBy() instanceof Student,
                        "Returner should be a student.");

                check(stored.getReturnedBy().getId() == STUDENT_ID,
                        "Wrong returning student.");

                check(stored.getReturnProcessedBy() != null,
                        "Processing staff was not restored.");

                check(stored.getReturnProcessedBy().getId() == STAFF_ID,
                        "Wrong processing staff.");

                Item storedItem = items.findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(storedItem.getStatus() == ItemStatus.IN_STOCK,
                        "Item should be back in stock.");

                check(storedItem.isAvailable(),
                        "Item returned in good condition should be available.");

                check(charges.findByStudentId(STUDENT_ID).isEmpty(),
                        "An on-time return should not create a charge.");
            }

            System.out.println(
                    "PASS: on-time return committed the loan and item changes.");
            System.out.println(
                    "PASS: return details were restored correctly.");
            System.out.println(
                    "PASS: no late fee was created.");
        } finally {
            cleanup(factory);
        }
        System.out.println("PASS: on-time test data cleaned up.");

        testLateReturn(factory);
        testReturnOnDueDate(factory);
        testWrongStudentReturn(factory);
        testRepeatedReturn(factory);
        testStaffReturn(factory);
        testTeacherReturn(factory);
        testReturnBeforeBorrowDate(factory);
        testReturnRollback(factory);
        testConcurrentReturns(factory);
        testDamagedReturn(factory);
        testRepairPreservesReturnHistory(factory);
        testRepairRejectsInvalidStates(factory);
        testRepairRejectsMissingStaff(factory);
        testRepairRollback(factory);
        testConcurrentRepairs(factory);
        testLossOnDueDate(factory);
        testLossThreeDaysLate(factory);
        testRepeatedLossRejected(factory);
        testLossRollback(factory);
        testConcurrentReturnAndLoss(factory);
        testLossBeforeBorrowDate(factory);
        testLossMissingStaffRejected(factory);

        System.out.println("PASS: test data cleaned up.");
        System.out.println("All loan return tests passed.");
    }

    private static void createFixtures(ConnectionFactory factory)
            throws Exception {

        try (Connection connection = factory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                JdbcStudentRepository students = new JdbcStudentRepository(connection);
                JdbcStaffRepository staff = new JdbcStaffRepository(connection);
                JdbcItemRepository items = new JdbcItemRepository(connection);
                JdbcLoanRepository loans = new JdbcLoanRepository(connection);

                check(students.findById(STUDENT_ID).isEmpty(),
                        "Test student ID is already in use.");
                check(staff.findById(STAFF_ID).isEmpty(),
                        "Test staff ID is already in use.");
                check(items.findById(ITEM_ID).isEmpty(),
                        "Test item ID is already in use.");
                check(loans.findById(LOAN_ID).isEmpty(),
                        "Test loan ID is already in use.");

                Student student = new Student(
                        "Return Test Student",
                        true,
                        "return-test@example.com",
                        STUDENT_ID);

                Staff processor = new Staff("Return Test Staff", STAFF_ID);

                Item item = new Item(
                        ItemType.LAPTOP,
                        ITEM_ID,
                        "Return Test Laptop",
                        ItemCondition.GOOD,
                        "Test Shelf",
                        ItemStatus.ON_LOAN);

                Loan loan = new Loan(
                        LOAN_ID,
                        student,
                        item,
                        processor,
                        BORROW_DATE);

                students.save(student);
                staff.save(processor);
                items.save(item);
                loans.insert(loan);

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
    }

    private static void cleanup(ConnectionFactory factory)
            throws Exception {

        try (Connection connection = factory.openConnection()) {
            connection.setAutoCommit(false);

            try {
                int studentMemberId = readMemberId(
                        connection,
                        "SELECT member_id FROM students WHERE id = ?",
                        STUDENT_ID);

                int staffMemberId = readMemberId(
                        connection,
                        "SELECT member_id FROM staff WHERE id = ?",
                        STAFF_ID);

                // Remove any charge created by a faulty return implementation.
                executeDelete(connection,
                        "DELETE FROM student_charges WHERE loan_id = ?",
                        LOAN_ID);

                executeDelete(connection,
                        "DELETE FROM loans WHERE id = ?", LOAN_ID);

                executeDelete(connection,
                        "DELETE FROM items WHERE id = ?", ITEM_ID);

                executeDelete(connection,
                        "DELETE FROM students WHERE id = ?", STUDENT_ID);

                executeDelete(connection,
                        "DELETE FROM staff WHERE id = ?", STAFF_ID);

                executeDelete(connection,
                        "DELETE FROM members WHERE id = ?", studentMemberId);

                executeDelete(connection,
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
    }

    private static int readMemberId(
            Connection connection, String sql, int personId)
            throws Exception {

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, personId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new AssertionError(
                            "Test person not found during cleanup: " + personId);
                }
                return result.getInt("member_id");
            }
        }
    }

    private static void executeDelete(
            Connection connection, String sql, int id)
            throws Exception {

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

    private static void testLateReturn(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            LocalDate dueDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                dueDate = loan.getDueDate();
            }

            LocalDate lateReturnDate = dueDate.plusDays(3);

            JdbcLoanReturnService service = new JdbcLoanReturnService(factory);

            service.returnLoan(
                    LOAN_ID,
                    MemberType.STUDENT,
                    STUDENT_ID,
                    STAFF_ID,
                    lateReturnDate,
                    ItemCondition.GOOD,
                    "Returned three days late.");

            // Verify committed data using a fresh connection.
            try (Connection connection = factory.openConnection()) {
                JdbcLoanRepository loans = new JdbcLoanRepository(connection);
                JdbcItemRepository items = new JdbcItemRepository(connection);
                JdbcChargeRepository charges = new JdbcChargeRepository(connection);

                Loan storedLoan = loans.findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."));

                check(storedLoan.getStatus() == LoanStatus.RETURNED,
                        "Late-returned loan should have RETURNED status.");

                check(lateReturnDate.equals(storedLoan.getReturnDate()),
                        "Late return date was not saved.");

                Item storedItem = items.findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(storedItem.getStatus() == ItemStatus.IN_STOCK,
                        "Late-returned item should be back in stock.");

                check(storedItem.isAvailable(),
                        "Item returned in good condition should be available.");

                var storedCharges = charges.findByStudentId(STUDENT_ID);

                check(storedCharges.size() == 1,
                        "Expected exactly one late-return charge.");

                StudentCharge charge = storedCharges.get(0);

                check(charge.getId() != null && charge.getId() > 0,
                        "Late fee should have a generated ID.");

                check(charge.getLoan().getId() == LOAN_ID,
                        "Late fee references the wrong loan.");

                check(charge.getChargeType() == ChargeType.LATE_FEE,
                        "Charge should be a late fee.");

                check(
                        new BigDecimal("15.00").compareTo(charge.getAmount()) == 0,
                        "Three late days should cost 15.00 MAD.");

                check(!charge.isPaid(),
                        "New late fee should be unpaid.");

                check(charge.getPayments().isEmpty(),
                        "New late fee should have no payments.");

                check(
                        new BigDecimal("15.00")
                                .compareTo(charge.getRemainingAmount()) == 0,
                        "Remaining balance should be 15.00 MAD.");

                check(
                        "Late return: 3 day(s) at 5.00 MAD per day."
                                .equals(charge.getDescription()),
                        "Wrong late-fee description.");
            }

            System.out.println(
                    "PASS: three-day late return created one unpaid 15.00 MAD charge.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testReturnOnDueDate(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            LocalDate dueDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                dueDate = loan.getDueDate();
            }

            new JdbcLoanReturnService(factory).returnLoan(
                    LOAN_ID,
                    MemberType.STUDENT,
                    STUDENT_ID,
                    STAFF_ID,
                    dueDate,
                    ItemCondition.GOOD,
                    "Returned on the due date.");

            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."));

                check(stored.getStatus() == LoanStatus.RETURNED,
                        "Loan should be returned.");

                check(dueDate.equals(stored.getReturnDate()),
                        "Return date should equal the due date.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(item.getStatus() == ItemStatus.IN_STOCK,
                        "Item should be back in stock.");

                check(item.isAvailable(),
                        "Item returned in good condition should be available.");

                check(
                        new JdbcChargeRepository(connection)
                                .findByStudentId(STUDENT_ID).isEmpty(),
                        "Returning on the due date must not create a charge.");
            }

            System.out.println(
                    "PASS: return on the due date created no charge.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testWrongStudentReturn(ConnectionFactory factory) throws Exception {

        final int otherStudentId = 2_000_000_114;
        Integer otherMemberId = null;

        createFixtures(factory);

        try {
            // Create a real second student so rejection tests authorization,
            // rather than a missing student.
            try (Connection connection = factory.openConnection()) {
                connection.setAutoCommit(false);

                try {
                    JdbcStudentRepository students = new JdbcStudentRepository(connection);

                    check(students.findById(otherStudentId).isEmpty(),
                            "Second test student ID is already in use.");

                    students.save(new Student(
                            "Other Return Test Student",
                            true,
                            "other-return-test@example.com",
                            otherStudentId));

                    int memberId = readMemberId(
                            connection,
                            "SELECT member_id FROM students WHERE id = ?",
                            otherStudentId);

                    connection.commit();
                    otherMemberId = memberId;
                } catch (Exception | AssertionError failure) {
                    try {
                        connection.rollback();
                    } catch (Exception rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                    throw failure;
                }
            }

            LocalDate attemptedReturnDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                // A late date also checks that rejection creates no fee.
                attemptedReturnDate = loan.getDueDate().plusDays(3);
            }

            boolean rejected = false;

            try {
                new JdbcLoanReturnService(factory).returnLoan(
                        LOAN_ID,
                        MemberType.STUDENT,
                        otherStudentId,
                        STAFF_ID,
                        attemptedReturnDate,
                        ItemCondition.GOOD,
                        "Attempted return by another student.");
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }

            check(rejected,
                    "A different student must not be allowed to return the loan.");

            // Verify that the rejected operation changed nothing.
            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Loan disappeared after the rejected return."));

                check(stored.getStatus() == LoanStatus.ACTIVE,
                        "Rejected return changed the loan status.");

                check(stored.getReturnedBy() == null,
                        "Rejected return saved a returner.");

                check(stored.getReturnProcessedBy() == null,
                        "Rejected return saved processing staff.");

                check(stored.getReturnDate() == null,
                        "Rejected return saved a return date.");

                check(stored.getReturnCondition() == null,
                        "Rejected return saved a return condition.");

                check(stored.getReturnDescription() == null,
                        "Rejected return saved a description.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test item was not found."));

                check(item.getStatus() == ItemStatus.ON_LOAN,
                        "Rejected return changed the item status.");

                JdbcChargeRepository charges = new JdbcChargeRepository(connection);

                check(charges.findByStudentId(STUDENT_ID).isEmpty(),
                        "Rejected return created a charge for the borrower.");

                check(charges.findByStudentId(otherStudentId).isEmpty(),
                        "Rejected return created a charge for the other student.");
            }

            System.out.println(
                    "PASS: another student's return was rejected without changing data.");
        } finally {
            // Clean up the original fixtures first.
            try {
                cleanup(factory);
            } finally {
                // Only delete the second student if this test created it.
                if (otherMemberId != null) {
                    try (Connection connection = factory.openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                            executeDelete(
                                    connection,
                                    "DELETE FROM students WHERE id = ?",
                                    otherStudentId);

                            executeDelete(
                                    connection,
                                    "DELETE FROM members WHERE id = ?",
                                    otherMemberId);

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
                }
            }
        }
    }

    private static void testRepeatedReturn(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            LocalDate firstReturnDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                firstReturnDate = loan.getDueDate().plusDays(3);
            }

            JdbcLoanReturnService service = new JdbcLoanReturnService(factory);

            service.returnLoan(
                    LOAN_ID,
                    MemberType.STUDENT,
                    STUDENT_ID,
                    STAFF_ID,
                    firstReturnDate,
                    ItemCondition.GOOD,
                    "First successful return.");

            int originalChargeId;

            try (Connection connection = factory.openConnection()) {
                var charges = new JdbcChargeRepository(connection)
                        .findByStudentId(STUDENT_ID);

                check(charges.size() == 1,
                        "First return should create exactly one charge.");

                originalChargeId = charges.get(0).getId();
            }

            boolean rejected = false;

            try {
                service.returnLoan(
                        LOAN_ID,
                        MemberType.STUDENT,
                        STUDENT_ID,
                        STAFF_ID,
                        firstReturnDate.plusDays(2),
                        ItemCondition.GOOD,
                        "Second return attempt.");
            } catch (IllegalStateException expected) {
                // Check the business rejection, not an unrelated database failure.
                check(
                        "Item is not on loan so it cannot be returned."
                                .equals(expected.getMessage()),
                        "Unexpected rejection: " + expected.getMessage());
                rejected = true;
            }

            check(rejected,
                    "Returning the same loan twice should fail.");

            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."));

                check(stored.getStatus() == LoanStatus.RETURNED,
                        "Loan should remain returned.");

                check(firstReturnDate.equals(stored.getReturnDate()),
                        "Second attempt changed the original return date.");

                check(
                        "First successful return."
                                .equals(stored.getReturnDescription()),
                        "Second attempt changed the original description.");

                check(stored.getReturnedBy() instanceof Student,
                        "Original returner should remain a student.");

                check(stored.getReturnedBy().getId() == STUDENT_ID,
                        "Second attempt changed the returning student.");

                check(stored.getReturnProcessedBy().getId() == STAFF_ID,
                        "Second attempt changed the processing staff.");

                check(stored.getReturnCondition() == ItemCondition.GOOD,
                        "Second attempt changed the return condition.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(item.getStatus() == ItemStatus.IN_STOCK,
                        "Item should remain in stock.");

                check(item.isAvailable(),
                        "Item should remain available.");

                var charges = new JdbcChargeRepository(connection)
                        .findByStudentId(STUDENT_ID);

                check(charges.size() == 1,
                        "Repeated return created a duplicate charge.");

                StudentCharge charge = charges.get(0);

                check(charge.getId() == originalChargeId,
                        "Repeated return replaced the original charge.");

                check(charge.getChargeType() == ChargeType.LATE_FEE,
                        "Original charge should remain a late fee.");

                check(
                        new BigDecimal("15.00").compareTo(charge.getAmount()) == 0,
                        "Original late fee should remain 15.00 MAD.");

                check(!charge.isPaid(),
                        "Original late fee should remain unpaid.");
            }

            System.out.println(
                    "PASS: repeated return rejected; original details and single fee preserved.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testStaffReturn(ConnectionFactory factory) throws Exception {

        final int returningStaffId = 2_000_000_115;
        Integer returningStaffMemberId = null;

        createFixtures(factory);

        try {
            try (Connection connection = factory.openConnection()) {
                connection.setAutoCommit(false);

                try {
                    JdbcStaffRepository staff = new JdbcStaffRepository(connection);

                    check(staff.findById(returningStaffId).isEmpty(),
                            "Returning staff test ID is already in use.");

                    staff.save(new Staff(
                            "Returning Test Staff",
                            returningStaffId));

                    int memberId = readMemberId(
                            connection,
                            "SELECT member_id FROM staff WHERE id = ?",
                            returningStaffId);

                    connection.commit();
                    returningStaffMemberId = memberId;
                } catch (Exception | AssertionError failure) {
                    try {
                        connection.rollback();
                    } catch (Exception rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                    throw failure;
                }
            }

            new JdbcLoanReturnService(factory).returnLoan(
                    LOAN_ID,
                    MemberType.STAFF,
                    returningStaffId,
                    STAFF_ID,
                    RETURN_DATE,
                    ItemCondition.GOOD,
                    "Returned by staff on behalf of the student.");

            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."));

                check(stored.getStatus() == LoanStatus.RETURNED,
                        "Staff return should close the loan as returned.");

                check(stored.getStudent().getId() == STUDENT_ID,
                        "Staff return changed the borrower.");

                check(stored.getReturnedBy() instanceof Staff,
                        "Returner should be restored as Staff.");

                check(stored.getReturnedBy().getId() == returningStaffId,
                        "Wrong returning staff member.");

                check(stored.getReturnProcessedBy() != null,
                        "Processing staff was not restored.");

                check(stored.getReturnProcessedBy().getId() == STAFF_ID,
                        "Returner and processor were mixed up.");

                check(RETURN_DATE.equals(stored.getReturnDate()),
                        "Wrong return date.");

                check(stored.getReturnCondition() == ItemCondition.GOOD,
                        "Wrong return condition.");

                check(
                        "Returned by staff on behalf of the student."
                                .equals(stored.getReturnDescription()),
                        "Wrong return description.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(item.getStatus() == ItemStatus.IN_STOCK,
                        "Item should be back in stock.");

                check(item.isAvailable(),
                        "Item returned in good condition should be available.");

                check(
                        new JdbcChargeRepository(connection)
                                .findByStudentId(STUDENT_ID).isEmpty(),
                        "On-time staff return should not create a charge.");
            }

            System.out.println(
                    "PASS: staff return accepted; returner and processor saved separately.");
        } finally {
            try {
                cleanup(factory);
            } finally {
                if (returningStaffMemberId != null) {
                    try (Connection connection = factory.openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                            executeDelete(
                                    connection,
                                    "DELETE FROM staff WHERE id = ?",
                                    returningStaffId);

                            executeDelete(
                                    connection,
                                    "DELETE FROM members WHERE id = ?",
                                    returningStaffMemberId);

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
                }
            }
        }
    }

    private static void testTeacherReturn(ConnectionFactory factory) throws Exception {

        final int teacherId = 2_000_000_116;
        Integer teacherMemberId = null;

        createFixtures(factory);

        try {
            try (Connection connection = factory.openConnection()) {
                connection.setAutoCommit(false);

                try {
                    JdbcTeacherRepository teachers = new JdbcTeacherRepository(connection);

                    check(teachers.findById(teacherId).isEmpty(),
                            "Test teacher ID is already in use.");

                    teachers.save(new Teacher(
                            "Returning Test Teacher",
                            teacherId));

                    int memberId = readMemberId(
                            connection,
                            "SELECT member_id FROM teachers WHERE id = ?",
                            teacherId);

                    connection.commit();
                    teacherMemberId = memberId;
                } catch (Exception | AssertionError failure) {
                    try {
                        connection.rollback();
                    } catch (Exception rollbackFailure) {
                        failure.addSuppressed(rollbackFailure);
                    }
                    throw failure;
                }
            }

            new JdbcLoanReturnService(factory).returnLoan(
                    LOAN_ID,
                    MemberType.TEACHER,
                    teacherId,
                    STAFF_ID,
                    RETURN_DATE,
                    ItemCondition.GOOD,
                    "Returned by a teacher on behalf of the student.");

            // Verify committed data through a fresh connection.
            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."));

                check(stored.getStatus() == LoanStatus.RETURNED,
                        "Teacher return should close the loan as returned.");

                check(stored.getStudent().getId() == STUDENT_ID,
                        "Teacher return changed the borrower.");

                check(stored.getReturnedBy() instanceof Teacher,
                        "Returner should be restored as Teacher.");

                check(stored.getReturnedBy().getId() == teacherId,
                        "Wrong returning teacher.");

                check(stored.getReturnProcessedBy() != null,
                        "Processing staff was not restored.");

                check(stored.getReturnProcessedBy().getId() == STAFF_ID,
                        "Wrong processing staff.");

                check(RETURN_DATE.equals(stored.getReturnDate()),
                        "Wrong return date.");

                check(stored.getReturnCondition() == ItemCondition.GOOD,
                        "Wrong return condition.");

                check(
                        "Returned by a teacher on behalf of the student."
                                .equals(stored.getReturnDescription()),
                        "Wrong return description.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."));

                check(item.getStatus() == ItemStatus.IN_STOCK,
                        "Item should be back in stock.");

                check(item.isAvailable(),
                        "Item returned in good condition should be available.");

                check(
                        new JdbcChargeRepository(connection)
                                .findByStudentId(STUDENT_ID).isEmpty(),
                        "On-time teacher return should not create a charge.");
            }

            System.out.println(
                    "PASS: teacher return accepted; borrower and processing staff preserved.");
        } finally {
            try {
                cleanup(factory);
            } finally {
                // Only remove the teacher if this test created it.
                if (teacherMemberId != null) {
                    try (Connection connection = factory.openConnection()) {
                        connection.setAutoCommit(false);

                        try {
                            executeDelete(
                                    connection,
                                    "DELETE FROM teachers WHERE id = ?",
                                    teacherId);

                            executeDelete(
                                    connection,
                                    "DELETE FROM members WHERE id = ?",
                                    teacherMemberId);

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
                }
            }
        }
    }

    private static void testReturnBeforeBorrowDate(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            LocalDate invalidReturnDate = BORROW_DATE.minusDays(1);
            boolean rejected = false;

            try {
                new JdbcLoanReturnService(factory).returnLoan(
                        LOAN_ID,
                        MemberType.STUDENT,
                        STUDENT_ID,
                        STAFF_ID,
                        invalidReturnDate,
                        ItemCondition.GOOD,
                        "Return dated before borrowing.");
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }

            check(rejected,
                    "A return before the borrowing date must be rejected.");

            // Verify that the rejected return changed nothing.
            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Loan disappeared after the rejected return."));

                check(stored.getStatus() == LoanStatus.ACTIVE,
                        "Rejected return changed the loan status.");

                check(BORROW_DATE.equals(stored.getBorrowDate()),
                        "Rejected return changed the borrowing date.");

                check(stored.getReturnedBy() == null,
                        "Rejected return saved a returner.");

                check(stored.getReturnProcessedBy() == null,
                        "Rejected return saved processing staff.");

                check(stored.getReturnDate() == null,
                        "Rejected return saved a return date.");

                check(stored.getReturnCondition() == null,
                        "Rejected return saved a return condition.");

                check(stored.getReturnDescription() == null,
                        "Rejected return saved a description.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test item was not found."));

                check(item.getStatus() == ItemStatus.ON_LOAN,
                        "Rejected return changed the item status.");

                check(!item.isAvailable(),
                        "Item should remain unavailable while on loan.");

                check(
                        new JdbcChargeRepository(connection)
                                .findByStudentId(STUDENT_ID).isEmpty(),
                        "Rejected return created a charge.");
            }

            System.out.println(
                    "PASS: return before borrowing rejected without changing data.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testLossBeforeBorrowDate(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            try {
                new JdbcLoanLossService(factory).reportLoss(
                    LOAN_ID, STAFF_ID, BORROW_DATE.minusDays(1), "Laptop reported missing.");
                throw new AssertionError("A loss dated before borrowing was accepted.");
            } catch (IllegalArgumentException expected) {
                // The loan and staff exist; only the report date is invalid.
            }

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Loan disappeared after rejection."));
                Item item = new JdbcItemRepository(connection).findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError("Item disappeared after rejection."));

                check(loan.getStatus() == LoanStatus.ACTIVE,
                    "Rejected loss report changed the loan status.");
                check(loan.getLossReportedDate() == null,
                    "Rejected loss report left a loss date.");
                check(item.getStatus() == ItemStatus.ON_LOAN,
                    "Rejected loss report changed the item status.");

                var charges = new JdbcChargeRepository(connection).findByStudentId(STUDENT_ID);
                check(charges.stream().noneMatch(charge -> charge.getLoan().getId() == LOAN_ID),
                    "Rejected loss report created a charge for the loan.");
            }
        } finally {
            cleanup(factory);
        }

        System.out.println("PASS: loss before borrowing rejected without changing data.");
    }

    private static void testReturnRollback(ConnectionFactory factory) throws Exception {
        testItemSaveRollback(factory, false);
    }

    private static void testLossRollback(ConnectionFactory factory) throws Exception {
        testItemSaveRollback(factory, true);
    }

    private static void testItemSaveRollback(ConnectionFactory factory, boolean reportLoss)
            throws Exception {

        createFixtures(factory);

        try {
            LocalDate reportDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                reportDate = loan.getDueDate().plusDays(3);
            }

            AtomicBoolean chargeWritten = new AtomicBoolean(false);
            AtomicBoolean loanWritten = new AtomicBoolean(false);
            AtomicBoolean failureInjected = new AtomicBoolean(false);

            ConnectionFactory failingFactory = new ConnectionFactory() {
                @Override
                public Connection openConnection() throws SQLException {
                    Connection realConnection = factory.openConnection();

                    return (Connection) Proxy.newProxyInstance(
                            Connection.class.getClassLoader(),
                            new Class<?>[] { Connection.class },
                            (connectionProxy, method, args) -> {
                                try {
                                    Object value = method.invoke(realConnection, args);

                                    if (method.getName().equals("prepareStatement")
                                            && args != null
                                            && args.length > 0
                                            && args[0] instanceof String sql
                                            && value instanceof PreparedStatement realStatement) {

                                        String normalized = sql
                                                .replace("`", "")
                                                .strip()
                                                .replaceAll("\\s+", " ")
                                                .toLowerCase(Locale.ROOT);

                                        boolean writesItem = normalized.matches(
                                                "^(insert into|update) items\\b.*");

                                        boolean writesLoan = normalized.matches(
                                                "^(insert into|update) loans\\b.*");

                                        boolean insertsCharge = normalized.matches(
                                                "^insert into student_charges\\b.*");

                                        return Proxy.newProxyInstance(
                                                PreparedStatement.class.getClassLoader(),
                                                new Class<?>[] { PreparedStatement.class },
                                                (statementProxy, statementMethod, statementArgs) -> {
                                                    boolean executingWrite = statementMethod.getName()
                                                            .equals("executeUpdate");

                                                    if (executingWrite && writesItem) {
                                                        failureInjected.set(true);
                                                        throw new SQLException(
                                                                "Deliberate item-save failure.");
                                                    }

                                                    try {
                                                        Object result = statementMethod.invoke(
                                                                realStatement, statementArgs);

                                                        if (executingWrite && insertsCharge) {
                                                            chargeWritten.set(true);
                                                        }

                                                        if (executingWrite && writesLoan) {
                                                            loanWritten.set(true);
                                                        }

                                                        return result;
                                                    } catch (InvocationTargetException failure) {
                                                        throw failure.getCause();
                                                    }
                                                });
                                    }

                                    return value;
                                } catch (InvocationTargetException failure) {
                                    throw failure.getCause();
                                }
                            });
                }
            };

            boolean rejected = false;

            try {
                if (reportLoss) {
                    new JdbcLoanLossService(failingFactory).reportLoss(
                            LOAN_ID, STAFF_ID, reportDate,
                            "Loss report that should be rolled back.");
                } else {
                    new JdbcLoanReturnService(failingFactory).returnLoan(
                            LOAN_ID, MemberType.STUDENT, STUDENT_ID, STAFF_ID,
                            reportDate, ItemCondition.GOOD,
                            "Return that should be rolled back.");
                }
            } catch (IllegalStateException expected) {
                Throwable cause = expected;
                boolean foundDeliberateFailure = false;

                while (cause != null) {
                    if (cause instanceof SQLException
                            && "Deliberate item-save failure."
                                    .equals(cause.getMessage())) {
                        foundDeliberateFailure = true;
                        break;
                    }
                    cause = cause.getCause();
                }

                check(foundDeliberateFailure,
                        "Operation failed for an unexpected reason: " + expected);

                rejected = true;
            }

            check(rejected,
                    "The deliberate item-save failure should reject the return.");

            check(failureInjected.get(),
                    "The test never reached the item-save failure.");

            check(chargeWritten.get(),
                    "The late fee must be written before testing rollback.");

            check(loanWritten.get(),
                    "The loan must be written before testing rollback.");

            // Use the normal factory to inspect committed database state.
            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Loan disappeared after rollback."));

                check(stored.getStatus() == LoanStatus.ACTIVE,
                        "Rollback did not restore the active loan.");

                check(stored.getReturnedBy() == null,
                        "Rollback left a returner on the loan.");

                check(stored.getReturnProcessedBy() == null,
                        "Rollback left processing staff on the loan.");

                check(stored.getReturnDate() == null,
                        "Rollback left a return date.");

                check(stored.getReturnCondition() == null,
                        "Rollback left a return condition.");

                check(stored.getReturnDescription() == null,
                        "Rollback left a return description.");

                Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Item disappeared after rollback."));

                check(item.getStatus() == ItemStatus.ON_LOAN,
                        "Item should remain on loan after rollback.");

                check(!item.isAvailable(),
                        "Item should remain unavailable after rollback.");

                check(
                        new JdbcChargeRepository(connection)
                                .findByStudentId(STUDENT_ID).isEmpty(),
                        "Rollback did not remove the inserted late fee.");
            }

            System.out.println("PASS: item-save failure during "
        + (reportLoss ? "loss reporting" : "return")
        + " left the loan active, the item on loan, and no late fee.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testConcurrentReturnAndLoss(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            LocalDate reportDate;
            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Test loan was not found."));
                reportDate = loan.getDueDate().plusDays(3);
            }

            String returnDescription = "Returned to the equipment desk.";
            String lossDescription = "Reported missing after the lab.";
            CountDownLatch atLock = new CountDownLatch(2);
            ConnectionFactory coordinated = coordinateReturnAttempts(factory, atLock);

            boolean returnWon;
            IllegalStateException lossRejection;

            try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
                Future<Boolean> returnAttempt = executor.submit(() ->
                    attemptConcurrentReturn(coordinated, reportDate, returnDescription));

                Future<IllegalStateException> lossAttempt = executor.submit(() -> {
                    try {
                        new JdbcLoanLossService(coordinated).reportLoss(
                            LOAN_ID, STAFF_ID, reportDate, lossDescription);
                        return null; // Loss was committed.
                    } catch (IllegalStateException failure) {
                        if (failure.getCause() != null) {
                            throw failure; // A database or coordination failure must fail the test.
                        }
                        return failure;
                    }
                });

                returnWon = returnAttempt.get(30, TimeUnit.SECONDS);
                lossRejection = lossAttempt.get(30, TimeUnit.SECONDS);
            }

            check(atLock.getCount() == 0, "Both workers must reach the student lock.");
            boolean lossWon = lossRejection == null;
            check(returnWon != lossWon, "Exactly one of return and loss must succeed.");

            if (returnWon) {
                // Use the normal factory: this single attempt must not wait on a latch.
                try {
                    new JdbcLoanLossService(factory).reportLoss(
                        LOAN_ID, STAFF_ID, reportDate, lossDescription);
                    throw new AssertionError("A returned loan accepted a loss report.");
                } catch (IllegalStateException expected) {
                    check(expected.getCause() == null
                            && expected.getClass() == lossRejection.getClass()
                            && java.util.Objects.equals(expected.getMessage(),
                                                        lossRejection.getMessage()),
                        "Concurrent loss failed for a different reason: " + lossRejection);
                }
            }

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Loan disappeared."));
                Item item = new JdbcItemRepository(connection).findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError("Item disappeared."));

                if (returnWon) {
                    check(loan.getStatus() == LoanStatus.RETURNED, "Expected RETURNED loan.");
                    check(item.getStatus() == ItemStatus.IN_STOCK && item.isAvailable(),
                        "Returned item should be in stock and available.");
                    check(reportDate.equals(loan.getReturnDate()), "Wrong return date.");
                    check(loan.getLossReportedDate() == null, "Rejected loss left a loss date.");
                    check(returnDescription.equals(loan.getReturnDescription()),
                        "Rejected loss overwrote the return description.");
                } else {
                    check(loan.getStatus() == LoanStatus.CLOSED_LOST, "Expected CLOSED_LOST loan.");
                    check(item.getStatus() == ItemStatus.LOST && !item.isAvailable(),
                        "Lost item should be unavailable.");
                    check(reportDate.equals(loan.getLossReportedDate()), "Wrong loss date.");
                    check(loan.getReturnDate() == null, "Rejected return left a return date.");
                    check(lossDescription.equals(loan.getReturnDescription()),
                        "Rejected return overwrote the loss description.");
                }

                var charges = new JdbcChargeRepository(connection).findByStudentId(STUDENT_ID)
                    .stream().filter(charge -> charge.getLoan().getId() == LOAN_ID).toList();

                check(charges.size() == 1, "Expected one charge, found " + charges.size());
                StudentCharge fee = charges.get(0);
                check(fee.getChargeType() == ChargeType.LATE_FEE, "Expected a late fee.");
                check(new BigDecimal("15.00").compareTo(fee.getAmount()) == 0,
                    "Expected 15.00 MAD, found " + fee.getAmount());
                check(!fee.isPaid(), "The late fee should be unpaid.");
            }

            System.out.println("PASS: concurrent return vs. loss: "
                + (returnWon ? "return" : "loss")
                + " won; stored loan, item, and single unpaid fee agree.");
        } finally {
            cleanup(factory);
        }
    }

    private static void testConcurrentReturns(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            LocalDate reportDate;

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection)
                        .findById(LOAN_ID)
                        .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."));

                reportDate = loan.getDueDate().plusDays(3);
            }

            CountDownLatch bothAtStudentLock = new CountDownLatch(2);

            ConnectionFactory coordinatedFactory = coordinateReturnAttempts(factory, bothAtStudentLock);

            try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
                Future<Boolean> first = executor.submit(() -> attemptConcurrentReturn(
                        coordinatedFactory,
                        reportDate,
                        "Concurrent return A."));

                Future<Boolean> second = executor.submit(() -> attemptConcurrentReturn(
                        coordinatedFactory,
                        reportDate,
                        "Concurrent return B."));

                boolean firstSucceeded = first.get(30, TimeUnit.SECONDS);
                boolean secondSucceeded = second.get(30, TimeUnit.SECONDS);

                check(bothAtStudentLock.getCount() == 0,
                        "Both attempts must reach the locking step.");

                check(firstSucceeded != secondSucceeded,
                        "Exactly one return must succeed.");

                String expectedDescription = firstSucceeded
                        ? "Concurrent return A."
                        : "Concurrent return B.";

                // Both attempts have finished. Check committed data.
                try (Connection connection = factory.openConnection()) {
                    Loan stored = new JdbcLoanRepository(connection)
                            .findById(LOAN_ID)
                            .orElseThrow(() -> new AssertionError(
                                    "Returned loan was not found."));

                    check(stored.getStatus() == LoanStatus.RETURNED,
                            "Loan should be returned.");

                    check(reportDate.equals(stored.getReturnDate()),
                            "Wrong committed return date.");

                    check(
                            expectedDescription.equals(stored.getReturnDescription()),
                            "Rejected attempt changed the successful return details.");

                    check(stored.getReturnedBy() instanceof Student,
                            "Returner should be a student.");

                    check(stored.getReturnedBy().getId() == STUDENT_ID,
                            "Wrong returning student.");

                    check(stored.getReturnProcessedBy() != null,
                            "Processing staff was not saved.");

                    check(stored.getReturnProcessedBy().getId() == STAFF_ID,
                            "Wrong processing staff.");

                    Item item = new JdbcItemRepository(connection)
                            .findById(ITEM_ID)
                            .orElseThrow(() -> new AssertionError(
                                    "Returned item was not found."));

                    check(item.getStatus() == ItemStatus.IN_STOCK,
                            "Item should be back in stock.");

                    check(item.isAvailable(),
                            "Item should be available after the successful return.");

                    var charges = new JdbcChargeRepository(connection)
                            .findByStudentId(STUDENT_ID);

                    check(charges.size() == 1,
                            "Concurrent returns should create exactly one charge.");

                    StudentCharge charge = charges.get(0);

                    check(charge.getId() != null && charge.getId() > 0,
                            "Late fee should have a generated ID.");

                    check(charge.getLoan().getId() == LOAN_ID,
                            "Late fee references the wrong loan.");

                    check(charge.getChargeType() == ChargeType.LATE_FEE,
                            "Charge should be a late fee.");

                    check(
                            new BigDecimal("15.00")
                                    .compareTo(charge.getAmount()) == 0,
                            "Expected one 15.00 MAD late fee.");

                    check(!charge.isPaid(),
                            "Late fee should be unpaid.");

                    check(charge.getPayments().isEmpty(),
                            "Late fee should have no payments.");
                }
            }

            System.out.println(
                    "PASS: concurrent returns produced one success, one rejection, and one fee.");
        } finally {
            cleanup(factory);
        }
    }

    private static boolean attemptConcurrentReturn(ConnectionFactory factory, LocalDate returnDate,
            String description) {

        try {
            new JdbcLoanReturnService(factory).returnLoan(
                    LOAN_ID,
                    MemberType.STUDENT,
                    STUDENT_ID,
                    STAFF_ID,
                    returnDate,
                    ItemCondition.GOOD,
                    description);

            return true;
        } catch (IllegalStateException failure) {
            if (!"Item is not on loan so it cannot be returned."
                    .equals(failure.getMessage())
                    || failure.getCause() != null) {
                throw failure;
            }

            return false;
        }
    }

    private static ConnectionFactory coordinateReturnAttempts(ConnectionFactory factory,
            CountDownLatch bothAtStudentLock) {

        return new ConnectionFactory() {
            @Override
            public Connection openConnection() throws SQLException {
                Connection realConnection = factory.openConnection();

                return (Connection) Proxy.newProxyInstance(
                        Connection.class.getClassLoader(),
                        new Class<?>[] { Connection.class },
                        (connectionProxy, method, args) -> {
                            try {
                                Object value = method.invoke(realConnection, args);

                                if (method.getName().equals("prepareStatement")
                                        && args != null
                                        && args.length > 0
                                        && args[0] instanceof String sql
                                        && value instanceof PreparedStatement realStatement) {

                                    String normalized = sql
                                            .replace("`", "")
                                            .strip()
                                            .replaceAll("\\s+", " ")
                                            .toLowerCase(Locale.ROOT);

                                    boolean studentLock = normalized.contains("from students ")
                                            && normalized.contains("for update");

                                    if (studentLock) {
                                        return Proxy.newProxyInstance(
                                                PreparedStatement.class.getClassLoader(),
                                                new Class<?>[] { PreparedStatement.class },
                                                (statementProxy, statementMethod, statementArgs) -> {
                                                    if (statementMethod.getName()
                                                            .equals("executeQuery")) {

                                                        bothAtStudentLock.countDown();

                                                        try {
                                                            if (!bothAtStudentLock.await(
                                                                    15, TimeUnit.SECONDS)) {
                                                                throw new SQLException(
                                                                        "Both return attempts did not reach the student lock.");
                                                            }
                                                        } catch (InterruptedException interrupted) {
                                                            Thread.currentThread().interrupt();
                                                            throw new SQLException(
                                                                    "Concurrent return test interrupted.",
                                                                    interrupted);
                                                        }
                                                    }

                                                    try {
                                                        return statementMethod.invoke(
                                                                realStatement, statementArgs);
                                                    } catch (InvocationTargetException failure) {
                                                        throw failure.getCause();
                                                    }
                                                });
                                    }
                                }

                                return value;
                            } catch (InvocationTargetException failure) {
                                throw failure.getCause();
                            }
                        });
            }
        };
    }

    private static void testDamagedReturn(ConnectionFactory factory) throws Exception {

        ItemCondition[] conditions = {
            ItemCondition.PHYSICAL_DAMAGE,
            ItemCondition.SOFTWARE_ISSUE,
            ItemCondition.UNSPECIFIED_DAMAGE
        };

        String[] descriptions = {
            "Cracked screen.",
            "Operating system fails to start.",
            "Item does not work; cause unknown."
        };

        int[] lateDaysCases = {0, 3};

        for (int i = 0; i < conditions.length; i++) {
            for (int lateDays : lateDaysCases) {
                createFixtures(factory);

                try {
                    ItemCondition condition = conditions[i];
                    String description = descriptions[i];
                    LocalDate returnDate;

                    try (Connection connection = factory.openConnection()) {
                        Loan original = new JdbcLoanRepository(connection)
                            .findById(LOAN_ID)
                            .orElseThrow(() -> new AssertionError(
                                "Test loan was not found."
                            ));

                        returnDate = original.getDueDate().plusDays(lateDays);
                    }

                    new JdbcLoanReturnService(factory).returnLoan(
                        LOAN_ID,
                        MemberType.STUDENT,
                        STUDENT_ID,
                        STAFF_ID,
                        returnDate,
                        condition,
                        description
                    );

                    try (Connection connection = factory.openConnection()) {
                        Loan loan = new JdbcLoanRepository(connection)
                            .findById(LOAN_ID)
                            .orElseThrow(() -> new AssertionError(
                                "Returned loan was not found."
                            ));

                        Item item = new JdbcItemRepository(connection)
                            .findById(ITEM_ID)
                            .orElseThrow(() -> new AssertionError(
                                "Returned item was not found."
                            ));

                        check(loan.getStatus() == LoanStatus.RETURNED,
                            "Loan should be returned.");

                        check(loan.getReturnCondition() == condition,
                            "Loan return condition was not preserved.");

                        check(description.equals(loan.getReturnDescription()),
                            "Loan return description was not preserved.");

                        check(returnDate.equals(loan.getReturnDate()),
                            "Return date was not preserved.");

                        check(item.getCondition() == condition,
                            "Item condition was not preserved.");

                        check(item.getStatus() == ItemStatus.IN_STOCK,
                            "Returned item should be physically in stock.");

                        check(!item.isAvailable(),
                            "Damaged item must not be available for lending.");

                        var charges = new JdbcChargeRepository(connection)
                            .findByStudentId(STUDENT_ID)
                            .stream()
                            .filter(charge -> charge.getLoan().getId() == LOAN_ID)
                            .toList();

                        if (lateDays == 0) {
                            check(charges.isEmpty(),
                                "Return on the due date must create no charge.");
                        } else {
                            check(charges.size() == 1,
                                "Late damaged return must create exactly one charge.");

                            StudentCharge charge = charges.get(0);

                            check(charge.getChargeType() == ChargeType.LATE_FEE,
                                "The only charge must be a late fee, not damage.");

                            check(charge.getAmount().compareTo(
                                    new BigDecimal("15.00")) == 0,
                                "Three late days must cost 15.00 MAD.");

                            check(!charge.isPaid(),
                                "New late fee must be unpaid.");

                            check(charge.getId() != null && charge.getId() > 0,
                                "Late fee must have a generated ID.");
                        }
                    }
                    int newLoanId = LOAN_ID + 100;
                    try (Connection connection = factory.openConnection()) {
                        check(new JdbcLoanRepository(connection)
                                .findById(newLoanId).isEmpty(),
                            "New test loan ID is already in use.");
                    }

                    try {
                        try {
                            new JdbcLoanRegistrationService(factory).registerLoan(
                                newLoanId,
                                STUDENT_ID,
                                ITEM_ID,
                                STAFF_ID,
                                returnDate.plusDays(1)
                            );

                            throw new AssertionError(
                                "Registration should reject a damaged item."
                            );
                        } catch (IllegalStateException exception) {
                            check("Item not available.".equals(exception.getMessage()),
                                "Expected item-unavailable rejection, but got: "
                                    + exception.getMessage());
                        }

                        try (Connection connection = factory.openConnection()) {
                            check(new JdbcLoanRepository(connection)
                                    .findById(newLoanId).isEmpty(),
                                "Rejected registration created a loan.");

                            Item unchanged = new JdbcItemRepository(connection)
                                .findById(ITEM_ID)
                                .orElseThrow(() -> new AssertionError(
                                    "Damaged item was not found."
                                ));

                            check(unchanged.getStatus() == ItemStatus.IN_STOCK,
                                "Rejected registration changed the item status.");

                            check(unchanged.getCondition() == condition,
                                "Rejected registration changed the damage condition.");

                            check(!unchanged.isAvailable(),
                                "Damaged item became available.");
                        }

                        System.out.println(
                            "PASS: registration rejected " + condition
                                + " without creating a loan or changing the item."
                        );
                    } finally {
                        // Remove only this test loan if a bug allowed its creation.
                        try (Connection connection = factory.openConnection();
                            PreparedStatement statement = connection.prepareStatement(
                                "DELETE FROM loans WHERE id = ?")) {

                            statement.setInt(1, newLoanId);
                            statement.executeUpdate();
                        }
                    }
                    System.out.println(
                        "PASS: " + condition + ", " + lateDays
                            + " day(s) late: details preserved, item unavailable, "
                            + (lateDays == 0
                                ? "no charge."
                                : "one unpaid 15.00 MAD late fee; no damage charge.")
                    );
                } finally {
                    cleanup(factory);
                }
            }
        }
    }

    private static void testRepairPreservesReturnHistory(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            String damageDescription = "Cracked screen.";

            // First return the item damaged.
            new JdbcLoanReturnService(factory).returnLoan(
                LOAN_ID,
                MemberType.STUDENT,
                STUDENT_ID,
                STAFF_ID,
                RETURN_DATE,
                ItemCondition.PHYSICAL_DAMAGE,
                damageDescription
            );

            // Staff declares that the external repair is complete.
            new JdbcItemRepairService(factory).markAsRepaired(
                ITEM_ID,
                STAFF_ID
            );

            // Verify committed state using a new connection.
            try (Connection connection = factory.openConnection()) {
                Item item = new JdbcItemRepository(connection)
                    .findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Repaired item was not found."
                    ));

                check(item.getCondition() == ItemCondition.GOOD,
                    "Repaired item should be in GOOD condition.");

                check(item.getStatus() == ItemStatus.IN_STOCK,
                    "Repaired item should remain IN_STOCK.");

                check(item.isAvailable(),
                    "Repaired item should be available for lending.");

                Loan loan = new JdbcLoanRepository(connection)
                    .findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Historical loan was not found."
                    ));

                check(loan.getStatus() == LoanStatus.RETURNED,
                    "Repair changed the historical loan status.");

                check(loan.getReturnCondition()
                        == ItemCondition.PHYSICAL_DAMAGE,
                    "Repair overwrote the historical damage condition.");

                check(damageDescription.equals(
                        loan.getReturnDescription()),
                    "Repair overwrote the historical damage description.");

                check(RETURN_DATE.equals(loan.getReturnDate()),
                    "Repair changed the historical return date.");

                var charges = new JdbcChargeRepository(connection)
                    .findByStudentId(STUDENT_ID);

                check(charges.stream().noneMatch(
                        charge -> charge.getLoan().getId() == LOAN_ID),
                    "Repair unexpectedly created a charge.");
            }

            System.out.println(
                "PASS: repaired item became available; "
                    + "historical return details were preserved."
            );
        } finally {
            cleanup(factory);
        }
    }

    private static void testRepairRejectsInvalidStates(ConnectionFactory factory) throws Exception {

        ItemStatus[] statuses = {
            ItemStatus.ON_LOAN,
            ItemStatus.LOST,
            ItemStatus.IN_STOCK
        };

        ItemCondition[] conditions = {
            ItemCondition.PHYSICAL_DAMAGE,
            ItemCondition.PHYSICAL_DAMAGE,
            ItemCondition.GOOD
        };

        String[] expectedMessages = {
            "Item is not in stock so it can't be marked as repaired.",
            "Item is not in stock so it can't be marked as repaired.",
            "Item is in good condition so it can't be marked as repaired."
        };

        for (int i = 0; i < statuses.length; i++) {
            createFixtures(factory);

            try {
                ItemStatus expectedStatus = statuses[i];
                ItemCondition expectedCondition = conditions[i];

                // Isolate the item-state rule from the existing loan fixture.
                try (Connection connection = factory.openConnection()) {
                    connection.setAutoCommit(false);

                    try {
                        try (PreparedStatement statement =
                                connection.prepareStatement(
                                    "DELETE FROM loans WHERE id = ?")) {

                            statement.setInt(1, LOAN_ID);
                            check(statement.executeUpdate() == 1,
                                "Expected one fixture loan to be removed.");
                        }

                        try (PreparedStatement statement =
                                connection.prepareStatement("""
                                UPDATE items
                                SET status = ?, item_condition = ?
                                WHERE id = ?
                                    """)) {

                            statement.setString(1, expectedStatus.name());
                            statement.setString(2, expectedCondition.name());
                            statement.setInt(3, ITEM_ID);

                            check(statement.executeUpdate() == 1,
                                "Expected one fixture item to be updated.");
                        }

                        connection.commit();
                    } catch (SQLException | RuntimeException | AssertionError failure) {
                        try {
                            connection.rollback();
                        } catch (SQLException rollbackFailure) {
                            failure.addSuppressed(rollbackFailure);
                        }
                        throw failure;
                    }
                }

                try {
                    new JdbcItemRepairService(factory).markAsRepaired(
                        ITEM_ID,
                        STAFF_ID
                    );

                    throw new AssertionError(
                        "Expected repair rejection for "
                            + expectedStatus + " / " + expectedCondition
                    );
                } catch (IllegalStateException exception) {
                    check(expectedMessages[i].equals(exception.getMessage()),
                        "Unexpected rejection reason: "
                            + exception.getMessage());
                }

                // Verify persisted state through a fresh connection.
                try (Connection connection = factory.openConnection()) {
                    Item item = new JdbcItemRepository(connection)
                        .findById(ITEM_ID)
                        .orElseThrow(() -> new AssertionError(
                            "Test item was not found."
                        ));

                    check(item.getStatus() == expectedStatus,
                        "Rejected repair changed the item status.");

                    check(item.getCondition() == expectedCondition,
                        "Rejected repair changed the item condition.");
                }

                System.out.println(
                    "PASS: repair rejected for "
                        + expectedStatus + " / " + expectedCondition
                        + "; stored state unchanged."
                );
            } finally {
                cleanup(factory);
            }
        }
    }

    private static void testRepairRejectsMissingStaff(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            int missingStaffId = STAFF_ID + 100;
            String description = "Cracked screen.";

            // Confirm the test ID really does not belong to existing staff.
            try (Connection connection = factory.openConnection()) {
                check(new JdbcStaffRepository(connection)
                        .findById(missingStaffId).isEmpty(),
                    "Missing-staff test ID is already in use.");
            }

            new JdbcLoanReturnService(factory).returnLoan(
                LOAN_ID,
                MemberType.STUDENT,
                STUDENT_ID,
                STAFF_ID,
                RETURN_DATE,
                ItemCondition.PHYSICAL_DAMAGE,
                description
            );

            try {
                new JdbcItemRepairService(factory).markAsRepaired(
                    ITEM_ID,
                    missingStaffId
                );

                throw new AssertionError(
                    "Repair should reject nonexistent processing staff."
                );
            } catch (IllegalArgumentException exception) {
                check(
                    ("Processing staff not found: " + missingStaffId)
                        .equals(exception.getMessage()),
                    "Unexpected rejection reason: " + exception.getMessage()
                );
            }

            try (Connection connection = factory.openConnection()) {
                Item item = new JdbcItemRepository(connection)
                    .findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Damaged item was not found."
                    ));

                check(item.getStatus() == ItemStatus.IN_STOCK,
                    "Rejected repair changed the item status.");

                check(item.getCondition() == ItemCondition.PHYSICAL_DAMAGE,
                    "Rejected repair changed the item condition.");

                check(!item.isAvailable(),
                    "Rejected repair made the item available.");

                Loan loan = new JdbcLoanRepository(connection)
                    .findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Historical loan was not found."
                    ));

                check(loan.getStatus() == LoanStatus.RETURNED,
                    "Rejected repair changed the historical loan status.");

                check(loan.getReturnCondition() == ItemCondition.PHYSICAL_DAMAGE,
                    "Rejected repair changed the historical damage condition.");

                check(description.equals(loan.getReturnDescription()),
                    "Rejected repair changed the historical description.");

                check(RETURN_DATE.equals(loan.getReturnDate()),
                    "Rejected repair changed the historical return date.");
            }

            System.out.println(
                "PASS: nonexistent processing staff rejected; "
                    + "damaged item and return history unchanged."
            );
        } finally {
            cleanup(factory);
        }
    }

    private static void testRepairRollback(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            String description = "Cracked screen.";

            new JdbcLoanReturnService(factory).returnLoan(
                LOAN_ID,
                MemberType.STUDENT,
                STUDENT_ID,
                STAFF_ID,
                RETURN_DATE,
                ItemCondition.PHYSICAL_DAMAGE,
                description
            );

            var updateExecuted = new java.util.concurrent.atomic.AtomicBoolean();

            ConnectionFactory failingFactory = new ConnectionFactory() {
                @Override
                public Connection openConnection() throws SQLException {
                    Connection realConnection = factory.openConnection();

                    return (Connection) java.lang.reflect.Proxy.newProxyInstance(
                        Connection.class.getClassLoader(),
                        new Class<?>[]{Connection.class},
                        (proxy, method, args) -> {
                            try {
                                Object result = method.invoke(realConnection, args);

                                if (method.getName().equals("prepareStatement")
                                        && args != null
                                        && args.length > 0
                                        && args[0] instanceof String sql
                                        && result instanceof PreparedStatement statement) {

                                    String normalized = sql
                                        .replace("`", "")
                                        .strip()
                                        .replaceAll("\\s+", " ")
                                        .toUpperCase(java.util.Locale.ROOT);

                                    boolean writesItem =
                                        normalized.startsWith("UPDATE ITEMS ")
                                        || normalized.startsWith("INSERT INTO ITEMS ");

                                    if (writesItem) {
                                        return java.lang.reflect.Proxy.newProxyInstance(
                                            PreparedStatement.class.getClassLoader(),
                                            new Class<?>[]{PreparedStatement.class},
                                            (statementProxy, statementMethod, statementArgs) -> {
                                                try {
                                                    Object statementResult =
                                                        statementMethod.invoke(
                                                            statement, statementArgs
                                                        );

                                                    if (statementMethod.getName()
                                                            .equals("executeUpdate")) {
                                                        updateExecuted.set(true);

                                                        throw new SQLException(
                                                            "Deliberate failure after item update."
                                                        );
                                                    }

                                                    return statementResult;
                                                } catch (
                                                    java.lang.reflect.InvocationTargetException failure
                                                ) {
                                                    throw failure.getCause();
                                                }
                                            }
                                        );
                                    }
                                }

                                return result;
                            } catch (
                                java.lang.reflect.InvocationTargetException failure
                            ) {
                                throw failure.getCause();
                            }
                        }
                    );
                }
            };

            try {
                new JdbcItemRepairService(failingFactory).markAsRepaired(
                    ITEM_ID,
                    STAFF_ID
                );

                throw new AssertionError(
                    "Expected the simulated database failure."
                );
            } catch (IllegalStateException failure) {
                boolean expectedFailureFound = false;

                for (Throwable cause = failure;
                        cause != null;
                        cause = cause.getCause()) {

                    if (cause instanceof SQLException
                            && "Deliberate failure after item update."
                                .equals(cause.getMessage())) {
                        expectedFailureFound = true;
                        break;
                    }
                }

                check(expectedFailureFound,
                    "Repair failed for an unexpected reason: " + failure);
            }

            check(updateExecuted.get(),
                "Test did not reach the database item update.");

            // Use the normal factory to check committed database state.
            try (Connection connection = factory.openConnection()) {
                Item item = new JdbcItemRepository(connection)
                    .findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Test item was not found."
                    ));

                check(item.getCondition() == ItemCondition.PHYSICAL_DAMAGE,
                    "Failed repair did not roll back the condition change.");

                check(item.getStatus() == ItemStatus.IN_STOCK,
                    "Failed repair changed the item status.");

                check(!item.isAvailable(),
                    "Failed repair made the item available.");

                Loan loan = new JdbcLoanRepository(connection)
                    .findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Historical loan was not found."
                    ));

                check(loan.getStatus() == LoanStatus.RETURNED,
                    "Failed repair changed the historical loan status.");

                check(loan.getReturnCondition() == ItemCondition.PHYSICAL_DAMAGE,
                    "Failed repair changed the historical damage condition.");

                check(description.equals(loan.getReturnDescription()),
                    "Failed repair changed the historical description.");

                check(RETURN_DATE.equals(loan.getReturnDate()),
                    "Failed repair changed the historical return date.");
            }

            System.out.println(
                "PASS: failure after item update rolled back the repair; "
                    + "item remained damaged and history was preserved."
            );
        } finally {
            cleanup(factory);
        }
    }

    private static void testConcurrentRepairs(ConnectionFactory factory) throws Exception {

        createFixtures(factory);

        try {
            String description = "Cracked screen.";

            new JdbcLoanReturnService(factory).returnLoan(
                LOAN_ID,
                MemberType.STUDENT,
                STUDENT_ID,
                STAFF_ID,
                RETURN_DATE,
                ItemCondition.PHYSICAL_DAMAGE,
                description
            );

            var ready = new java.util.concurrent.CountDownLatch(2);
            var start = new java.util.concurrent.CountDownLatch(1);

            java.util.concurrent.Callable<Boolean> attempt = () -> {
                ready.countDown();

                if (!start.await(10, java.util.concurrent.TimeUnit.SECONDS)) {
                    throw new AssertionError("Timed out waiting to start repair.");
                }

                try {
                    // Each call opens its own connection and transaction.
                    new JdbcItemRepairService(factory).markAsRepaired(
                        ITEM_ID,
                        STAFF_ID
                    );

                    return true;
                } catch (IllegalStateException exception) {
                    if (exception.getCause() == null
                            && ("Item is in good condition so it can't "
                                + "be marked as repaired.")
                                .equals(exception.getMessage())) {
                        return false;
                    }

                    // Database errors and unrelated failures must fail the test.
                    throw exception;
                }
            };

            try (var executor =
                    java.util.concurrent.Executors.newFixedThreadPool(2)) {

                var first = executor.submit(attempt);
                var second = executor.submit(attempt);

                try {
                    check(
                        ready.await(10, java.util.concurrent.TimeUnit.SECONDS),
                        "Both repair tasks did not become ready."
                    );
                } finally {
                    start.countDown();
                }

                try {
                    boolean firstSucceeded = first.get(
                        30, java.util.concurrent.TimeUnit.SECONDS
                    );

                    boolean secondSucceeded = second.get(
                        30, java.util.concurrent.TimeUnit.SECONDS
                    );

                    check(firstSucceeded != secondSucceeded,
                        "Expected exactly one repair success and one rejection.");
                } finally {
                    first.cancel(true);
                    second.cancel(true);
                }
            }

            try (Connection connection = factory.openConnection()) {
                Item item = new JdbcItemRepository(connection)
                    .findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Repaired item was not found."
                    ));

                check(item.getCondition() == ItemCondition.GOOD,
                    "Item should be repaired.");

                check(item.getStatus() == ItemStatus.IN_STOCK,
                    "Item should remain in stock.");

                check(item.isAvailable(),
                    "Repaired item should be available.");

                Loan loan = new JdbcLoanRepository(connection)
                    .findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError(
                        "Historical loan was not found."
                    ));

                check(loan.getStatus() == LoanStatus.RETURNED,
                    "Concurrent repairs changed the historical loan status.");

                check(loan.getReturnCondition() == ItemCondition.PHYSICAL_DAMAGE,
                    "Concurrent repairs overwrote the historical condition.");

                check(description.equals(loan.getReturnDescription()),
                    "Concurrent repairs overwrote the historical description.");

                check(RETURN_DATE.equals(loan.getReturnDate()),
                    "Concurrent repairs changed the historical return date.");
            }

            System.out.println(
                "PASS: concurrent repairs produced one success and one rejection; "
                    + "item available and return history preserved."
            );
        } finally {
            cleanup(factory);
        }
    }

    private static void testLossOnDueDate(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            LocalDate dueDate;
            try (Connection connection = factory.openConnection()) {
                Loan original = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Test loan was not found."));
                dueDate = original.getDueDate();
            }

            Loan reported = new JdbcLoanLossService(factory).reportLoss(
                LOAN_ID, STAFF_ID, dueDate, "Laptop reported missing."
            );

            // Check what the caller receives before reading anything back.
            check(reported.getId() == LOAN_ID, "Wrong loan was returned.");
            check(reported.getStatus() == LoanStatus.CLOSED_LOST,
                "reportLoss should return the loan in its LOST state.");

            try (Connection connection = factory.openConnection()) {
                Loan storedLoan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Reported loan was not found."));
                Item storedItem = new JdbcItemRepository(connection).findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError("Reported item was not found."));

                check(storedLoan.getStatus() == LoanStatus.CLOSED_LOST,
                    "The loan's LOST status was not committed.");
                check(storedItem.getStatus() == ItemStatus.LOST,
                    "The item's LOST status was not committed.");

                boolean hasCharge = new JdbcChargeRepository(connection)
                    .findByStudentId(STUDENT_ID).stream()
                    .anyMatch(charge -> charge.getLoan().getId() == LOAN_ID);

                check(!hasCharge, "A loss reported on the due date should create no charge.");
            }
        } finally {
            cleanup(factory);
        }

        System.out.println("PASS: due-date loss returned a LOST loan, "
            + "committed both LOST statuses, and created no charge.");
    }

    private static void testLossThreeDaysLate(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            LocalDate lossDate;
            try (Connection connection = factory.openConnection()) {
                Loan original = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Test loan was not found."));
                lossDate = original.getDueDate().plusDays(3);
            }

            Loan reported = new JdbcLoanLossService(factory).reportLoss(
                LOAN_ID, STAFF_ID, lossDate, "Laptop reported missing."
            );
            check(reported.getStatus() == LoanStatus.CLOSED_LOST,
                "reportLoss should return a CLOSED_LOST loan.");

            try (Connection connection = factory.openConnection()) {
                var charges = new JdbcChargeRepository(connection)
                    .findByStudentId(STUDENT_ID).stream()
                    .filter(charge -> charge.getLoan().getId() == LOAN_ID)
                    .toList();

                check(charges.size() == 1,
                    "Expected one charge for the lost loan, found " + charges.size());

                StudentCharge fee = charges.get(0);
                check(fee.getChargeType() == ChargeType.LATE_FEE,
                    "Expected a late fee, found " + fee.getChargeType());
                check(fee.getAmount().compareTo(new BigDecimal("15.00")) == 0,
                    "Expected 15.00 MAD for three late days, found " + fee.getAmount());
                check(!fee.isPaid(), "The new late fee should be unpaid.");
            }
        } finally {
            cleanup(factory);
        }

        System.out.println("PASS: loss reported three days late created exactly "
            + "one unpaid 15.00 MAD late fee.");
    }

    private static void testRepeatedLossRejected(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            LocalDate firstLossDate;
            try (Connection connection = factory.openConnection()) {
                Loan original = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Test loan was not found."));
                firstLossDate = original.getDueDate().plusDays(3);
            }

            JdbcLoanLossService service = new JdbcLoanLossService(factory);
            String firstDescription = "Laptop missing after the lab session.";
            service.reportLoss(LOAN_ID, STAFF_ID, firstLossDate, firstDescription);

            int originalFeeId;
            try (Connection connection = factory.openConnection()) {
                var fees = new JdbcChargeRepository(connection)
                    .findByStudentId(STUDENT_ID).stream()
                    .filter(charge -> charge.getLoan().getId() == LOAN_ID)
                    .toList();

                check(fees.size() == 1, "First loss report should create one fee.");
                originalFeeId = fees.get(0).getId();
            }

            try {
                service.reportLoss(
                    LOAN_ID, STAFF_ID, firstLossDate.plusDays(1), "Second loss report."
                );
                throw new AssertionError("Expected the second loss report to be rejected.");
            } catch (IllegalStateException expected) {
                // A database failure must not count as a successful rejection.
                if (expected.getCause() != null) {
                    throw new AssertionError("Unexpected failure during second report.", expected);
                }
            }

            try (Connection connection = factory.openConnection()) {
                Loan stored = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Reported loan was not found."));

                check(stored.getStatus() == LoanStatus.CLOSED_LOST,
                    "The loan should still be CLOSED_LOST.");
                check(firstLossDate.equals(stored.getLossReportedDate()),
                    "The second report changed the original loss date.");
                check(firstDescription.equals(stored.getReturnDescription()),"The second report changed the original loss description.");

                var fees = new JdbcChargeRepository(connection)
                    .findByStudentId(STUDENT_ID).stream()
                    .filter(charge -> charge.getLoan().getId() == LOAN_ID)
                    .toList();

                check(fees.size() == 1, "Expected exactly one charge after the second report.");
                StudentCharge fee = fees.get(0);
                check(fee.getId() == originalFeeId, "The original fee was replaced.");
                check(fee.getChargeType() == ChargeType.LATE_FEE, "Expected a late fee.");
                check(fee.getAmount().compareTo(new BigDecimal("15.00")) == 0,
                    "The original fee should still be 15.00 MAD.");
                check(!fee.isPaid(), "The original fee should still be unpaid.");
            }
        } finally {
            cleanup(factory);
        }

        System.out.println("PASS: repeated loss rejected; original details and fee preserved.");
    }

    private static void testLossMissingStaffRejected(ConnectionFactory factory) throws Exception {
        createFixtures(factory);
        try {
            int missingStaffId = Integer.MAX_VALUE;
            LocalDate reportDate;

            try (Connection connection = factory.openConnection()) {
                check(new JdbcStaffRepository(connection).findById(missingStaffId).isEmpty(),
                    "Test setup: the missing staff ID is already in use.");

                Loan loan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Test loan was not found."));
                reportDate = loan.getDueDate().plusDays(3);
            }

            try {
                new JdbcLoanLossService(factory).reportLoss(
                    LOAN_ID, missingStaffId, reportDate, "Laptop reported missing.");
                throw new AssertionError("Loss report accepted a nonexistent staff member.");
            } catch (IllegalArgumentException expected) {
                check(("Processing staff not found: " + missingStaffId).equals(expected.getMessage()),
                    "Unexpected rejection: " + expected.getMessage());
            }

            try (Connection connection = factory.openConnection()) {
                Loan loan = new JdbcLoanRepository(connection).findById(LOAN_ID)
                    .orElseThrow(() -> new AssertionError("Loan disappeared after rejection."));
                Item item = new JdbcItemRepository(connection).findById(ITEM_ID)
                    .orElseThrow(() -> new AssertionError("Item disappeared after rejection."));

                check(loan.getStatus() == LoanStatus.ACTIVE, "Loan should still be active.");
                check(loan.getLossReportedDate() == null, "Rejected report left a loss date.");
                check(item.getStatus() == ItemStatus.ON_LOAN, "Item should still be on loan.");

                var charges = new JdbcChargeRepository(connection).findByStudentId(STUDENT_ID);
                check(charges.stream().noneMatch(charge -> charge.getLoan().getId() == LOAN_ID),
                    "Rejected report created a charge for the loan.");
            }
        } finally {
            cleanup(factory);
        }

        System.out.println("PASS: missing processing staff rejected; loan and item unchanged, no fee.");
    }
}