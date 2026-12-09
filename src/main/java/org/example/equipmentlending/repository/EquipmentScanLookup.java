package org.example.equipmentlending.repository;

import java.sql.*;
import java.util.*;
import org.example.equipmentlending.database.ConnectionFactory;

public final class EquipmentScanLookup {
    public record ActiveLoan(int id, int studentId) {}
    public record Charge(int id, int loanId, String type, String amount, boolean paid) {
        @Override public String toString() {
            return "Charge #"+id+" | Loan #"+loanId+" | "+type+" | "+amount+" MAD | "+(paid?"PAID":"UNPAID");
        }
    }
    public static List<ActiveLoan> activeLoans(int item) throws SQLException {
        var out=new ArrayList<ActiveLoan>();
        try(var c=new ConnectionFactory().openConnection(); var p=c.prepareStatement("SELECT id,student_id FROM loans WHERE item_id=? AND status='ACTIVE' ORDER BY id")) {
            p.setInt(1,item);p.setQueryTimeout(10);
            try(var r=p.executeQuery()){while(r.next())out.add(new ActiveLoan(r.getInt(1),r.getInt(2)));}
        }
        return out;
    }
    public static List<Charge> charges(int item, boolean unpaidOnly) throws SQLException {
        var out=new ArrayList<Charge>();
        String sql="SELECT c.id,c.loan_id,c.type,c.amount,c.is_paid FROM student_charges c JOIN loans l ON l.id=c.loan_id WHERE l.item_id=?"+(unpaidOnly?" AND c.is_paid=0":"")+" ORDER BY c.id DESC";
        try(var c=new ConnectionFactory().openConnection();var p=c.prepareStatement(sql)) {
            p.setInt(1,item);p.setQueryTimeout(10);
            try(var r=p.executeQuery()){while(r.next())out.add(new Charge(r.getInt(1),r.getInt(2),r.getString(3),r.getBigDecimal(4).toPlainString(),r.getBoolean(5)));}
        }
        return out;
    }
}
