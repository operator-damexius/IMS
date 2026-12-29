package com.pos.core;

import com.fazecast.jSerialComm.SerialPort;
import java.io.OutputStream;

public class PrinterService {

    private static final byte ESC = 0x1B;
    private static final byte GS = 0x1D;

    // Exact bytes per PDF spec section 5
    public static byte[] buildReceiptBytes(String storeName, double total) {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        try {
            buf.write(new byte[]{ESC, 0x40});                          // Init printer
            buf.write(new byte[]{ESC, 0x61, 0x01});                    // Center
            buf.write(new byte[]{ESC, 0x21, 0x30});                    // Double-height/width
            buf.write((storeName + "\n").getBytes("UTF-8"));
            buf.write(new byte[]{ESC, 0x21, 0x00});                    // Normal mode
            buf.write(String.format("TOTAL: %.2f\n", total).getBytes("UTF-8"));
            buf.write(new byte[]{GS, 0x56, 0x41, 0x00});               // Cut paper
            buf.write(new byte[]{ESC, 0x70, 0x00, 0x19, (byte) 0xFA});  // Kick drawer pin 2
        } catch (Exception e) {
            throw new RuntimeException("Failed to build ESC/POS receipt byte sequence", e);
        }
        return buf.toByteArray();
    }

    public static byte[] buildReceiptDetailed(String storeName, String receiptNo, String[][] lines, double subtotal, double tax, double discount, double total) {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        try {
            buf.write(new byte[]{ESC, 0x40});
            buf.write(new byte[]{ESC, 0x61, 0x01});
            buf.write(new byte[]{ESC, 0x21, 0x30});
            buf.write((storeName + "\n").getBytes("UTF-8"));
            buf.write(new byte[]{ESC, 0x21, 0x00});
            buf.write((receiptNo + "\n").getBytes("UTF-8"));
            buf.write("--------------------------------\n".getBytes("UTF-8"));
            for (String[] l : lines) {
                buf.write(String.format("%-18s %4sx $%5s\n", l[0], l[1], l[2]).getBytes("UTF-8"));
            }
            buf.write("--------------------------------\n".getBytes("UTF-8"));
            buf.write(String.format("SUBTOTAL: %.2f\n", subtotal).getBytes("UTF-8"));
            buf.write(String.format("TAX:      %.2f\n", tax).getBytes("UTF-8"));
            buf.write(String.format("DISCOUNT: %.2f\n", discount).getBytes("UTF-8"));
            buf.write(String.format("TOTAL: %.2f\n", total).getBytes("UTF-8"));
            buf.write(new byte[]{GS, 0x56, 0x41, 0x00});
            buf.write(new byte[]{ESC, 0x70, 0x00, 0x19, (byte) 0xFA});
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return buf.toByteArray();
    }

    public static boolean printToPort(String portDescriptor, String storeName, double total) {
        if (portDescriptor == null || portDescriptor.equals("VIRTUAL_PRINTER_PORT")) {
            System.out.println("[VIRTUAL PRINT] " + storeName + " TOTAL $" + total);
            return true;
        }
        SerialPort port = SerialPort.getCommPort(portDescriptor);
        port.setBaudRate(9600);
        if (port.openPort()) {
            try {
                OutputStream out = port.getOutputStream();
                byte[] data = buildReceiptBytes(storeName, total);
                out.write(data);
                out.flush();
                return true;
            } catch (Exception e) {
                e.printStackTrace();
                return false;
            } finally {
                port.closePort();
            }
        }
        return false;
    }

    public static boolean printDetailedToPort(String portDescriptor, byte[] data, String paymentMethod) {
        boolean kickDrawer = paymentMethod != null && paymentMethod.equalsIgnoreCase("CASH");
        // If drawer should not kick, strip last 5 bytes (ESC p ...) if present
        if (!kickDrawer && data.length > 5) {
            // Check trailer is drawer kick
            if (data[data.length-5]==0x1B && data[data.length-4]==0x70) {
                byte[] trimmed = new byte[data.length-5];
                System.arraycopy(data,0,trimmed,0,trimmed.length);
                data = trimmed;
            }
        }
        if (portDescriptor == null || portDescriptor.equals("VIRTUAL_PRINTER_PORT")) {
            System.out.println("[VIRTUAL PRINT DETAILED] " + data.length + " bytes" + (kickDrawer?" +DRAWER":""));
            return true;
        }
        SerialPort port = SerialPort.getCommPort(portDescriptor);
        port.setBaudRate(9600);
        if (port.openPort()) {
            try { port.getOutputStream().write(data); port.getOutputStream().flush(); return true; }
            catch (Exception e) { e.printStackTrace(); return false; }
            finally { port.closePort(); }
        }
        return false;
    }

    public static boolean printDetailedToPort(String portDescriptor, byte[] data) {
        return printDetailedToPort(portDescriptor, data, "CASH");
    }

    public static SerialPort[] getAvailablePorts() {
        return SerialPort.getCommPorts();
    }
}
