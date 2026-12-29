package com.pos.core;
import java.sql.*;
import java.util.UUID;
public class PayrollService {
    public static String runPayroll(String employeeId, String period, double gross, double deductions, String notes) throws Exception {
        if(notes==null||notes.trim().isEmpty()) throw new IllegalArgumentException("Payroll requires official note");
        double net=gross-deductions; if(net<0) throw new IllegalArgumentException("Net cannot be negative");
        String id=UUID.randomUUID().toString();
        try(Connection conn=DatabaseManager.connect()){
            conn.setAutoCommit(false);
            try{
                try(PreparedStatement ps=conn.prepareStatement("INSERT INTO payroll_runs(id,employee_id,period,gross,deductions,net,notes) VALUES(?,?,?,?,?,?,?)")){
                    ps.setString(1,id); ps.setString(2,employeeId); ps.setString(3,period); ps.setDouble(4,gross); ps.setDouble(5,deductions); ps.setDouble(6,net); ps.setString(7,notes); ps.executeUpdate();
                }
                // Accounting: Debit Salaries Expense 6010, Credit Salaries Payable 2015 (or Cash 1010 if paid)
                AccountingService.postPayroll(conn, "PAY-"+period+"-"+employeeId.substring(0,4), gross, deductions, net, notes);
                conn.commit(); return id;
            }catch(Exception e){ conn.rollback(); throw e; } finally{ conn.setAutoCommit(true); }
        }
    }
    public static double calcNet(double gross, double taxRate, double deduct){ return gross*(1-taxRate/100)-deduct; }
}
