package org.example.equipmentlending.repository;

import org.example.equipmentlending.database.ConnectionFactory;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** Read-only, paged staff records. No operational writes. */
public final class JdbcStaffRecordsRepository {
    public enum RecordType {
        EQUIPMENT("Equipment", new String[]{"ID","Name","Type","Condition","Location","Status"},
            "SELECT i.id,i.name,i.type,i.item_condition,i.storage_location,i.status FROM items i",
            "i.id", "CONCAT_WS(' ',i.id,i.name,i.type,i.item_condition,i.storage_location,i.status)", "i.status", "IN_STOCK","ON_LOAN","LOST"),
        LOANS("Loan history", new String[]{"Loan ID","Student","Equipment","Borrowed","Due","Status","Returned","Lost on"},
            "SELECT l.id,CONCAT(s.id,' / ',m.full_name),CONCAT(i.id,' / ',i.name),l.borrow_date,l.due_date,l.status,l.return_date,l.loss_reported_date FROM loans l JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id JOIN items i ON i.id=l.item_id",
            "l.id", "CONCAT_WS(' ',l.id,s.id,m.full_name,i.id,i.name,l.borrow_date,l.due_date,l.status)", "l.status", "ACTIVE","RETURNED","CLOSED_LOST"),
        STUDENTS("Students", new String[]{"Student ID","Full name","Active"},
            "SELECT s.id,m.full_name,CASE WHEN s.active THEN 'ACTIVE' ELSE 'INACTIVE' END FROM students s JOIN members m ON m.id=s.member_id",
            "s.id", "CONCAT_WS(' ',s.id,m.full_name)", "CASE WHEN s.active THEN 'ACTIVE' ELSE 'INACTIVE' END", "ACTIVE","INACTIVE"),
        CHARGES("Charges", new String[]{"Charge ID","Loan ID","Student","Type","Amount (MAD)","Payment status","Description"},
            "SELECT c.id,c.loan_id,m.full_name,c.type,c.amount,CASE WHEN c.is_paid THEN 'PAID' ELSE 'UNPAID' END,c.description FROM student_charges c JOIN loans l ON l.id=c.loan_id JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id",
            "c.id", "CONCAT_WS(' ',c.id,c.loan_id,s.id,m.full_name,c.type,c.amount,c.description)", "CASE WHEN c.is_paid THEN 'PAID' ELSE 'UNPAID' END", "PAID","UNPAID"),
        INVOICES("Invoices", new String[]{"Invoice ID","Charge ID","Student","Issued","Delivery status","Last send attempt"},
            "SELECT v.id,v.charge_id,m.full_name,v.issued_date,CASE WHEN v.is_sent THEN 'SENT' ELSE 'NOT_SENT' END,v.last_send_attempt_at FROM invoices v JOIN student_charges c ON c.id=v.charge_id JOIN loans l ON l.id=c.loan_id JOIN students s ON s.id=l.student_id JOIN members m ON m.id=s.member_id",
            "v.id", "CONCAT_WS(' ',v.id,v.charge_id,s.id,m.full_name,v.issued_date)", "CASE WHEN v.is_sent THEN 'SENT' ELSE 'NOT_SENT' END", "SENT","NOT_SENT");
        private final String title, select, id, searchable, status;
        private final String[] columns, statuses;
        RecordType(String title,String[] columns,String select,String id,String searchable,String status,String... statuses){
            this.title=title;this.columns=columns;this.select=select;this.id=id;this.searchable=searchable;this.status=status;this.statuses=statuses;
        }
        public String[] columns(){return columns.clone();}
        public String[] statuses(){return statuses.clone();}
        @Override public String toString(){return title;}
    }
    public static final int PAGE_SIZE=50;
    public record Page(List<String[]> rows,boolean hasNext){}
    public Page find(RecordType type,String term,String status,int page) throws SQLException {
        return find(type,term,status,page,PAGE_SIZE);
    }
    public Page find(RecordType type,String term,String status,int page,int pageSize) throws SQLException {
        if(page<0 || pageSize<1 || pageSize>PAGE_SIZE)throw new IllegalArgumentException("Invalid page");
        boolean studentFilter=type==RecordType.LOANS && term.trim().matches("student:[0-9]+");
        boolean exactEquipment=type==RecordType.EQUIPMENT && term.trim().matches("id:[0-9]+");
        boolean filtered=!"All statuses".equals(status);
        if(filtered && !List.of(type.statuses()).contains(status))throw new IllegalArgumentException("Invalid status");
        String sql=type.select+(exactEquipment?" WHERE i.id=?":studentFilter?" WHERE s.id=?":" WHERE LOCATE(LOWER(?),LOWER("+type.searchable+"))>0")
            +(filtered?" AND ("+type.status+")=?":"")+" ORDER BY "+type.id+" DESC LIMIT ? OFFSET ?";
        try(Connection c=new ConnectionFactory().openConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setQueryTimeout(10);int n=1;if(exactEquipment)p.setString(n++,term.trim().substring(3));else if(studentFilter)p.setString(n++,term.trim().substring(8));else p.setString(n++,term.trim());if(filtered)p.setString(n++,status);
            p.setInt(n++,pageSize+1);p.setLong(n,(long)page*pageSize);
            try(ResultSet r=p.executeQuery()){
                List<String[]> rows=new ArrayList<>();boolean more=false;
                while(r.next()){
                    if(rows.size()==pageSize){more=true;break;}
                    String[] row=new String[type.columns.length];
                    for(int i=0;i<row.length;i++){String value=r.getString(i+1);row[i]=value==null?"—":value;}
                    rows.add(row);
                }
                return new Page(rows,more);
            }
        }
    }
}
