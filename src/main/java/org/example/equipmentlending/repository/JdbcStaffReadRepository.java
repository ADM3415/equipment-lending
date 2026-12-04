package org.example.equipmentlending.repository;

import org.example.equipmentlending.database.ConnectionFactory;
import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Read-only projections for the staff workspace. Existing services still validate every write. */
public final class JdbcStaffReadRepository {
    public enum Kind {
        STUDENT("SELECT s.id, m.full_name FROM students s JOIN members m ON m.id=s.member_id WHERE s.active=TRUE", "s.id", "m.full_name"),
        ALL_STUDENTS("SELECT s.id, m.full_name FROM students s JOIN members m ON m.id=s.member_id WHERE 1=1", "s.id", "m.full_name"),
        STAFF("SELECT s.id, m.full_name FROM staff s JOIN members m ON m.id=s.member_id WHERE 1=1", "s.id", "m.full_name"),
        TEACHER("SELECT s.id, m.full_name FROM teachers s JOIN members m ON m.id=s.member_id WHERE 1=1", "s.id", "m.full_name"),
        AVAILABLE_ITEM("SELECT id, CONCAT_WS(' / ',name,type,storage_location) FROM items WHERE status='IN_STOCK' AND item_condition='GOOD'", "id", "CONCAT_WS(' / ',name,type,storage_location)"),
        REPAIR_ITEM("SELECT id, CONCAT_WS(' / ',name,item_condition,storage_location) FROM items WHERE status='IN_STOCK' AND item_condition<>'GOOD'", "id", "CONCAT_WS(' / ',name,item_condition,storage_location)"),
        ACTIVE_LOAN("SELECT l.id, CONCAT_WS(' / ',m.full_name,i.name,CONCAT('Due ',l.due_date)) FROM loans l JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id JOIN items i ON i.id=l.item_id WHERE l.status='ACTIVE'", "l.id", "CONCAT_WS(' / ',m.full_name,i.name,CONCAT('Due ',l.due_date))"),
        UNPAID_CHARGE("SELECT c.id, CONCAT_WS(' / ',m.full_name,c.type,CONCAT(c.amount,' MAD')) FROM student_charges c JOIN loans l ON l.id=c.loan_id JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id WHERE c.is_paid=FALSE", "c.id", "CONCAT_WS(' / ',m.full_name,c.type,CONCAT(c.amount,' MAD'))"),
        CHARGE("SELECT c.id, CONCAT_WS(' / ',m.full_name,c.type,CONCAT(c.amount,' MAD')) FROM student_charges c JOIN loans l ON l.id=c.loan_id JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id WHERE 1=1", "c.id", "CONCAT_WS(' / ',m.full_name,c.type,CONCAT(c.amount,' MAD'))");
        final String base, id, details;
        Kind(String base, String id, String details) { this.base=base; this.id=id; this.details=details; }
    }
    public record Choice(int id, String details) { @Override public String toString() { return id+"  —  "+details; } }
    public record Counts(long active, long available, long overdue, long unpaid) {}
    public List<Choice> search(Kind kind, String term) throws SQLException {
        String sql=kind.base+" AND LOCATE(LOWER(?), LOWER(CONCAT_WS(' ', "+kind.id+", "+kind.details+")))>0 ORDER BY "+kind.id+" LIMIT 100";
        try(Connection c=new ConnectionFactory().openConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setQueryTimeout(10); p.setString(1,term.trim());
            try(ResultSet r=p.executeQuery()) { List<Choice> rows=new ArrayList<>(); while(r.next()) rows.add(new Choice(r.getInt(1),r.getString(2))); return rows; }
        }
    }
    public Counts counts(LocalDate today) throws SQLException {
        String sql="""
            SELECT (SELECT COUNT(*) FROM loans WHERE status='ACTIVE'),
                   (SELECT COUNT(*) FROM items WHERE status='IN_STOCK' AND item_condition='GOOD'),
                   (SELECT COUNT(*) FROM loans WHERE status='ACTIVE' AND due_date<?),
                   (SELECT COUNT(*) FROM student_charges WHERE is_paid=FALSE)
            """;
        try(Connection c=new ConnectionFactory().openConnection(); PreparedStatement p=c.prepareStatement(sql)) {
            p.setQueryTimeout(10); p.setDate(1,Date.valueOf(today));
            try(ResultSet r=p.executeQuery()) { if(!r.next()) throw new SQLException("Counts unavailable"); return new Counts(r.getLong(1),r.getLong(2),r.getLong(3),r.getLong(4)); }
        }
    }
}
