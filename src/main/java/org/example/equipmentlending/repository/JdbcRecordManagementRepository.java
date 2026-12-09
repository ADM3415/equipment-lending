package org.example.equipmentlending.repository;

import org.example.equipmentlending.database.ConnectionFactory;
import java.sql.*;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Master data only. Never changes loan, payment, item condition or availability workflows. */
public final class JdbcRecordManagementRepository {
    public enum Kind {
        STUDENTS("Students", "id,full_name,university_email,active"), STAFF("Staff", "id,full_name"),
        TEACHERS("Teachers", "id,full_name"), EQUIPMENT("Equipment", "id,name,type,storage_location");
        public final String header; private final String title;
        Kind(String title,String header){this.title=title;this.header=header;}
        public String toString(){return title;}
        String table(){return this==EQUIPMENT?"items":name().toLowerCase(Locale.ROOT);}
        String memberType(){return switch(this){case STUDENTS->"STUDENT";case STAFF->"STAFF";case TEACHERS->"TEACHER";default->throw new IllegalStateException();};}
    }
    public record Entry(int id,String name,String detail,String extra) {}
    private Connection open() throws SQLException {return new ConnectionFactory().openConnection();}
    public List<Entry> list(Kind k,String search,int offset,int limit)throws SQLException{
        String sql=k==Kind.EQUIPMENT?"SELECT id,name,type,storage_location FROM items WHERE CAST(id AS CHAR) LIKE ? OR name LIKE ? ORDER BY id LIMIT ? OFFSET ?":
            "SELECT t.id,m.full_name,"+(k==Kind.STUDENTS?"t.university_email,IF(t.active=1,'true','false')":"'', ''")+" FROM "+k.table()+" t JOIN members m ON m.id=t.member_id WHERE CAST(t.id AS CHAR) LIKE ? OR m.full_name LIKE ? ORDER BY t.id LIMIT ? OFFSET ?";
        boolean exact=k==Kind.EQUIPMENT && search.matches("id:[0-9]+");
        if(exact)sql="SELECT id,name,type,storage_location FROM items WHERE id=? ORDER BY id LIMIT ? OFFSET ?";
        try(Connection c=open();PreparedStatement p=c.prepareStatement(sql)){int n=1;if(exact)p.setString(n++,search.substring(3));else{p.setString(n++,"%"+search+"%");p.setString(n++,"%"+search+"%");}p.setInt(n++,limit);p.setInt(n,offset);try(ResultSet r=p.executeQuery()){List<Entry> out=new ArrayList<>();while(r.next())out.add(new Entry(r.getInt(1),r.getString(2),r.getString(3),r.getString(4)));return out;}}
    }
    private static Entry validate(Kind k,Entry e){String n=e.name().trim(),d=e.detail().trim(),x=e.extra().trim();if(e.id()<=0||n.isEmpty()||n.length()>150)throw new IllegalArgumentException("Use a positive ID and a name of 1–150 characters.");
        if(k==Kind.STUDENTS && (d.length()>254||!d.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")||!Set.of("true","false").contains(x)))throw new IllegalArgumentException("Enter a valid email and true/false active status.");
        if(k==Kind.EQUIPMENT && (!Set.of("LAPTOP","CAMERA","PROJECTOR").contains(d)||x.isEmpty()||x.length()>150))throw new IllegalArgumentException("Select an equipment type and a storage location (1–150 characters).");
        return new Entry(e.id(),n,d,x);
    }
    private static void execute(Connection c,String sql,Object... args)throws SQLException{try(PreparedStatement p=c.prepareStatement(sql)){for(int i=0;i<args.length;i++)p.setObject(i+1,args[i]);p.executeUpdate();}}
    private static void insert(Connection c,Kind k,Entry raw)throws SQLException{Entry e=validate(k,raw);if(k==Kind.EQUIPMENT){execute(c,"INSERT INTO items(id,name,type,item_condition,storage_location,status) VALUES(?,?,?,'GOOD',?,'IN_STOCK')",e.id(),e.name(),e.detail(),e.extra());return;}
        int member;try(PreparedStatement p=c.prepareStatement("INSERT INTO members(full_name,member_type) VALUES(?,?)",Statement.RETURN_GENERATED_KEYS)){p.setString(1,e.name());p.setString(2,k.memberType());p.executeUpdate();try(ResultSet r=p.getGeneratedKeys()){if(!r.next())throw new SQLException("Member ID unavailable");member=r.getInt(1);}}
        if(k==Kind.STUDENTS)execute(c,"INSERT INTO students(id,member_id,university_email,active) VALUES(?,?,?,?)",e.id(),member,e.detail(),Boolean.parseBoolean(e.extra()));else execute(c,"INSERT INTO "+k.table()+"(id,member_id) VALUES(?,?)",e.id(),member);
    }
    @FunctionalInterface private interface Work {void run(Connection c)throws SQLException;}
    private void transaction(Work work)throws SQLException{try(Connection c=open()){c.setAutoCommit(false);try{work.run(c);c.commit();}catch(SQLException|RuntimeException e){try{c.rollback();}catch(SQLException rollback){e.addSuppressed(rollback);}throw e;}}}
    public void add(Kind k,Entry e)throws SQLException{transaction(c->insert(c,k,e));}
    public void edit(Kind k,Entry raw)throws SQLException{Entry e=validate(k,raw);transaction(c->{if(k==Kind.EQUIPMENT){try(PreparedStatement p=c.prepareStatement("SELECT type FROM items WHERE id=? FOR UPDATE")){p.setInt(1,e.id());try(ResultSet r=p.executeQuery()){if(!r.next())throw new SQLException("Record no longer exists");if(!r.getString(1).equals(e.detail()))throw new IllegalArgumentException("Equipment type cannot be changed after creation.");}}execute(c,"UPDATE items SET name=?,storage_location=? WHERE id=?",e.name(),e.extra(),e.id());return;}
        int member;try(PreparedStatement p=c.prepareStatement("SELECT member_id FROM "+k.table()+" WHERE id=? FOR UPDATE")){p.setInt(1,e.id());try(ResultSet r=p.executeQuery()){if(!r.next())throw new SQLException("Record no longer exists");member=r.getInt(1);}}
        execute(c,"UPDATE members SET full_name=? WHERE id=?",e.name(),member);if(k==Kind.STUDENTS)execute(c,"UPDATE students SET university_email=?,active=? WHERE id=?",e.detail(),Boolean.parseBoolean(e.extra()),e.id());});}
    public int importCsv(Kind k,Path path)throws IOException,SQLException{List<Entry> rows=readCsv(k,path);transaction(c->{for(Entry e:rows)insert(c,k,e);});return rows.size();}
    public static List<Entry> readCsv(Kind k,Path path)throws IOException{if(Files.size(path)>5_000_000)throw new IOException("CSV must be under 5 MB.");List<String> lines=Files.readAllLines(path,StandardCharsets.UTF_8);if(lines.isEmpty()||!lines.get(0).replace("\uFEFF","").equals(k.header))throw new IOException("Expected CSV header: "+k.header);List<Entry> out=new ArrayList<>();Set<Integer> ids=new HashSet<>();for(int i=1;i<lines.size();i++){if(lines.get(i).isBlank())continue;try{List<String> v=parseLine(lines.get(i));if(v.size()!=k.header.split(",").length)throw new IllegalArgumentException("Wrong column count");Entry e=validate(k,new Entry(Integer.parseInt(v.get(0).trim()),v.get(1),v.size()>2?v.get(2):"",v.size()>3?v.get(3):""));if(!ids.add(e.id()))throw new IllegalArgumentException("Duplicate ID");out.add(e);}catch(IllegalArgumentException ex){throw new IOException("CSV line "+(i+1)+": "+ex.getMessage(),ex);}}if(out.isEmpty())throw new IOException("No records in CSV.");if(out.size()>10000)throw new IOException("Maximum 10,000 records per import.");return out;}
    static List<String> parseLine(String line){List<String> out=new ArrayList<>();StringBuilder b=new StringBuilder();boolean quoted=false,closed=false;for(int i=0;i<line.length();i++){char ch=line.charAt(i);if(quoted){if(ch=='"'){if(i+1<line.length()&&line.charAt(i+1)=='"'){b.append('"');i++;}else{quoted=false;closed=true;}}else b.append(ch);}else if(ch==','){out.add(b.toString());b.setLength(0);closed=false;}else if(ch=='"'&&b.length()==0&&!closed)quoted=true;else{if(closed||ch=='"')throw new IllegalArgumentException("Invalid CSV quoting");b.append(ch);}}if(quoted)throw new IllegalArgumentException("Unclosed quote; multiline CSV fields are not supported");out.add(b.toString());return out;}
    public void demo()throws SQLException{transaction(c->{for(String table:List.of("members","items","students","staff","teachers","loans","student_charges","payments","invoices")){try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT 1 FROM `"+table+"` LIMIT 1")){if(r.next())throw new IllegalArgumentException("Demo data is allowed only in an empty database.");}}insert(c,Kind.STAFF,new Entry(900001,"Demo Staff","",""));insert(c,Kind.TEACHERS,new Entry(900002,"Demo Teacher","",""));insert(c,Kind.STUDENTS,new Entry(900003,"Demo Student","demo@example.invalid","true"));insert(c,Kind.EQUIPMENT,new Entry(900004,"Demo Laptop","LAPTOP","Demo storage"));insert(c,Kind.EQUIPMENT,new Entry(900005,"Demo Projector","PROJECTOR","Demo storage"));});}
}
