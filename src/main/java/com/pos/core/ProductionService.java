package com.pos.core;

import java.sql.*;
import java.util.UUID;

public class ProductionService {

    public static String createWorkOrder(String productId, double qty) throws Exception {
        String woNo = "WO-" + System.currentTimeMillis();
        String id = UUID.randomUUID().toString();
        try (Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO work_orders (id, wo_no, product_id, qty, status) VALUES (?,?,?,?, 'OPEN')")){
            ps.setString(1,id); ps.setString(2,woNo); ps.setString(3,productId); ps.setDouble(4,qty); ps.executeUpdate();
        }
        return woNo;
    }

    public static void addBom(String productId, String componentId, double qty) throws Exception {
        try (Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO bom (id, product_id, component_id, qty) VALUES (?,?,?,?)")){
            ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, productId); ps.setString(3, componentId); ps.setDouble(4, qty); ps.executeUpdate();
        }
    }

    public static void completeWorkOrder(String woNo, String userId) throws Exception {
        try (Connection c=DatabaseManager.connect()){
            c.setAutoCommit(false);
            try{
                String productId=null; double qty=0;
                try(PreparedStatement ps=c.prepareStatement("SELECT product_id, qty FROM work_orders WHERE wo_no=?")){
                    ps.setString(1, woNo);
                    try(ResultSet rs=ps.executeQuery()){ if(rs.next()){ productId=rs.getString(1); qty=rs.getDouble(2);} else throw new RuntimeException("WO not found");}
                }
                try(PreparedStatement ps=c.prepareStatement("SELECT component_id, qty FROM bom WHERE product_id=?")){
                    ps.setString(1, productId);
                    try(ResultSet rs=ps.executeQuery()){
                        while(rs.next()){
                            String comp=rs.getString(1); double need=rs.getDouble(2)*qty;
                            double avg=0;
                            try(PreparedStatement ps2=c.prepareStatement("SELECT avg_cost FROM products WHERE id=?")){ps2.setString(1,comp); try(ResultSet r2=ps2.executeQuery()){ if(r2.next()) avg=r2.getDouble(1); }}
                            try(PreparedStatement ins=c.prepareStatement("INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id, notes) VALUES (?,?,?,?, 'ADJUSTMENT_LOSS', ?, 'WO consume')")){
                                ins.setString(1,UUID.randomUUID().toString()); ins.setString(2,comp); ins.setDouble(3,-need); ins.setDouble(4,avg); ins.setString(5,woNo); ins.executeUpdate();
                            }
                        }
                    }
                }
                double prodCost=0;
                try(PreparedStatement ps=c.prepareStatement("SELECT avg_cost FROM products WHERE id=?")){ps.setString(1,productId); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) prodCost=rs.getDouble(1);}}
                try(PreparedStatement ps=c.prepareStatement("INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id) VALUES (?,?,?,?, 'STOCK_IN_PO', ?)")){
                    ps.setString(1,UUID.randomUUID().toString()); ps.setString(2,productId); ps.setDouble(3,qty); ps.setDouble(4,prodCost); ps.setString(5,woNo); ps.executeUpdate();
                }
                try(PreparedStatement ps=c.prepareStatement("UPDATE work_orders SET status='COMPLETED' WHERE wo_no=?")){ps.setString(1,woNo); ps.executeUpdate();}
                try(PreparedStatement ps=c.prepareStatement("INSERT INTO shift_log (id, user_id, action, details) VALUES (?,?,?,?)")){
                    ps.setString(1,UUID.randomUUID().toString()); ps.setString(2,userId); ps.setString(3,"WO_COMPLETE"); ps.setString(4,woNo+" qty "+qty); ps.executeUpdate();
                }
                c.commit();
            }catch(Exception e){c.rollback(); throw e;} finally{ c.setAutoCommit(true); }
        }
    }
}
