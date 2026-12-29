import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

// Seller-only keygen: HWID -> IMS-XXXX-XXXX-XXXX. Keep SECRET private, never ship to buyers.
public class Keygen {
    private static final String SECRET = "IMS-2026-LICENSE-SECRET";
    // BOOKLET §3 tokens (aligned with the main app's UiTheme)
    private static final Color NAVY_DARK = new Color(0x0F172A); // Slate 900
    private static final Color NAVY = new Color(0x2563EB);      // Industrial blue
    private static final Color BORDER_BLUE = new Color(0xE2E8F0); // Slate 200
    private static final Color TEXT_SECONDARY = new Color(0x475569);
    private static final Color FIELD_BG = new Color(0xF8FAFC);  // Slate 50 (read-only fields)
    public static String generate(String hwid) throws Exception {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(SECRET.getBytes(), "HmacSHA256"));
        byte[] h = m.doFinal(hwid.trim().getBytes());
        StringBuilder sb = new StringBuilder();
        for (byte b : h) sb.append(String.format("%02X", b));
        String hex = sb.toString();
        return "IMS-" + hex.substring(0, 4) + "-" + hex.substring(4, 8) + "-" + hex.substring(8, 12);
    }
    private static JLabel label(String t){ JLabel l=new JLabel(t); l.setFont(new Font("Segoe UI", Font.BOLD, 11)); l.setForeground(NAVY_DARK); return l; }
    private static JTextField field(Font f, boolean editable){ JTextField t=new JTextField(); t.setFont(f); t.setEditable(editable); t.setBackground(editable?Color.WHITE:FIELD_BG); t.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(8,10,8,10))); t.putClientProperty("FlatLaf.style","arc: 8"); return t; }
    public static void main(String[] args) throws Exception {
        if (args.length >= 1 && !args[0].startsWith("-")) {
            System.out.println(generate(args[0]));
            return;
        }
        try{ UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }catch(Throwable ignored){}
        JFrame f = new JFrame("I.M.S Seller Keygen (KEEP PRIVATE)");
        try { java.io.InputStream is = Keygen.class.getResourceAsStream("/logo.png"); if (is != null) f.setIconImage(ImageIO.read(is)); } catch (Exception ignored) {}
        f.setSize(520, 500); f.setLocationRelativeTo(null); f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLayout(new BorderLayout(0,0)); f.getContentPane().setBackground(Color.WHITE);
        JPanel header=new JPanel(new BorderLayout(0,4)); header.setBackground(NAVY_DARK); header.setBorder(new EmptyBorder(18,20,16,20));
        JLabel ht=new JLabel("I.M.S Seller Keygen"); ht.setFont(new Font("Segoe UI", Font.BOLD, 18)); ht.setForeground(Color.WHITE);
        JLabel hs=new JLabel("<html>Paste 16-char buyer HWID &rarr; GENERATE &rarr; send IMS-XXXX-XXXX-XXXX key<br>Offline HMAC, per-PC lock &nbsp;|&nbsp; KEEP PRIVATE</html>"); hs.setFont(new Font("Segoe UI", Font.PLAIN, 12)); hs.setForeground(new Color(0xBFDBFE));
        header.add(ht, BorderLayout.NORTH); header.add(hs, BorderLayout.CENTER);
        f.add(header, BorderLayout.NORTH);
        JPanel card=new JPanel(new GridBagLayout()); card.setBackground(Color.WHITE); card.setBorder(new EmptyBorder(16,20,8,20));
        GridBagConstraints g=new GridBagConstraints(); g.fill=GridBagConstraints.HORIZONTAL; g.gridx=0; g.weightx=1; g.insets=new Insets(0,0,4,0);
        JTextField hwidF=field(new Font("Consolas", Font.PLAIN, 13), true); hwidF.putClientProperty("JTextField.placeholderText", "Paste buyer HWID (16 chars)");
        JTextField keyF=field(new Font("Consolas", Font.BOLD, 14), false);
        JLabel status=new JLabel("Ready - paste HWID, Enter to generate"); status.setFont(new Font("Segoe UI", Font.PLAIN, 11)); status.setForeground(TEXT_SECONDARY);
        g.gridy=0; card.add(label("BUYER HWID"), g);
        g.gridy=1; g.insets=new Insets(0,0,12,0); card.add(hwidF, g);
        g.gridy=2; g.insets=new Insets(0,0,4,0); card.add(label("ACCESS KEY"), g);
        g.gridy=3; g.insets=new Insets(0,0,8,0); card.add(keyF, g);
        g.gridy=4; card.add(status, g);
        DefaultListModel<String> histModel=new DefaultListModel<>();
        JList<String> hist=new JList<>(histModel); hist.setFont(new Font("Consolas", Font.PLAIN, 10)); hist.setVisibleRowCount(3);
        hist.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,6,4,6)));
        JScrollPane histSp=new JScrollPane(hist); histSp.setBorder(null); histSp.setPreferredSize(new Dimension(0,60));
        g.gridy=5; g.insets=new Insets(8,0,2,0); card.add(label("HISTORY (this session)"), g);
        g.gridy=6; g.insets=new Insets(0,0,0,0); card.add(histSp, g);
        hist.addListSelectionListener(e->{ if(!e.getValueIsAdjusting() && hist.getSelectedValue()!=null){ String[] parts=hist.getSelectedValue().split(" -> "); if(parts.length==2){ hwidF.setText(parts[0]); keyF.setText(parts[1]); } } });
        f.add(card, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,10)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        Dimension btnSize=new Dimension(132,34); // uniform for all three actions
        JButton clear=new JButton("CLEAR"); clear.setFont(new Font("Segoe UI", Font.BOLD, 11)); clear.setBackground(Color.WHITE); clear.setForeground(NAVY_DARK); clear.setFocusPainted(false); clear.setBorder(new LineBorder(BORDER_BLUE,1,true)); clear.setPreferredSize(btnSize); clear.setMinimumSize(btnSize); clear.setMaximumSize(btnSize); clear.setOpaque(true); clear.setContentAreaFilled(true); clear.setBorderPainted(true);
        JButton copy=new JButton("COPY KEY"); copy.setFont(new Font("Segoe UI", Font.BOLD, 11)); copy.setBackground(Color.WHITE); copy.setForeground(NAVY_DARK); copy.setFocusPainted(false); copy.setBorder(new LineBorder(BORDER_BLUE,1,true)); copy.setPreferredSize(btnSize); copy.setMinimumSize(btnSize); copy.setMaximumSize(btnSize); copy.setOpaque(true); copy.setContentAreaFilled(true); copy.setBorderPainted(true);
        JButton gen=new JButton("GENERATE KEY"); gen.setFont(new Font("Segoe UI", Font.BOLD, 11)); gen.setBackground(NAVY_DARK); gen.setForeground(Color.WHITE); gen.setFocusPainted(false); gen.setBorder(new LineBorder(NAVY_DARK,1,false)); gen.setPreferredSize(btnSize); gen.setMinimumSize(btnSize); gen.setMaximumSize(btnSize); gen.setOpaque(true); gen.setContentAreaFilled(true); gen.setBorderPainted(true); gen.setUI(new javax.swing.plaf.basic.BasicButtonUI());
        btns.add(clear); btns.add(copy); btns.add(gen);
        f.add(btns, BorderLayout.SOUTH);
        f.getRootPane().setDefaultButton(gen);
        gen.addActionListener(e->{ try{ String h=hwidF.getText().trim(); if(!h.matches("(?i)[0-9A-F]{16}")) throw new IllegalArgumentException("HWID must be 16 hex chars (0-9, A-F)"); String k=generate(h); keyF.setText(k); status.setText("Generated for "+h); status.setForeground(new Color(0x059669)); if(!histModel.contains(h+" -> "+k)) histModel.addElement(h+" -> "+k); }catch(Exception ex){ status.setText("Error: "+ex.getMessage()); status.setForeground(new Color(0xDC2626)); JOptionPane.showMessageDialog(f, ex.getMessage(), "Keygen", JOptionPane.ERROR_MESSAGE); } });
        hwidF.addActionListener(e->gen.doClick());
        copy.addActionListener(e->{ if(keyF.getText().isEmpty()) return; keyF.selectAll(); keyF.copy(); status.setText("Copied: "+keyF.getText()); });
        clear.addActionListener(e->{ hwidF.setText(""); keyF.setText(""); status.setText("Ready - paste HWID, Enter to generate"); hwidF.requestFocus(); });
        f.setVisible(true);
    }
}
