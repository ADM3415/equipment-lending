package org.example.equipmentlending;

import java.sql.*;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.example.equipmentlending.database.ConnectionFactory;
import org.example.equipmentlending.model.Loan;
import org.example.equipmentlending.repository.JdbcLoanRepository;
import org.example.equipmentlending.service.JdbcLoanRegistrationService;

/** Standalone integration test, matching the project's main-method test convention. */
public final class GeneratedLoanIdTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static void exec(Connection c, String sql, Object... args) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i=0; i<args.length; i++) p.setObject(i+1,args[i]);
            p.executeUpdate();
        }
    }
    private static int member(Connection c, String name, String type) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("INSERT INTO members(full_name,member_type) VALUES(?,?)",Statement.RETURN_GENERATED_KEYS)) {
            p.setString(1,name); p.setString(2,type);
            check(p.executeUpdate()==1,"Fixture member insert failed");
            try(ResultSet r=p.getGeneratedKeys()) { check(r.next(),"Missing fixture member ID"); return r.getInt(1); }
        }
    }
    public static void main(String[] args) throws Exception {
        check(System.getenv("DB_URL") != null && !System.getenv("DB_URL").isBlank(), "Explicit test database environment variables are required.");
        ConnectionFactory factory = new ConnectionFactory();
        try (Connection c=factory.openConnection()) {
            check("equipment_lending_schema_test".equals(c.getCatalog()), "Refusing to write outside equipment_lending_schema_test");
            try (Statement s=c.createStatement(); ResultSet r=s.executeQuery("SHOW COLUMNS FROM loans LIKE 'id'")) {
                check(r.next() && r.getString("Extra").contains("auto_increment"), "Apply the loan ID migration to the test database first");
            }
        }
        int base=ThreadLocalRandom.current().nextInt(1000000,1000000000);
        int student=base, staff=base+1, itemA=base+2, itemB=base+3, itemC=base+4;
        int studentMember, staffMember;
        // Fixture IDs are isolated. A collision aborts the entire fixture transaction.
        try (Connection c=factory.openConnection()) {
            c.setAutoCommit(false);
            try {
                studentMember=member(c,"Generated ID test student","STUDENT");
                staffMember=member(c,"Generated ID test staff","STAFF");
                exec(c,"INSERT INTO students(id,active,university_email,member_id) VALUES(?,1,?,?)",student,"auto-"+UUID.randomUUID()+"@example.invalid",studentMember);
                exec(c,"INSERT INTO staff(id,member_id) VALUES(?,?)",staff,staffMember);
                for (int id:new int[]{itemA,itemB,itemC}) exec(c,"INSERT INTO items(id,name,type,item_condition,storage_location,status) VALUES(?,'Generated ID test laptop','LAPTOP','GOOD','Test only','IN_STOCK')",id);
                c.commit();
            } catch (Exception | AssertionError e) { c.rollback(); throw e; }
        }
        try {
            JdbcLoanRegistrationService service=new JdbcLoanRegistrationService(factory);
            LocalDate date=LocalDate.now();
            Loan a=service.registerLoan(student,itemA,staff,date);
            Loan b=service.registerLoan(student,itemB,staff,date);
            check(a.getId()>0 && b.getId()>0 && a.getId()!=b.getId(),"Expected two distinct generated IDs");
            check(a.getDueDate().equals(date.plusDays(Loan.BORROWING_PERIOD_DAYS)),"Incorrect due date");
            boolean rejected=false;
            try { service.registerLoan(student,itemC,staff,date); }
            catch(IllegalStateException e) { rejected=e.getMessage().contains("two active loans"); }
            check(rejected,"Third active loan must be rejected by the existing rule");
            try (Connection c=factory.openConnection()) {
                JdbcLoanRepository repo=new JdbcLoanRepository(c);
                check(repo.findById(a.getId()).orElseThrow().getItem().getId()==itemA,"First generated loan not persisted correctly");
                check(repo.findById(b.getId()).orElseThrow().getItem().getId()==itemB,"Second generated loan not persisted correctly");
                try (PreparedStatement p=c.prepareStatement("SELECT status FROM items WHERE id=?")) {
                    p.setInt(1,itemC);
                    try (ResultSet r=p.executeQuery()) { check(r.next()&&"IN_STOCK".equals(r.getString(1)),"Rejected loan changed equipment status"); }
                }
                try (PreparedStatement p=c.prepareStatement("SELECT COUNT(*) FROM loans WHERE student_id=?")) {
                    p.setInt(1,student); try(ResultSet r=p.executeQuery()) { check(r.next()&&r.getInt(1)==2,"Unexpected persisted loan count"); }
                }
            }
            System.out.println("Generated loan IDs verified: "+a.getId()+", "+b.getId());
        } finally {
            try (Connection c=factory.openConnection()) {
                c.setAutoCommit(false);
                try {
                    exec(c,"DELETE FROM loans WHERE student_id=? AND registered_by_id=? AND item_id IN (?,?,?)",student,staff,itemA,itemB,itemC);
                    exec(c,"DELETE FROM items WHERE id IN (?,?,?)",itemA,itemB,itemC);
                    exec(c,"DELETE FROM students WHERE id=?",student);
                    exec(c,"DELETE FROM staff WHERE id=?",staff);
                    exec(c,"DELETE FROM members WHERE id IN (?,?)",studentMember,staffMember);
                    c.commit();
                } catch(SQLException e) { c.rollback(); throw e; }
            }
        }
        System.out.println("GeneratedLoanIdTest PASS; fixtures removed.");
    }
}
