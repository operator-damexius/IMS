package com.pos.ui;

import static com.pos.ui.UiTheme.*;

import com.pos.core.AuthService;
import com.pos.core.BackupService;
import com.pos.core.CleanupService;
import com.pos.core.DatabaseManager;
import com.pos.core.DmsService;
import com.pos.core.PdfReceiptService;
import com.pos.core.PrinterService;
import com.pos.core.ProductionService;
import com.pos.core.SalesService;
import com.pos.core.StockService;
import com.pos.core.ZReportService;
import com.fazecast.jSerialComm.SerialPort;
import com.pos.ui.panels.CatalogPanel;
import com.pos.ui.panels.CartPanel;
import com.pos.ui.panels.LedgerPanel;
import com.pos.ui.panels.JournalPanel;
import com.pos.ui.panels.ProductionPanel;

import javax.swing.*;
import javax.imageio.ImageIO;
import javax.swing.border.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.File;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PosDashboard extends JFrame {



    private AuthService.User currentUser;
    private HmiStatusPanel hmiPanel;
    // Panels (wired composition - light & organized)
    private CatalogPanel catalogPanel;
    private CartPanel cartPanel;
    private LedgerPanel ledgerPanel;
    private JournalPanel journalPanel;
    private ProductionPanel productionPanel;

    private JTable productTable;
    private DefaultTableModel productTableModel;
    private JTextField searchField, barcodeField, scaleField;
    private JLabel reorderAlertLabel;
    private JPanel productCardGrid; private JPanel categoryPanel; private String selectedCategory="All";

    private JTable cartTable;
    private DefaultTableModel cartTableModel;
    private JLabel totalLabel, stockLabel, profitLabel, dbStatusLabel, userLabel;
    private JComboBox<String> portComboBox, paymentCombo, notesTemplateCombo;
    private JTextField discountField, taxField;
    private JTextArea notesArea;

    private JTable ledgerTable;
    private DefaultTableModel ledgerModel;
    private JTable journalTable;
    private DefaultTableModel journalModel;
    private JTextArea journalLinesArea;

    private JLabel kpiActiveWo, kpiPlantOutput, kpiInvStatus, kpiDmsPending, footDmsLabel, footPrinterLabel, globalSearchLabel;
    private JTextField globalSearchField;
    private JPanel dashKpiPanel;

    private JTable woTable;
    private DefaultTableModel woModel;
    private JTable bomTable;
    private DefaultTableModel bomModel;

    private List<SalesService.CartItem> cartItems = new ArrayList<>();

    public PosDashboard() {
        if (!showLogin()) System.exit(0);
        setTitle("I.M.S - MANUFACTURING TERMINAL | portable-pos | USER: " + currentUser.username + " [" + currentUser.role + "]");
        try { java.io.InputStream is = getClass().getResourceAsStream("/logo.png"); if (is != null) setIconImage(ImageIO.read(is)); } catch (Exception ignored) {}

        // BOOKLET §3: designed for 1440x900, resizable down to 1024x600
        try{
            Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
            int w = Math.min(1440, screen.width - 40);
            int h = Math.min(900, screen.height - 40);
            if(w<1024) w=1024; if(h<600) h=600;
            setSize(w, h);
        }catch(Exception e){ setSize(1440, 900); }
        setMinimumSize(new Dimension(1024, 600));
        setPreferredSize(new Dimension(1440, 900));
        setResizable(true);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(LIGHT_BG);
        setupKeyboardShortcuts();
        installKeyLogger();

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(NAVY_DARK);
        header.setBorder(new EmptyBorder(10, 20, 10, 20)); // PAD=20, aligned with page content
        JPanel headerLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        headerLeft.setBackground(NAVY_DARK); headerLeft.setOpaque(true);
        // Global search lives in the left rail (Track B); header stays uncluttered. Field created in rail builder below.
        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        headerRight.setBackground(NAVY_DARK); headerRight.setOpaque(true);
        userLabel = new JLabel(currentUser.username + " [" + currentUser.role + "]");
        userLabel.setFont(new Font(FONT_MAIN, Font.BOLD, 11)); userLabel.setForeground(TEXT_ON_DARK);
        userLabel.setBorder(new CompoundBorder(new LineBorder(TEXT_SECONDARY,1,false), new EmptyBorder(2,6,2,6)));
        userLabel.setOpaque(true); userLabel.setBackground(CHIP_ON_DARK);
        headerRight.add(userLabel);
        File dataDir = DatabaseManager.resolveDataDir();
        String dbFile = dataDir != null ? new File(dataDir, "pos_erp.db").getName() : "pos_erp.db";
        dbStatusLabel = new JLabel(dbFile + " | WAL");
        dbStatusLabel.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); dbStatusLabel.setForeground(OK_ON_DARK);
        dbStatusLabel.setToolTipText(dataDir != null ? new File(dataDir, "pos_erp.db").getAbsolutePath() : "data/pos_erp.db");
        headerRight.add(dbStatusLabel); headerRight.add(Box.createHorizontalStrut(6));
        // FIX: header buttons aligned + same size (uniform 136x30 for every header button)
        Dimension hdrBtnSize = new Dimension(118, BTN_H); // 9 buttons + labels must fit 1440px without clipping
        java.util.List<JButton> hdrBtns = new java.util.ArrayList<>();
        for (String[] b : new String[][]{{"Z-REPORT","z"},{"BACKUP","backup"},{"EXPORT CSV","export"},{"SETTINGS","settings"}}){
            JButton btn=createHeaderButton(b[0]); String act=b[1];
            btn.setPreferredSize(hdrBtnSize); btn.setMinimumSize(hdrBtnSize); btn.setMaximumSize(hdrBtnSize);
            btn.addActionListener(e->{ if("z".equals(act)) withProgress("Z-REPORT","Generating daily close...", d-> generateZReport()); else if("backup".equals(act)) withProgress("BACKUP","Backing up database...", d-> doBackup()); else if("export".equals(act)) withProgress("EXPORT","Exporting CSV...", d-> doExport()); else showSettings(); });
            headerRight.add(btn); hdrBtns.add(btn);
        }
        headerRight.add(Box.createHorizontalStrut(6));
        if (currentUser != null && "ADMIN".equals(currentUser.role)) {
            JButton usersBtn = createHeaderButton("USERS");
            usersBtn.setBackground(new Color(120, 40, 40)); usersBtn.setBorder(new CompoundBorder(new LineBorder(new Color(180,80,80),1,false), new EmptyBorder(3,9,3,9)));
            usersBtn.setPreferredSize(hdrBtnSize); usersBtn.setMinimumSize(hdrBtnSize); usersBtn.setMaximumSize(hdrBtnSize);
            usersBtn.addActionListener(e -> showUserManagement());
            headerRight.add(usersBtn);
            JButton cleanupBtn = createHeaderButton("CLEANUP");
            cleanupBtn.setBackground(new Color(90, 30, 30)); cleanupBtn.setBorder(new CompoundBorder(new LineBorder(new Color(160,60,60),1,false), new EmptyBorder(3,9,3,9)));
            cleanupBtn.setPreferredSize(hdrBtnSize); cleanupBtn.setMinimumSize(hdrBtnSize); cleanupBtn.setMaximumSize(hdrBtnSize);
            cleanupBtn.addActionListener(e -> showCleanupDialog());
            headerRight.add(cleanupBtn);
            JButton logsBtn = createHeaderButton("LOGS");
            logsBtn.setBackground(new Color(40, 70, 40)); logsBtn.setBorder(new CompoundBorder(new LineBorder(new Color(80,140,80),1,false), new EmptyBorder(3,9,3,9)));
            logsBtn.setPreferredSize(hdrBtnSize); logsBtn.setMinimumSize(hdrBtnSize); logsBtn.setMaximumSize(hdrBtnSize);
            logsBtn.addActionListener(e -> showLogsViewer());
            headerRight.add(logsBtn);
        }
        JButton pwdBtn = createHeaderButton("MY PASSWORD");
        pwdBtn.setPreferredSize(hdrBtnSize); pwdBtn.setMinimumSize(hdrBtnSize); pwdBtn.setMaximumSize(hdrBtnSize);
        pwdBtn.addActionListener(e -> changeMyPassword());
        headerRight.add(pwdBtn);
        JButton fsBtn = createHeaderButton("FULLSCREEN"); fsBtn.setToolTipText("Toggle fullscreen [F11]");
        fsBtn.setPreferredSize(hdrBtnSize); fsBtn.setMinimumSize(hdrBtnSize); fsBtn.setMaximumSize(hdrBtnSize);
        fsBtn.addActionListener(e -> toggleFullscreen());
        headerRight.add(fsBtn);
        header.add(headerLeft, BorderLayout.WEST); header.add(headerRight, BorderLayout.EAST);

        hmiPanel = new HmiStatusPanel();
        MarqueePanel marquee = new MarqueePanel(MarqueePanel.buildTickerText());
        new Timer(30000, e -> marquee.setText(MarqueePanel.buildTickerText())).start();
        JPanel topContent = new JPanel(new BorderLayout(0,0)); topContent.setBackground(LIGHT_BG);
        topContent.add(header, BorderLayout.NORTH); topContent.add(hmiPanel, BorderLayout.CENTER); topContent.add(marquee, BorderLayout.SOUTH);
        JPanel topWrapper = new JPanel(new BorderLayout(0,0)); topWrapper.setBackground(LIGHT_BG);
        JButton headerToggle = new JButton("▼ HEADER"); headerToggle.setFont(new Font(FONT_MAIN, Font.BOLD, 8)); headerToggle.setForeground(new Color(140,170,210)); headerToggle.setBackground(NAVY_DARK); headerToggle.setFocusPainted(false); headerToggle.setBorder(new EmptyBorder(2,14,2,14)); headerToggle.setHorizontalAlignment(SwingConstants.LEFT);
        JPanel toggleBar = new JPanel(new BorderLayout(0,0)); toggleBar.setBackground(NAVY_DARK); toggleBar.add(headerToggle, BorderLayout.WEST);
        topWrapper.add(toggleBar, BorderLayout.SOUTH); topWrapper.add(topContent, BorderLayout.CENTER);
        boolean startCollapsed = "true".equals(DatabaseManager.getSetting("ui_header_collapsed","false"));
        topContent.setVisible(!startCollapsed); headerToggle.setText((startCollapsed?"► ":"▼ ")+"HEADER");
        headerToggle.addActionListener(e->{ boolean vis=!topContent.isVisible(); topContent.setVisible(vis); headerToggle.setText((vis?"▼ ":"► ")+"HEADER"); DatabaseManager.setSetting("ui_header_collapsed", String.valueOf(!vis)); topWrapper.revalidate(); topWrapper.repaint(); });
        add(topWrapper, BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
        // Draggable divider restored (left-right drag, responsive)
        split.setDividerLocation(0.42); split.setResizeWeight(0.42); split.setDividerSize(8); split.setContinuousLayout(true); split.setOneTouchExpandable(true); split.setEnabled(true);
        split.setBorder(new EmptyBorder(6, 6, 6, 6)); split.setBackground(LIGHT_BG);

        catalogPanel = new CatalogPanel(this::scanBarcode, this::readScale, this::dialogAddProduct, this::dialogEditProduct, this::dialogStockIn, this::dialogStockOut, this::dialogAdjustment, this::deleteProduct, ()->withProgress("LOAD","Loading catalog...", d-> loadProducts()), ()->addSelectedToCart(1));
        productTable = catalogPanel.getTable(); productTableModel = catalogPanel.getModel();
        searchField = catalogPanel.getSearchField(); barcodeField = catalogPanel.getBarcodeField(); scaleField = catalogPanel.getScaleField();
        stockLabel = catalogPanel.getStockLabel(); reorderAlertLabel = catalogPanel.getReorderAlertLabel(); categoryPanel = catalogPanel.getCategoryPanel();
        // Align: keep ProductTable selection listener for cart sync
        productTable.getSelectionModel().addListSelectionListener(e -> updateStockLabel());
        split.setLeftComponent(catalogPanel);

        JTabbedPane tabs = new JTabbedPane(); tabs.setFont(new Font(FONT_MAIN, Font.BOLD, 11)); tabs.setBackground(CARD_BG); tabs.setBorder(new LineBorder(BORDER_BLUE,1,false));

        cartPanel = new com.pos.ui.panels.CartPanel(this::addSelectedToCartWithScale, ()->{ String s=JOptionPane.showInputDialog(this,"Quantity:","1"); if(s!=null) try{ addSelectedToCart(Double.parseDouble(s)); }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Qty must be >0"); } }, this::removeCartSelected, this::clearCart, ()->withProgress("CHECKOUT","Posting sale - please wait...", d-> executeCheckout()), ()->withProgress("PDF","Generating preview...", d-> previewPdf()), this::refreshPorts, this::updateCartTotals);
        cartTable = cartPanel.getTable(); cartTableModel = cartPanel.getModel();
        discountField = cartPanel.getDiscountField(); taxField = cartPanel.getTaxField();
        totalLabel = cartPanel.getTotalLabel(); profitLabel = cartPanel.getProfitLabel();
        notesArea = cartPanel.getNotesArea(); notesTemplateCombo = cartPanel.getNotesTemplateCombo();
        paymentCombo = cartPanel.getPaymentCombo(); portComboBox = cartPanel.getPortCombo();
        refreshPorts();
        discountField.getDocument().addDocumentListener(simpleListener(this::updateCartTotals)); taxField.getDocument().addDocumentListener(simpleListener(this::updateCartTotals));
        cartTable.getModel().addTableModelListener(e -> {
            if(e.getColumn()==1 && e.getFirstRow()>=0){
                int row=e.getFirstRow();
                try{
                    double newQty=Double.parseDouble(cartTableModel.getValueAt(row,1).toString());
                    if(newQty<=0) throw new NumberFormatException();
                    SalesService.CartItem it = cartItems.get(row);
                    double stock = getStockForProduct(it.productId);
                    if(newQty>stock){ JOptionPane.showMessageDialog(this,"Insufficient stock: "+stock); cartTableModel.setValueAt(it.quantity,row,1); return; }
                    it.quantity=newQty; cartTableModel.setValueAt(String.format("%.2f", newQty*it.unitPrice), row, 3); updateCartTotals();
                }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Invalid quantity"); }
            }
        });
        tabs.addTab("CART", cartPanel);

        ledgerPanel = new LedgerPanel(); ledgerTable = ledgerPanel.getTable(); ledgerModel = ledgerPanel.getModel();
        // Keep existing ledger refresh/export buttons wired to delegate loadLedger()
        JPanel ledgerCard = ledgerPanel; // alias for tab
        JPanel ledgerBtns = new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); ledgerBtns.setBackground(CARD_BG); ledgerBtns.setBorder(new MatteBorder(1,0,0,0, BORDER_BLUE));
        Dimension refreshBtnSize = new Dimension(130, BTN_H);
        JButton ledgerRefresh = createSecondaryButton("REFRESH [F9]"); ledgerRefresh.setPreferredSize(refreshBtnSize); ledgerRefresh.setMinimumSize(refreshBtnSize); ledgerRefresh.setMaximumSize(refreshBtnSize); ledgerRefresh.addActionListener(e -> withProgress("LEDGER","Loading ledger...", d-> loadLedger())); ledgerBtns.add(ledgerRefresh);
        JButton ledgerExport = createGhostButton("EXPORT CSV"); ledgerExport.setPreferredSize(refreshBtnSize); ledgerExport.setMinimumSize(refreshBtnSize); ledgerExport.setMaximumSize(refreshBtnSize); ledgerExport.addActionListener(e -> withProgress("EXPORT","Exporting...", d-> doExport())); ledgerBtns.add(ledgerExport);
        JButton ledgerView = createPrimaryButton("VIEW PROFILE", NAVY); ledgerView.setPreferredSize(refreshBtnSize); ledgerView.setMinimumSize(refreshBtnSize); ledgerView.setMaximumSize(refreshBtnSize); ledgerView.addActionListener(e -> showLedgerProfile()); ledgerBtns.add(ledgerView);
        ledgerTable.addMouseListener(new java.awt.event.MouseAdapter(){ public void mouseClicked(java.awt.event.MouseEvent e){ if(e.getClickCount()==2) showLedgerProfile(); }});
        ledgerCard.add(ledgerBtns, BorderLayout.SOUTH);
        tabs.addTab("LEDGER", ledgerCard);

        journalPanel = new JournalPanel(); journalTable = journalPanel.getTable(); journalModel = journalPanel.getModel(); journalLinesArea = journalPanel.getLinesArea();
        journalTable.setRowHeight(21); journalTable.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); journalLinesArea.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); journalLinesArea.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0, BORDER_BLUE), new EmptyBorder(6,8,6,8)));
        JPanel journalCard = journalPanel;
        JPanel journalBtns = new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); journalBtns.setBackground(CARD_BG); journalBtns.setBorder(new MatteBorder(1,0,0,0, BORDER_BLUE));
        JButton journalRefresh = createSecondaryButton("REFRESH"); journalRefresh.setPreferredSize(refreshBtnSize); journalRefresh.setMinimumSize(refreshBtnSize); journalRefresh.setMaximumSize(refreshBtnSize); journalRefresh.addActionListener(e -> withProgress("JOURNAL","Loading journals...", d-> loadJournals())); journalBtns.add(journalRefresh);
        journalCard.add(journalBtns, BorderLayout.SOUTH);
        tabs.addTab("JOURNAL", journalCard);

        productionPanel = new ProductionPanel(); woTable = productionPanel.getWoTable(); woModel = productionPanel.getWoModel(); bomTable = productionPanel.getBomTable(); bomModel = productionPanel.getBomModel();
        woTable.setRowHeight(21); woTable.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); bomTable.setRowHeight(21); bomTable.setFont(new Font(FONT_MAIN, Font.PLAIN, 10));
        if(woTable.getColumnCount()>5) woTable.getColumnModel().getColumn(5).setCellRenderer(new javax.swing.table.DefaultTableCellRenderer(){ public java.awt.Component getTableCellRendererComponent(JTable t,Object v,boolean sel,boolean foc,int r,int c){ JProgressBar pb=new JProgressBar(0,100); pb.setValue(v instanceof Number?((Number)v).intValue():0); pb.setStringPainted(true); pb.setForeground(v instanceof Number && ((Number)v).intValue()>=100?SUCCESS:NAVY); if(sel) pb.setBackground(t.getSelectionBackground()); return pb; } });
        JPanel prodTab = productionPanel;
        JPanel prodBtns = new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); prodBtns.setBackground(CARD_BG); prodBtns.setBorder(new MatteBorder(1,0,0,0, BORDER_BLUE));
        JButton woCreate = createPrimaryButton("CREATE WO", NAVY); woCreate.setPreferredSize(refreshBtnSize); woCreate.setMinimumSize(refreshBtnSize); woCreate.setMaximumSize(refreshBtnSize); woCreate.addActionListener(e -> dialogCreateWO()); prodBtns.add(woCreate);
        JButton woComplete = createPrimaryButton("COMPLETE WO", SUCCESS); woComplete.setPreferredSize(refreshBtnSize); woComplete.setMinimumSize(refreshBtnSize); woComplete.setMaximumSize(refreshBtnSize); woComplete.addActionListener(e -> withProgress("PRODUCTION","Completing work order...", d-> completeWO())); prodBtns.add(woComplete);
        JButton bomAdd = createSecondaryButton("ADD BOM"); bomAdd.setPreferredSize(refreshBtnSize); bomAdd.setMinimumSize(refreshBtnSize); bomAdd.setMaximumSize(refreshBtnSize); bomAdd.addActionListener(e -> dialogAddBom()); prodBtns.add(bomAdd);
        JButton prodRefresh = createGhostButton("REFRESH"); prodRefresh.setPreferredSize(refreshBtnSize); prodRefresh.setMinimumSize(refreshBtnSize); prodRefresh.setMaximumSize(refreshBtnSize); prodRefresh.addActionListener(e -> withProgress("PRODUCTION","Loading production data...", d-> loadProduction())); prodBtns.add(prodRefresh);
        prodTab.add(prodBtns, BorderLayout.SOUTH);
        tabs.addTab("PRODUCTION", prodTab);
        JPanel dashTab = createCard(); dashTab.setLayout(new BorderLayout(0,0));
        dashTab.add(createCardHeader("DASHBOARD | OEE & CHARTS", "JFreeChart | OEE = Availability x Performance x Quality"), BorderLayout.NORTH);
        DashboardChartPanel chartPanel = new DashboardChartPanel();
        JPanel oeeWrapper = new JPanel(new BorderLayout(0,0)); oeeWrapper.setBackground(Color.WHITE);
        oeeWrapper.add(dashKpiPanel(), BorderLayout.NORTH);
        oeeWrapper.add(chartPanel, BorderLayout.CENTER);
        JPanel oeeBar = DashboardChartPanel.createOeePanel(hmiPanel.getCycles(), hmiPanel.getMode());
        oeeWrapper.add(oeeBar, BorderLayout.SOUTH);
        dashTab.add(oeeWrapper, BorderLayout.CENTER);
        JPanel dashBtns = new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); dashBtns.setBackground(CARD_BG); dashBtns.setBorder(new MatteBorder(1,0,0,0, BORDER_BLUE));
        JButton dashRefresh = createSecondaryButton("REFRESH CHARTS"); dashRefresh.setPreferredSize(refreshBtnSize); dashRefresh.setMinimumSize(refreshBtnSize); dashRefresh.setMaximumSize(refreshBtnSize); dashRefresh.addActionListener(e -> { dashTab.removeAll(); dashTab.add(createCardHeader("DASHBOARD | OEE & CHARTS", "JFreeChart | OEE = Availability x Performance x Quality"), BorderLayout.NORTH); DashboardChartPanel cp=new DashboardChartPanel(); JPanel ow=new JPanel(new BorderLayout(0,0)); ow.setBackground(Color.WHITE); ow.add(dashKpiPanel(), BorderLayout.NORTH); ow.add(cp, BorderLayout.CENTER); ow.add(DashboardChartPanel.createOeePanel(hmiPanel.getCycles(), hmiPanel.getMode()), BorderLayout.SOUTH); dashTab.add(ow, BorderLayout.CENTER); dashTab.add(dashBtns, BorderLayout.SOUTH); dashTab.revalidate(); dashTab.repaint(); }); dashBtns.add(dashRefresh);
        dashTab.add(dashBtns, BorderLayout.SOUTH);
        tabs.addTab("DASHBOARD", dashTab);

        tabs.addChangeListener(e -> {
            int idx=tabs.getSelectedIndex();
            if(idx==1) withProgress("LEDGER","Loading ledger...", d-> loadLedger());
            if(idx==2) withProgress("JOURNAL","Loading journals...", d-> loadJournals());
            if(idx==3) withProgress("PRODUCTION","Loading production...", d-> loadProduction());
        });

        split.setRightComponent(tabs);

        // Dark left rail (Track B redesign): primary navigation, Payroll excluded per plan §Phase 3B
        JPanel rail = new JPanel(); rail.setLayout(new BoxLayout(rail, BoxLayout.Y_AXIS)); rail.setBackground(NAVY_DARK);
        rail.setBorder(new EmptyBorder(14, 10, 14, 10)); rail.setPreferredSize(new Dimension(192, 0));
        JLabel railTitle = new JLabel("I.M.S."); railTitle.setFont(new Font(FONT_MAIN, Font.BOLD, 16)); railTitle.setForeground(TEXT_ON_DARK); railTitle.setBorder(new EmptyBorder(0,6,2,0)); rail.add(railTitle);
        JLabel railSub = new JLabel("Manufacturing Suite"); railSub.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); railSub.setForeground(TEXT_SECONDARY); railSub.setBorder(new EmptyBorder(0,6,8,0)); rail.add(railSub);
        // Global search (Ctrl+K) — full rail width, right below the brand
        globalSearchField = new JTextField();
        globalSearchField.setToolTipText("Search catalog (Ctrl+K)");
        globalSearchField.setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
        globalSearchField.setMaximumSize(new Dimension(172, 30)); globalSearchField.setPreferredSize(new Dimension(172, 30));
        globalSearchField.addActionListener(e->{ String q=globalSearchField.getText(); if(searchField!=null){ searchField.setText(q); searchField.requestFocusInWindow(); } try{ loadProducts(); }catch(Exception ignored){} });
        rail.add(globalSearchField); rail.add(Box.createVerticalStrut(10));
        java.util.List<JButton> railBtns = new java.util.ArrayList<>();
        java.util.function.Consumer<JButton> railItem = labelBtn -> { labelBtn.setMaximumSize(new Dimension(172, 36)); railBtns.add(labelBtn); rail.add(labelBtn); rail.add(Box.createVerticalStrut(2)); };
        Runnable syncRail = () -> { int si = tabs.getSelectedIndex(); for(int i=0;i<railBtns.size();i++){ boolean on = (i==1 && si==0) || (i==2 && si==3) || (i==3 && si==1) || (i==4 && si==2) || (i==5 && si==4); railBtns.get(i).setBackground(on ? new Color(30,64,175) : NAVY_DARK); } };
        JButton rCatalog = railButton("CATALOG"); rCatalog.addActionListener(e->{ if(searchField!=null) searchField.requestFocusInWindow(); }); railItem.accept(rCatalog);
        JButton rCart = railButton("POS / CART"); rCart.addActionListener(e->{ tabs.setSelectedIndex(0); syncRail.run(); }); railItem.accept(rCart);
        JButton rProd = railButton("PRODUCTION"); rProd.addActionListener(e->{ tabs.setSelectedIndex(3); syncRail.run(); }); railItem.accept(rProd);
        JButton rLedger = railButton("LEDGER"); rLedger.addActionListener(e->{ tabs.setSelectedIndex(1); syncRail.run(); }); railItem.accept(rLedger);
        JButton rJournal = railButton("JOURNAL"); rJournal.addActionListener(e->{ tabs.setSelectedIndex(2); syncRail.run(); }); railItem.accept(rJournal);
        JButton rDash = railButton("DASHBOARD"); rDash.addActionListener(e->{ tabs.setSelectedIndex(4); syncRail.run(); refreshDashboardKpis(); }); railItem.accept(rDash);
        JButton rDms = railButton("DOCUMENTS (DMS)"); rDms.addActionListener(e-> showDmsWorkbench()); railItem.accept(rDms);
        rail.add(Box.createVerticalStrut(10));
        JButton rZ = railButton("Z-REPORT"); rZ.addActionListener(e-> withProgress("Z-REPORT","Generating daily close...", d-> generateZReport())); railItem.accept(rZ);
        JButton rBackup = railButton("BACKUP DB"); rBackup.addActionListener(e-> withProgress("BACKUP","Backing up database...", d-> doBackup())); railItem.accept(rBackup);
        JButton rSettings = railButton("SETTINGS"); rSettings.addActionListener(e-> showSettings()); railItem.accept(rSettings);
        rail.add(Box.createVerticalGlue());
        tabs.addChangeListener(e -> syncRail.run());
        syncRail.run();

        JPanel body = new JPanel(new BorderLayout(0,0)); body.setBackground(LIGHT_BG);
        body.add(rail, BorderLayout.WEST);
        body.add(split, BorderLayout.CENTER);
        add(body, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)); footer.setBackground(NAVY_DARK); footer.setBorder(new EmptyBorder(5, 14, 5, 14));
        JLabel foot = new JLabel("I.M.S | MANUFACTURING TERMINAL | data/pos_erp.db | USER: " + currentUser.username);
        foot.setFont(new Font(FONT_MAIN, Font.PLAIN, 12)); foot.setForeground(new Color(170,200,235)); footer.add(foot);
        JLabel logHint = new JLabel("LOGS: data/logs/ | KEYS: data/logs/keylog-*.log");
        logHint.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); logHint.setForeground(new Color(120,150,180)); footer.add(logHint);
        footDmsLabel = new JLabel("DMS PENDING: —"); footDmsLabel.setFont(new Font(FONT_MAIN, Font.BOLD, 11)); footDmsLabel.setForeground(new Color(240,200,120)); footer.add(footDmsLabel);
        footPrinterLabel = new JLabel("PRINTER: —"); footPrinterLabel.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); footPrinterLabel.setForeground(new Color(170,200,235)); footer.add(footPrinterLabel);
        new Timer(30000, e -> refreshStatusBar()).start();
        add(footer, BorderLayout.SOUTH);

        withProgress("INIT","Loading catalog...", d-> loadProducts());
        loadProduction();
    }

    private String getVersion(){
        try{ java.util.Properties p=new java.util.Properties(); try(java.io.InputStream is=getClass().getResourceAsStream("/version.properties")){ if(is!=null) p.load(is); } String v=p.getProperty("version"); if(v!=null) return v; }catch(Exception e){}
        try{ java.io.File f=new java.io.File("VERSION.md"); if(f.exists()){ String c=new String(java.nio.file.Files.readAllBytes(f.toPath())); java.util.regex.Matcher m=java.util.regex.Pattern.compile("## \\[([0-9.]+)\\]").matcher(c); if(m.find()) return m.group(1); }}catch(Exception e){}
        return DatabaseManager.getSetting("app_version","1.0.0");
    }

    private void installKeyLogger(){
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e->{
            if(e.getID()==KeyEvent.KEY_TYPED || e.getID()==KeyEvent.KEY_PRESSED){
                try{ com.pos.core.AppLogger.logKey(currentUser!=null?currentUser.username:"UNKNOWN", e); }catch(Exception ex){}
            }
            return false;
        });
    }

    private boolean showLogin(){
        // Professional readable login panel - centered card with header
        JDialog dlg = new JDialog((Frame)null, "I.M.S - Operator Login", true);
        dlg.setSize(440, 360); dlg.setLocationRelativeTo(null); dlg.setLayout(new BorderLayout(0,0));
        dlg.getContentPane().setBackground(Color.WHITE);
        // Header
        JPanel header = new JPanel(new BorderLayout(0,4)); header.setBackground(UiTheme.NAVY_DARK); header.setBorder(new EmptyBorder(18,20,16,20));
        JLabel hTitle = new JLabel("Industrial Manufacturing Suite"); hTitle.setFont(UiTheme.fontSegoe(Font.BOLD, 16)); hTitle.setForeground(Color.WHITE);
        JLabel hSub = new JLabel("Operator Login  •  Secure Terminal"); hSub.setFont(UiTheme.fontMain(Font.PLAIN, 11)); hSub.setForeground(new Color(180,210,255));
        JLabel hVer = new JLabel(""); hVer.setFont(UiTheme.fontMain(Font.PLAIN, 9)); hVer.setForeground(new Color(140,170,210));
        JPanel hLeft = new JPanel(new BorderLayout(0,2)); hLeft.setOpaque(false); hLeft.add(hTitle, BorderLayout.NORTH); hLeft.add(hSub, BorderLayout.CENTER);
        header.add(hLeft, BorderLayout.WEST); header.add(hVer, BorderLayout.EAST);
        dlg.add(header, BorderLayout.NORTH);
        // Form card
        JPanel card = new JPanel(new GridBagLayout()); card.setBackground(Color.WHITE); card.setBorder(new EmptyBorder(20,24,12,24));
        GridBagConstraints gbc = new GridBagConstraints(); gbc.fill=GridBagConstraints.HORIZONTAL; gbc.insets=new Insets(0,0,6,0); gbc.gridx=0; gbc.weightx=1;
        JLabel userLbl = new JLabel("USERNAME"); userLbl.setFont(UiTheme.fontMain(Font.BOLD, 10)); userLbl.setForeground(UiTheme.NAVY_DARK);
        JTextField userF = new JTextField(); userF.setFont(UiTheme.fontMain(Font.PLAIN, 13)); userF.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(8,10,8,10))); userF.setBackground(Color.WHITE); userF.putClientProperty("JTextField.placeholderText", "Enter username");
        userF.putClientProperty("FlatLaf.style","arc: 8");
        JLabel passLbl = new JLabel("PASSWORD"); passLbl.setFont(UiTheme.fontMain(Font.BOLD, 10)); passLbl.setForeground(UiTheme.NAVY_DARK);
        JPasswordField passF = new JPasswordField(); passF.setFont(UiTheme.fontMain(Font.PLAIN, 13)); passF.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(8,10,8,10))); passF.setBackground(Color.WHITE); passF.putClientProperty("JTextField.placeholderText", "Enter password");
        passF.putClientProperty("FlatLaf.style","arc: 8");
        JCheckBox showPw = new JCheckBox("Show password"); showPw.setFont(UiTheme.fontMain(Font.PLAIN, 10)); showPw.setBackground(Color.WHITE); showPw.setForeground(new Color(80,90,110)); showPw.addActionListener(e -> passF.setEchoChar(showPw.isSelected()? (char)0 : '•'));
        JLabel hint = new JLabel("Contact admin for credentials", SwingConstants.CENTER); hint.setFont(UiTheme.fontMain(Font.PLAIN, 9)); hint.setForeground(new Color(120,130,150)); hint.setBorder(new EmptyBorder(8,0,0,0));
        gbc.gridy=0; card.add(userLbl, gbc);
        gbc.gridy=1; gbc.insets=new Insets(0,0,14,0); card.add(userF, gbc);
        gbc.gridy=2; gbc.insets=new Insets(0,0,6,0); card.add(passLbl, gbc);
        gbc.gridy=3; gbc.insets=new Insets(0,0,4,0); card.add(passF, gbc);
        gbc.gridy=4; gbc.insets=new Insets(0,0,8,0); card.add(showPw, gbc);
        gbc.gridy=5; card.add(hint, gbc);
        dlg.add(card, BorderLayout.CENTER);
        // Buttons
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0, UiTheme.BORDER_BLUE));
        JButton cancelBtn = UiFactory.createGhostButton("CANCEL"); cancelBtn.setPreferredSize(new Dimension(100,32));
        JButton loginBtn = UiFactory.createPrimaryButton("LOGIN", UiTheme.NAVY); loginBtn.setPreferredSize(new Dimension(110,32));
        btns.add(cancelBtn); btns.add(loginBtn);
        dlg.add(btns, BorderLayout.SOUTH);
        dlg.getRootPane().setDefaultButton(loginBtn);
        final boolean[] ok = {false};
        final AuthService.User[] userHolder = {null};
        loginBtn.addActionListener(e -> {
            try{
                AuthService.User u=AuthService.login(userF.getText().trim(), new String(passF.getPassword()));
                if(u==null){ com.pos.core.AppLogger.warn("AUTH", "Failed login: "+userF.getText().trim()); JOptionPane.showMessageDialog(dlg, "Invalid credentials", "Login", JOptionPane.ERROR_MESSAGE); return; }
                userHolder[0]=u; ok[0]=true; dlg.dispose();
            }catch(Exception ex){ com.pos.core.AppLogger.error("AUTH", "Login error", ex); JOptionPane.showMessageDialog(dlg, ex.getMessage(), "Login Error", JOptionPane.ERROR_MESSAGE); }
        });
        cancelBtn.addActionListener(e -> dlg.dispose());
        // Enter key handling
        userF.addActionListener(e -> passF.requestFocus());
        passF.addActionListener(e -> loginBtn.doClick());
        dlg.setVisible(true);
        if(!ok[0]) return false;
        currentUser=userHolder[0];
        try{ AuthService.log(currentUser.id, "LOGIN", "Terminal login"); com.pos.core.AppLogger.info("AUTH", "Login success: "+currentUser.username+" ["+currentUser.role+"]"); }catch(Exception ignored){}
        return true;
    }

    private void withProgress(String title, String msg, LoadingDialog.Task task){
        LoadingDialog.runWithProgress(this, title, msg, task);
    }

    private void scanBarcode(){
        String code=barcodeField.getText().trim();
        if(code.isEmpty()){ JOptionPane.showMessageDialog(this,"Enter barcode to scan"); return; }
        withProgress("SCAN","Searching barcode...", dlg->{
            String sql="SELECT p.id, p.name, p.retail_price, p.avg_cost, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id WHERE p.barcode=? GROUP BY p.id";
            try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement(sql)){
                ps.setString(1, code);
                try(ResultSet rs=ps.executeQuery()){
                    if(rs.next()){
                        String pid=rs.getString(1); String name=rs.getString(2); double price=rs.getDouble(3); double cost=rs.getDouble(4); double stock=rs.getDouble(5);
                        SwingUtilities.invokeLater(()->{
                            double qty=1; try{ qty=Double.parseDouble(scaleField.getText().trim()); }catch(Exception e){ qty=1; }
                            if(qty>stock){ JOptionPane.showMessageDialog(this,"Insufficient stock: "+stock); return; }
                            for(int i=0;i<cartItems.size();i++) if(cartItems.get(i).productId.equals(pid)){ cartItems.get(i).quantity+=qty; cartTableModel.setValueAt(cartItems.get(i).quantity,i,1); cartTableModel.setValueAt(String.format("%.2f", cartItems.get(i).quantity*price), i,3); updateCartTotals(); return; }
                            cartItems.add(new SalesService.CartItem(pid, qty, price, cost, 0));
                            cartTableModel.addRow(new Object[]{name, qty, String.format("%.2f",price), String.format("%.2f", qty*price)});
                            updateCartTotals();
                            try{ AuthService.log(currentUser.id, "SCAN", code+" -> "+name); }catch(Exception e){}
                        });
                    } else {
                        SwingUtilities.invokeLater(()-> JOptionPane.showMessageDialog(this,"Barcode not found: "+code));
                    }
                }
            }
        });
    }

    private void readScale(){
        withProgress("SCALE","Reading scale...", dlg->{
            double weight=-1;
            try{
                for(SerialPort sp: PrinterService.getAvailablePorts()){
                    sp.setBaudRate(9600); sp.setComPortTimeouts(SerialPort.TIMEOUT_READ_BLOCKING, 300, 0);
                    if(sp.openPort()){
                        try{
                            Thread.sleep(200);
                            byte[] buf=new byte[64];
                            int n=sp.readBytes(buf, 32);
                            if(n>0){
                                String s=new String(buf,0,n).trim();
                                String num=s.replaceAll("[^0-9\\.]", " ").trim().split("\\s+")[0];
                                weight=Double.parseDouble(num);
                                break;
                            }
                        }catch(Exception e){} finally{ sp.closePort(); }
                    }
                }
            }catch(Exception e){}
            double finalWeight = weight>0? weight : (0.5 + Math.random()*4.5);
            SwingUtilities.invokeLater(()->{
                scaleField.setText(String.format("%.3f", finalWeight));
                hmiPanel.setMode("RUN");
                JOptionPane.showMessageDialog(this,"Scale reading: "+String.format("%.3f KG", finalWeight)+" - will be used as QTY");
            });
        });
    }

    private void addSelectedToCartWithScale(){
        double qty=1; try{ qty=Double.parseDouble(scaleField.getText().trim()); if(qty<=0) qty=1; }catch(Exception e){ qty=1; }
        addSelectedToCart(qty);
        hmiPanel.setMode("RUN");
    }

    private DocumentListener simpleListener(Runnable r){ return new DocumentListener(){ public void insertUpdate(DocumentEvent e){r.run();} public void removeUpdate(DocumentEvent e){r.run();} public void changedUpdate(DocumentEvent e){r.run();}}; }

    private long lastActivity = System.currentTimeMillis();
    private Timer idleTimer;
    private boolean isFullscreen = false;
    private Rectangle windowedBounds = null;
    private void toggleFullscreen(){
        try{
            GraphicsDevice gd = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
            if(!isFullscreen){
                windowedBounds = getBounds();
                dispose(); setUndecorated(true);
                setExtendedState(JFrame.MAXIMIZED_BOTH);
                if(gd.isFullScreenSupported()) gd.setFullScreenWindow(this); else setVisible(true);
                setVisible(true);
                isFullscreen = true;
            } else {
                dispose(); setUndecorated(false);
                if(gd.getFullScreenWindow()==this) gd.setFullScreenWindow(null);
                setVisible(true);
                if(windowedBounds!=null) setBounds(windowedBounds);
                else setExtendedState(JFrame.NORMAL);
                isFullscreen = false;
            }
        }catch(Exception e){ JOptionPane.showMessageDialog(this,"Fullscreen failed: "+e.getMessage()); }
    }
    private void setupKeyboardShortcuts(){
        InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getRootPane().getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_K, KeyEvent.CTRL_DOWN_MASK),"globalsearch"); am.put("globalsearch", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ if(globalSearchField!=null){ globalSearchField.requestFocusInWindow(); globalSearchField.selectAll(); } }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2,0),"add"); am.put("add", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ dialogAddProduct(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3,0),"edit"); am.put("edit", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ dialogEditProduct(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4,0),"stockin"); am.put("stockin", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ dialogStockIn(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9,0),"ledger"); am.put("ledger", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ withProgress("LEDGER","Loading...", d-> loadLedger()); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F12,0),"checkout"); am.put("checkout", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ withProgress("CHECKOUT","Posting...", d-> executeCheckout()); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F11,0),"fullscreen"); am.put("fullscreen", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ toggleFullscreen(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),"clear"); am.put("clear", new AbstractAction(){ public void actionPerformed(java.awt.event.ActionEvent e){ clearCart(); }});
        // Auto-logout after 10 min idle
        idleTimer = new Timer(60000, e->{
            if(System.currentTimeMillis() - lastActivity > 10*60*1000){
                com.pos.core.AppLogger.warn("AUTH", "Auto-logout idle for "+currentUser.username);
                JOptionPane.showMessageDialog(this, "Session timed out (10 min idle) - returning to login");
                dispose();
                new PosDashboard().setVisible(true);
                ((Timer)e.getSource()).stop();
            }
        }); idleTimer.start();
        Toolkit.getDefaultToolkit().addAWTEventListener(ev->{ lastActivity=System.currentTimeMillis(); }, AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    // ---- Icon helpers disabled (app icon removed per settings) ----
    private Image loadAppIcon(){ return null; }
    private ImageIcon loadAppIconSmall(int h){ return null; }

    private JPanel createCard(){ JPanel p=new JPanel(); p.setBackground(Color.WHITE); p.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2))); p.putClientProperty("FlatLaf.style","arc: 12; borderWidth:1; borderColor:#B8D4F0; background:#FFFFFF"); return p; }
    private JPanel createCardHeader(String t,String s){ JPanel h=new JPanel(new BorderLayout()); h.setBackground(new Color(240,247,255)); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(10,14,10,14))); JLabel tl=new JLabel(t); tl.setFont(new Font("Segoe UI",Font.BOLD,11)); tl.setForeground(NAVY_DARK); JLabel sl=new JLabel(s); sl.setFont(new Font("Segoe UI",Font.PLAIN,9)); sl.setForeground(NAVY_LIGHT); h.add(tl,BorderLayout.WEST); h.add(sl,BorderLayout.EAST); h.putClientProperty("FlatLaf.style","arc: 12"); return h; }
    private void styleTable(JTable t){ JTableHeader hdr=t.getTableHeader(); hdr.setBackground(NAVY_DARK); hdr.setForeground(Color.WHITE); hdr.setFont(new Font("Segoe UI",Font.BOLD,10)); hdr.setBorder(new LineBorder(NAVY_DARK,1,false)); hdr.setPreferredSize(new Dimension(hdr.getWidth(),28)); ((DefaultTableCellRenderer)hdr.getDefaultRenderer()).setHorizontalAlignment(SwingConstants.CENTER); t.setFont(new Font("Segoe UI",Font.PLAIN,11)); t.setRowHeight(28); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0,0)); t.setSelectionBackground(new Color(219,234,254)); t.setSelectionForeground(TEXT_DARK); t.setGridColor(new Color(226,232,240)); t.setBackground(Color.WHITE); t.setFillsViewportHeight(true); t.putClientProperty("FlatLaf.style","rowHeight:28; showHorizontalLines:false; showVerticalLines:false"); }
    private JButton createPrimaryButton(String txt,Color bg){ JButton b=new JButton(txt); b.setFont(new Font("Segoe UI",Font.BOLD,11)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderWidth:0; font: bold"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private JButton createSecondaryButton(String txt){ JButton b=new JButton(txt); b.setFont(new Font("Segoe UI",Font.BOLD,10)); b.setBackground(Color.WHITE); b.setForeground(NAVY_DARK); b.setFocusPainted(false); b.setBorder(new LineBorder(BORDER_BLUE,1,true)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderColor:#B8D4F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private JButton createGhostButton(String txt){ JButton b=new JButton(txt); b.setFont(new Font("Segoe UI",Font.PLAIN,10)); b.setBackground(new Color(248,250,252)); b.setForeground(NAVY_LIGHT); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; background:#F8FAFC; borderColor:#E2E8F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private JButton createHeaderButton(String txt){ JButton b=new JButton(txt); b.setFont(new Font("Segoe UI",Font.BOLD,10)); b.setBackground(new Color(30, 65, 110)); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,10,6,10)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 8; background:#1E3A5F; hoverBackground:#2A4A7A; borderWidth:0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private JTextField createStyledField(String txt,int cols){ JTextField f=new JTextField(txt,cols); f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setBackground(Color.WHITE); return f; }
    private JLabel styledLabel(String txt,Color c){ JLabel l=new JLabel(txt); l.setFont(new Font(FONT_MAIN,Font.BOLD,9)); l.setForeground(c); return l; }
    private JPanel sectionPanel(String title, String[] labels, JComponent[] fields){
        JPanel content=new JPanel(new GridLayout(0,2,8,8)); content.setBackground(Color.WHITE);
        for(int i=0;i<labels.length && i<fields.length;i++){ content.add(styledLabel(labels[i], NAVY_DARK)); content.add(fields[i]); }
        JPanel sec=new JPanel(new BorderLayout(0,0)); sec.setBackground(Color.WHITE);
        sec.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(6,6,6,6)));
        sec.putClientProperty("FlatLaf.style","arc: 10");
        JButton toggle=new JButton("▼ "+title); toggle.setFont(new Font(FONT_MAIN, Font.BOLD, 10)); toggle.setForeground(NAVY_DARK); toggle.setBackground(new Color(240,247,255)); toggle.setFocusPainted(false); toggle.setBorder(new EmptyBorder(6,10,6,10)); toggle.setHorizontalAlignment(SwingConstants.LEFT);
        toggle.putClientProperty("FlatLaf.style","arc: 8");
        JPanel headerP=new JPanel(new BorderLayout(0,0)); headerP.setBackground(new Color(240,247,255)); headerP.setBorder(new MatteBorder(0,0,1,0, BORDER_BLUE)); headerP.add(toggle, BorderLayout.CENTER);
        sec.add(headerP, BorderLayout.NORTH); sec.add(content, BorderLayout.CENTER);
        final boolean[] collapsed={false};
        toggle.addActionListener(e->{ collapsed[0]=!collapsed[0]; content.setVisible(!collapsed[0]); toggle.setText((collapsed[0]?"► ":"▼ ")+title); sec.revalidate(); sec.repaint(); });
        sec.setMaximumSize(new Dimension(Short.MAX_VALUE, sec.getPreferredSize().height));
        return sec;
    }

    private void filterProducts(){ String q = searchField.getText().trim().toLowerCase(); loadProducts(q.isEmpty()?null:q); }

    private void loadProducts(){ loadProducts(null); }
    private void loadProducts(String filter){
        productTableModel.setRowCount(0);
        int lowStockCount=0;
        String sql = "SELECT p.id, p.sku, p.name, p.retail_price, p.avg_cost, p.category, p.reorder_level, COALESCE((SELECT SUM(quantity_change) FROM stock_ledger sl WHERE sl.product_id=p.id),0) as stock FROM products p ";
        boolean hasFilter = filter!=null && !filter.isEmpty();
        if(hasFilter) sql += "WHERE LOWER(p.sku) LIKE ? OR LOWER(p.barcode) LIKE ? OR LOWER(p.name) LIKE ? OR LOWER(p.category) LIKE ? ";
        sql += "ORDER BY p.created_at DESC";
        try (Connection conn = DatabaseManager.connect(); PreparedStatement ps = conn.prepareStatement(sql)) {
            if(hasFilter){ String pat="%"+filter+"%"; ps.setString(1,pat); ps.setString(2,pat); ps.setString(3,pat); ps.setString(4,pat); }
            try (ResultSet rs = ps.executeQuery()) {
                while(rs.next()){
                    double stock=rs.getDouble("stock"); int reorder=rs.getInt("reorder_level");
                    if(stock<=reorder) lowStockCount++;
                    productTableModel.addRow(new Object[]{ rs.getString("id"), rs.getString("sku"), rs.getString("name"), rs.getDouble("retail_price"), rs.getDouble("avg_cost"), stock, rs.getString("category"), reorder });
                }
            }
        } catch(Exception e){ com.pos.core.AppLogger.error("CATALOG", "Load failed", e); JOptionPane.showMessageDialog(this,"Load failed: "+e.getMessage()); }
        if(lowStockCount>0){ reorderAlertLabel.setText("[LOW] "+lowStockCount); reorderAlertLabel.setVisible(true); hmiPanel.setFault(lowStockCount>3); com.pos.core.AppLogger.warn("INVENTORY", lowStockCount+" products at/below reorder"); }
        else reorderAlertLabel.setVisible(false);
        updateCartTotals();
        // refresh category chips (list view, no cards)
        updateCategoryChips();
    }

    private void updateCategoryChips(){
        if(categoryPanel==null) return;
        // Avoid rebuilding if categories unchanged? For simplicity rebuild each load
        categoryPanel.removeAll();
        // All chip
        JButton allBtn=createCategoryChip("All", "All".equals(selectedCategory));
        allBtn.addActionListener(e->{ selectedCategory="All"; loadProducts(searchField.getText().trim().isEmpty()?null:searchField.getText().trim().toLowerCase()); });
        categoryPanel.add(allBtn);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT DISTINCT category FROM products ORDER BY category")){
            while(rs.next()){
                String cat=rs.getString(1); if(cat==null||cat.isEmpty()) continue;
                JButton b=createCategoryChip(cat, cat.equals(selectedCategory));
                String catF=cat;
                b.addActionListener(e->{ selectedCategory=catF; loadProducts(searchField.getText().trim().isEmpty()?null:searchField.getText().trim().toLowerCase()); });
                categoryPanel.add(b);
            }
        }catch(Exception ignored){}
        // count chip
        JLabel count=new JLabel(productTableModel.getRowCount()+" items"); count.setFont(new Font("Segoe UI",Font.PLAIN,10)); count.setForeground(new Color(100,116,139)); count.setBorder(new EmptyBorder(0,8,0,0));
        categoryPanel.add(count);
        categoryPanel.revalidate(); categoryPanel.repaint();
    }

    private JButton createCategoryChip(String text, boolean selected){
        JButton b=new JButton(text); b.setFont(new Font("Segoe UI", selected? Font.BOLD:Font.PLAIN, 11));
        b.setFocusPainted(false); b.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        if(selected){ b.setBackground(NAVY); b.setForeground(Color.WHITE); b.setBorder(new CompoundBorder(new LineBorder(NAVY_DARK,1,false), new EmptyBorder(4,12,4,12))); }
        else { b.setBackground(Color.WHITE); b.setForeground(NAVY); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,12,4,12))); }
        b.setOpaque(true);
        return b;
    }

    private void refreshProductCardGrid(){
        if(productCardGrid==null) return;
        productCardGrid.removeAll();
        // Apply category filter on top of search filter already in model
        int added=0;
        for(int i=0;i<productTableModel.getRowCount();i++){
            String cat=(String)productTableModel.getValueAt(i,6);
            if(!"All".equals(selectedCategory) && !selectedCategory.equals(cat)) continue;
            String id=(String)productTableModel.getValueAt(i,0);
            String sku=(String)productTableModel.getValueAt(i,1);
            String name=(String)productTableModel.getValueAt(i,2);
            double price=((Number)productTableModel.getValueAt(i,3)).doubleValue();
            double stock=((Number)productTableModel.getValueAt(i,5)).doubleValue();
            int reorder=((Number)productTableModel.getValueAt(i,7)).intValue();
            boolean low = stock <= reorder;
            JPanel card=createProductCard(id, sku, name, price, stock, cat, low, i);
            productCardGrid.add(card);
            added++;
        }
        if(added==0){
            JLabel empty=new JLabel("No products — try another category or search", SwingConstants.CENTER);
            empty.setFont(new Font("Segoe UI",Font.PLAIN,12)); empty.setForeground(new Color(100,116,139));
            empty.setBorder(new EmptyBorder(20,10,20,10));
            productCardGrid.add(empty);
        }
        // Adjust grid cols based on width: keep 3 cols, but if added <3, fill
        productCardGrid.revalidate(); productCardGrid.repaint();
    }

    private JPanel createProductCard(String id, String sku, String name, double price, double stock, String category, boolean low, int rowIndex){
        JPanel card=new JPanel(new BorderLayout(0,6)); card.setBackground(Color.WHITE);
        card.setBorder(new CompoundBorder(new LineBorder(low? new Color(252,165,165): new Color(226,232,240),1,false), new EmptyBorder(10,10,10,10)));
        card.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        // Top: category badge + stock
        JPanel top=new JPanel(new BorderLayout(4,0)); top.setBackground(Color.WHITE);
        JLabel catLabel=new JLabel(category); catLabel.setFont(new Font("Segoe UI",Font.BOLD,9)); catLabel.setForeground(NAVY_LIGHT); catLabel.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(2,6,2,6))); catLabel.setOpaque(true); catLabel.setBackground(new Color(240,247,255));
        top.add(catLabel, BorderLayout.WEST);
        JLabel stockLabel=new JLabel(stock>0? String.format("%.0f in stock", stock): "OUT OF STOCK"); stockLabel.setFont(new Font("Segoe UI",Font.PLAIN,9)); stockLabel.setForeground(low? new Color(180,35,24): new Color(16,120,80));
        top.add(stockLabel, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);
        // Center: visual placeholder + name
        JPanel center=new JPanel(new BorderLayout(0,4)); center.setBackground(Color.WHITE);
        // Image placeholder (simple colored box with SKU initials)
        JPanel imgBox=new JPanel(new BorderLayout()); imgBox.setBackground(low? new Color(255,241,242): new Color(240,247,255)); imgBox.setBorder(new LineBorder(new Color(226,232,240),1,false));
        JLabel imgLabel=new JLabel(sku.length()>=2? sku.substring(0,2).toUpperCase(): sku, SwingConstants.CENTER); imgLabel.setFont(new Font("Segoe UI",Font.BOLD,14)); imgLabel.setForeground(NAVY); imgLabel.setBorder(new EmptyBorder(12,8,12,8));
        imgBox.add(imgLabel, BorderLayout.CENTER);
        center.add(imgBox, BorderLayout.NORTH);
        JLabel nameLabel=new JLabel("<html><div style='width:150px; text-align:center;'>"+name+"</div></html>", SwingConstants.CENTER); nameLabel.setFont(new Font("Segoe UI",Font.BOLD,11)); nameLabel.setForeground(TEXT_DARK);
        center.add(nameLabel, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);
        // Bottom: price + add button + qty
        JPanel bottom=new JPanel(new BorderLayout(4,0)); bottom.setBackground(Color.WHITE);
        JLabel priceLabel=new JLabel(money(price)); priceLabel.setFont(new Font("Segoe UI",Font.BOLD,14)); priceLabel.setForeground(NAVY_DARK);
        bottom.add(priceLabel, BorderLayout.WEST);
        JPanel action=new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0)); action.setBackground(Color.WHITE);
        JTextField qty=new JTextField("1", 3); qty.setFont(new Font("Segoe UI",Font.PLAIN,11)); qty.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(3,6,3,6)));
        JButton addBtn=new JButton("+"); addBtn.setFont(new Font("Segoe UI",Font.BOLD,11)); addBtn.setBackground(SUCCESS); addBtn.setForeground(Color.WHITE); addBtn.setFocusPainted(false); addBtn.setBorder(new EmptyBorder(4,8,4,8)); addBtn.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        addBtn.addActionListener(e->{
            try{ double q=Double.parseDouble(qty.getText().trim()); if(q<=0) throw new NumberFormatException(); productTable.setRowSelectionInterval(rowIndex,rowIndex); addSelectedToCart(q); }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Qty must be >0"); }
        });
        card.addMouseListener(new java.awt.event.MouseAdapter(){ public void mouseClicked(java.awt.event.MouseEvent e){ if(e.getClickCount()==2){ productTable.setRowSelectionInterval(rowIndex,rowIndex); addSelectedToCart(1); } else { productTable.setRowSelectionInterval(rowIndex,rowIndex); } }});
        action.add(qty); action.add(addBtn);
        bottom.add(action, BorderLayout.EAST);
        card.add(bottom, BorderLayout.SOUTH);
        // Hover effect
        card.addMouseListener(new java.awt.event.MouseAdapter(){ public void mouseEntered(java.awt.event.MouseEvent e){ card.setBorder(new CompoundBorder(new LineBorder(BLUE_MID,1,false), new EmptyBorder(10,10,10,10))); } public void mouseExited(java.awt.event.MouseEvent e){ card.setBorder(new CompoundBorder(new LineBorder(low? new Color(252,165,165): new Color(226,232,240),1,false), new EmptyBorder(10,10,10,10))); }});
        return card;
    }

    private void loadLedger(){
        ledgerModel.setRowCount(0);
        try (Connection conn=DatabaseManager.connect(); Statement st=conn.createStatement();
             ResultSet rs=st.executeQuery("SELECT sl.created_at, p.sku, p.name, sl.quantity_change, sl.unit_cost, sl.movement_type, sl.reference_id, sl.notes FROM stock_ledger sl JOIN products p ON p.id=sl.product_id ORDER BY sl.created_at DESC LIMIT 200")) {
            while(rs.next()) ledgerModel.addRow(new Object[]{ rs.getString(1), rs.getString(2), rs.getString(3), rs.getDouble(4), rs.getDouble(5), rs.getString(6), rs.getString(7), rs.getString(8)==null?"":rs.getString(8) });
        } catch(Exception e){ com.pos.core.AppLogger.error("LEDGER", "Load failed", e); JOptionPane.showMessageDialog(this,e.getMessage()); }
    }

    private void showLedgerProfile(){
        int r=ledgerTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select a ledger row (or double-click)"); return; }
        String dt=String.valueOf(ledgerModel.getValueAt(r,0)), sku=String.valueOf(ledgerModel.getValueAt(r,1)), prod=String.valueOf(ledgerModel.getValueAt(r,2));
        String chg=String.valueOf(ledgerModel.getValueAt(r,3)), cost=String.valueOf(ledgerModel.getValueAt(r,4)), type=String.valueOf(ledgerModel.getValueAt(r,5)), ref=String.valueOf(ledgerModel.getValueAt(r,6)), notes=String.valueOf(ledgerModel.getValueAt(r,7));
        StringBuilder sb=new StringBuilder();
        sb.append("REF: ").append(ref).append("\nTYPE: ").append(type).append("\nDATE: ").append(dt).append("\n");
        sb.append("PRODUCT: ").append(prod).append(" [").append(sku).append("]\nQTY CHANGE: ").append(chg).append("\nUNIT COST: ").append(cost).append("\nNOTES: ").append(notes).append("\n\n");
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT je.posted_at, je.reference_no, je.narration, a.account_code||' '||a.account_name, jl.debit, jl.credit FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id JOIN accounts a ON a.id=jl.account_id WHERE je.reference_no=? ORDER BY jl.rowid")){
            ps.setString(1,ref);
            try(ResultSet rs=ps.executeQuery()){ sb.append("JOURNAL (double-entry):\n"); boolean any=false; while(rs.next()){ any=true; sb.append(String.format("  %s | %s | %s | D %.2f C %.2f\n", rs.getString(1), rs.getString(2), rs.getString(4), rs.getDouble(5), rs.getDouble(6))); } if(!any) sb.append("  (no journal linked)\n"); }
        }catch(Exception ex){ sb.append("Journal lookup failed: "+ex.getMessage()); }
        JTextArea ta=new JTextArea(sb.toString(),14,50); ta.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); ta.setEditable(false); ta.setCaretPosition(0);
        JScrollPane sp=new JScrollPane(ta); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        JOptionPane.showMessageDialog(this,sp,"LEDGER PROFILE | "+ref,JOptionPane.PLAIN_MESSAGE);
    }

    private void loadJournals(){
        journalModel.setRowCount(0); journalLinesArea.setText("");
        try (Connection conn=DatabaseManager.connect(); Statement st=conn.createStatement();
             ResultSet rs=st.executeQuery("SELECT je.posted_at, je.reference_no, je.narration, a.account_code||' '||a.account_name as acct, jl.debit, jl.credit FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id JOIN accounts a ON a.id=jl.account_id ORDER BY je.posted_at DESC, je.reference_no LIMIT 300")) {
            while(rs.next()) journalModel.addRow(new Object[]{ rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), String.format("%.2f",rs.getDouble(5)), String.format("%.2f",rs.getDouble(6)) });
        } catch(Exception e){ com.pos.core.AppLogger.error("JOURNAL", "Load failed", e); JOptionPane.showMessageDialog(this,e.getMessage()); }
        try (Connection conn=DatabaseManager.connect(); Statement st=conn.createStatement();
             ResultSet rs=st.executeQuery("SELECT COUNT(*), SUM(debit), SUM(credit) FROM journal_lines WHERE journal_entry_id IN (SELECT id FROM journal_entries WHERE DATE(posted_at)=CURRENT_DATE)")) {
            if(rs.next()) journalLinesArea.setText(String.format("TODAY - Lines: %d | Debit %.2f | Credit %.2f | Balanced: %s | 1200<->1010/2010 4010<->1010 5010<->1200 5090<->1200", rs.getInt(1), rs.getDouble(2), rs.getDouble(3), Math.abs(rs.getDouble(2)-rs.getDouble(3))<0.01?"YES":"NO"));
        } catch(Exception e){ journalLinesArea.setText(e.getMessage()); }
    }

    private JButton railButton(String text){
        JButton b = new JButton(text);
        b.setFont(new Font(FONT_MAIN, Font.BOLD, 11)); b.setForeground(TEXT_ON_DARK); b.setBackground(NAVY_DARK);
        b.setFocusPainted(false); b.setBorder(new EmptyBorder(8, 12, 8, 12)); b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setPreferredSize(new Dimension(172, 36)); b.setMinimumSize(new Dimension(172, 36));
        return b;
    }

    private void showDmsWorkbench(){
        JDialog dlg = new JDialog(this, "DMS Workbench", true);
        dlg.setSize(980, 560); dlg.setLocationRelativeTo(this); dlg.setLayout(new BorderLayout(0,0));
        JPanel head = new JPanel(new BorderLayout()); head.setBackground(NAVY_DARK); head.setBorder(new EmptyBorder(12,16,10,16));
        JLabel ht = new JLabel("DMS WORKBENCH"); ht.setFont(new Font(FONT_MAIN, Font.BOLD, 13)); ht.setForeground(TEXT_ON_DARK); head.add(ht, BorderLayout.WEST);
        dlg.add(head, BorderLayout.NORTH);

        DefaultTableModel dm = new DefaultTableModel(new String[]{"CODE","TITLE","TYPE","VERSION","STATUS"},0){ public boolean isCellEditable(int r,int c){return false;} };
        JTable dt = new JTable(dm); dt.setRowHeight(21); dt.setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
        Runnable reloadDocs = () -> {
            dm.setRowCount(0);
            try{ for(java.util.Map<String,Object> d : DmsService.listDocuments(null,null,null,null,null)) dm.addRow(new Object[]{d.get("doc_code"), d.get("title"), d.get("doc_type"), d.get("current_version"), d.get("status")}); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, "Load failed: "+ex.getMessage()); }
        };

        JPanel right = new JPanel(new BorderLayout(0,8)); right.setBackground(CARD_BG); right.setBorder(new EmptyBorder(12,12,12,12));
        JLabel dropLbl = new JLabel("<html><center>Drag & drop files here<br>or use UPLOAD FILE</center></html>", SwingConstants.CENTER);
        dropLbl.setFont(new Font(FONT_MAIN, Font.BOLD, 12)); dropLbl.setForeground(NAVY);
        dropLbl.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,2,true), new EmptyBorder(18,18,18,18))); dropLbl.setPreferredSize(new Dimension(280,110));
        JComboBox<String> typeCombo = new JComboBox<>(new String[]{"DRAWING","BOM","PO","RECEIPT","Z_REPORT","ISO","OTHER"});
        JLabel selLbl = new JLabel("Select a document on the left."); selLbl.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); selLbl.setBorder(new EmptyBorder(4,0,0,0));
        java.util.List<String> docIds = new java.util.ArrayList<>();
        Runnable rebuildIds = () -> { docIds.clear(); try{ for(java.util.Map<String,Object> d : DmsService.listDocuments(null,null,null,null,null)) docIds.add((String)d.get("id")); }catch(Exception ignored){} };
        rebuildIds.run();
        java.util.function.Consumer<File> uploadFile = file -> {
            try{
                byte[] bytes = java.nio.file.Files.readAllBytes(file.toPath());
                String actor = currentUser!=null?currentUser.username:"api";
                if(dt.getSelectedRow()>=0 && JOptionPane.showConfirmDialog(dlg,"Add as new version of selected document?\nYes = new version · No = new document","Upload",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                    String id = docIds.get(dt.getSelectedRow());
                    DmsService.addVersion(id, bytes, file.getName(), java.nio.file.Files.probeContentType(file.toPath()), actor);
                } else {
                    DmsService.createDocument(bytes, file.getName(), java.nio.file.Files.probeContentType(file.toPath()), (String)typeCombo.getSelectedItem(), file.getName(), null, null, actor);
                }
                rebuildIds.run(); reloadDocs.run(); refreshDashboardKpis();
                JOptionPane.showMessageDialog(dlg, "Uploaded: "+file.getName());
            }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, "Upload failed: "+ex.getMessage()); }
        };
        dropLbl.setTransferHandler(new TransferHandler(){
            public boolean canImport(TransferSupport s){ return s.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor); }
            public boolean importData(TransferSupport s){
                try{ java.util.List<File> files = (java.util.List<File>) s.getTransferable().getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor); if(!files.isEmpty()) uploadFile.accept(files.get(0)); return true; }catch(Exception e){ return false; }
            }
        });
        JButton uploadBtn = createPrimaryButton("UPLOAD FILE", NAVY); uploadBtn.setPreferredSize(new Dimension(130, BTN_H));
        uploadBtn.addActionListener(e->{ JFileChooser fc=new JFileChooser(); if(fc.showOpenDialog(dlg)==JFileChooser.APPROVE_OPTION) uploadFile.accept(fc.getSelectedFile()); });
        JPanel upRow = new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); upRow.setBackground(CARD_BG); upRow.add(uploadBtn); upRow.add(new JLabel("Type:")); upRow.add(typeCombo);
        JPanel rightTop = new JPanel(new BorderLayout(0,8)); rightTop.setBackground(CARD_BG); rightTop.add(dropLbl, BorderLayout.CENTER); rightTop.add(upRow, BorderLayout.SOUTH);
        right.add(rightTop, BorderLayout.NORTH); right.add(selLbl, BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); btns.setBackground(CARD_BG); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        JButton dlBtn = createSecondaryButton("DOWNLOAD"); dlBtn.setPreferredSize(new Dimension(130,BTN_H));
        dlBtn.addActionListener(e->{ int r=dt.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(dlg,"Select a document"); return; } try{ var dl=DmsService.download(docIds.get(r), null, currentUser.username); if(dl==null){ JOptionPane.showMessageDialog(dlg,"File not found on disk"); return; } java.awt.Desktop.getDesktop().open(dl.path().toFile()); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,"Download failed: "+ex.getMessage()); } });
        btns.add(dlBtn);
        for(String[] s : new String[][]{{"PENDING_APPROVAL","SEND FOR APPROVAL"},{"VERIFIED","VERIFY"},{"APPROVED","APPROVE"},{"ARCHIVED","ARCHIVE"}}){
            JButton b = createGhostButton(s[1]); b.setPreferredSize(new Dimension(150,BTN_H)); String st=s[0];
            b.addActionListener(e->{ int r=dt.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(dlg,"Select a document"); return; } try{ DmsService.setStatus(docIds.get(r), st, currentUser.username); rebuildIds.run(); reloadDocs.run(); refreshDashboardKpis(); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,"Status change failed: "+ex.getMessage()); } });
            btns.add(b);
        }
        JButton closeBtn = createSecondaryButton("CLOSE"); closeBtn.setPreferredSize(new Dimension(100,BTN_H)); closeBtn.addActionListener(e->dlg.dispose()); btns.add(closeBtn);
        dt.getSelectionModel().addListSelectionListener(e->{ int r=dt.getSelectedRow(); if(r>=0) selLbl.setText("Selected: "+dt.getValueAt(r,1)+" · v"+dt.getValueAt(r,3)+" · "+dt.getValueAt(r,4)); });

        JSplitPane sp = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(dt), right);
        sp.setDividerLocation(520); sp.setBorder(BorderFactory.createEmptyBorder()); sp.setBackground(LIGHT_BG);
        dlg.add(sp, BorderLayout.CENTER);
        dlg.add(btns, BorderLayout.SOUTH);
        rebuildIds.run(); reloadDocs.run();
        dlg.setVisible(true);
    }

    private JPanel dashKpiPanel(){
        if(dashKpiPanel!=null){ refreshDashboardKpis(); return dashKpiPanel; }
        dashKpiPanel = new JPanel(new GridLayout(1,4,8,8)); dashKpiPanel.setBackground(Color.WHITE); dashKpiPanel.setBorder(new EmptyBorder(8,8,8,8));
        kpiActiveWo = dashKpiCard(dashKpiPanel, "Active work orders");
        kpiPlantOutput = dashKpiCard(dashKpiPanel, "Plant output / OEE");
        kpiInvStatus = dashKpiCard(dashKpiPanel, "Inventory status");
        kpiDmsPending = dashKpiCard(dashKpiPanel, "DMS pending approvals");
        refreshDashboardKpis();
        return dashKpiPanel;
    }
    private JLabel dashKpiCard(JPanel parent, String label){
        JPanel card = new JPanel(new BorderLayout(0,2)); card.setBackground(CARD_BG); card.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,true), new EmptyBorder(8,12,8,12)));
        JLabel cap = new JLabel(label.toUpperCase()); cap.setFont(new Font(FONT_MAIN, Font.BOLD, 9)); cap.setForeground(Color.GRAY);
        JLabel val = new JLabel("—"); val.setFont(new Font(FONT_MAIN, Font.BOLD, 18)); val.setForeground(NAVY);
        card.add(cap, BorderLayout.NORTH); card.add(val, BorderLayout.CENTER);
        parent.add(card);
        return val;
    }
    private void refreshDashboardKpis(){
        try{
            int activeWo=0, lowStock=0, pending=0;
            try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement()){
                try(ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM work_orders WHERE status IS NULL OR UPPER(status)<>'COMPLETED'")){ if(rs.next()) activeWo=rs.getInt(1); }
                try(ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM (SELECT p.id FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id HAVING COALESCE(SUM(sl.quantity_change),0) <= p.reorder_level)")){ if(rs.next()) lowStock=rs.getInt(1); }
                try(ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM documents WHERE status='PENDING_APPROVAL'")){ if(rs.next()) pending=rs.getInt(1); }
            }catch(Exception ignored){}
            if(kpiActiveWo!=null) kpiActiveWo.setText(String.valueOf(activeWo));
            if(kpiPlantOutput!=null) kpiPlantOutput.setText(hmiPanel!=null ? (hmiPanel.getCycles()+" cycles · "+hmiPanel.getMode()) : "—");
            if(kpiInvStatus!=null) kpiInvStatus.setText(lowStock==0 ? "OK" : lowStock+" low");
            if(kpiDmsPending!=null) kpiDmsPending.setText(String.valueOf(pending));
            if(footDmsLabel!=null) footDmsLabel.setText("DMS PENDING: "+pending);
        }catch(Exception ignored){}
    }
    private void refreshStatusBar(){
        refreshDashboardKpis();
        try{ if(footPrinterLabel!=null) footPrinterLabel.setText("PRINTER: "+(portComboBox!=null && portComboBox.getSelectedItem()!=null ? portComboBox.getSelectedItem() : "—")); }catch(Exception ignored){}
    }

    private void loadProduction(){
        woModel.setRowCount(0); bomModel.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement();
            ResultSet rs=st.executeQuery("SELECT wo.wo_no, p.name, wo.qty, wo.status, wo.created_at, p.id, (SELECT COUNT(*) FROM documents d WHERE d.entity_id=p.id) FROM work_orders wo JOIN products p ON p.id=wo.product_id ORDER BY wo.created_at DESC LIMIT 100")){
            while(rs.next()){
                String st8=rs.getString(4);
                int prog = st8!=null && st8.equalsIgnoreCase("COMPLETED") ? 100 : (st8!=null && (st8.equalsIgnoreCase("RUNNING")||st8.equalsIgnoreCase("IN_PROGRESS"))) ? 50 : 0;
                woModel.addRow(new Object[]{ rs.getString(1), rs.getString(2), rs.getDouble(3), rs.getString(4), rs.getString(5), prog, rs.getInt(7) });
            }
        }catch(Exception e){ com.pos.core.AppLogger.error("PRODUCTION", "Load WO failed", e); }
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement();
            ResultSet rs=st.executeQuery("SELECT b.id, p1.name, p2.name, b.qty FROM bom b JOIN products p1 ON p1.id=b.product_id JOIN products p2 ON p2.id=b.component_id ORDER BY p1.name LIMIT 100")){
            while(rs.next()) bomModel.addRow(new Object[]{ rs.getString(1), rs.getString(2), rs.getString(3), rs.getDouble(4) });
        }catch(Exception e){}
    }

    private void dialogCreateWO(){
        JTextField qtyF=new JTextField("10");
        qtyF.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); qtyF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7)));
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product to create WO for"); return; }
        String pid=(String)productTableModel.getValueAt(r,0); String name=(String)productTableModel.getValueAt(r,2);
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("PRODUCT", NAVY_DARK)); p.add(new JLabel(name));
        p.add(styledLabel("QTY *", NAVY_DARK)); p.add(qtyF);
        if(JOptionPane.showConfirmDialog(this,p,"CREATE WORK ORDER",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            try{ double qty=Double.parseDouble(qtyF.getText().trim()); if(qty<=0) throw new NumberFormatException();
                String wo=ProductionService.createWorkOrder(pid, qty);
                AuthService.log(currentUser.id,"WO_CREATE",wo+" for "+name+" qty "+qty);
                com.pos.core.AppLogger.info("PRODUCTION", "WO created "+wo+" qty "+qty);
                hmiPanel.setMode("RUN"); loadProduction();
                JOptionPane.showMessageDialog(this,"Work Order created: "+wo);
            }catch(Exception e){ com.pos.core.AppLogger.error("PRODUCTION", "WO create failed", e); JOptionPane.showMessageDialog(this,e.getMessage()); }
        }
    }

    private void dialogAddBom(){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select finished product first"); return; }
        String prodId=(String)productTableModel.getValueAt(r,0);
        String compSku=JOptionPane.showInputDialog(this,"Component SKU (must exist):");
        if(compSku==null||compSku.trim().isEmpty()) return;
        String compQtyStr=JOptionPane.showInputDialog(this,"Qty per unit:","1");
        if(compQtyStr==null) return;
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT id FROM products WHERE sku=?")){
            ps.setString(1, compSku.trim());
            try(ResultSet rs=ps.executeQuery()){ if(!rs.next()){ JOptionPane.showMessageDialog(this,"Component not found"); return; }
                String compId=rs.getString(1); double q=Double.parseDouble(compQtyStr.trim());
                ProductionService.addBom(prodId, compId, q);
                com.pos.core.AppLogger.info("PRODUCTION", "BOM added "+prodId+" -> "+compId+" x"+q);
                loadProduction(); JOptionPane.showMessageDialog(this,"BOM added");
            }
        }catch(Exception e){ com.pos.core.AppLogger.error("PRODUCTION", "BOM add failed", e); JOptionPane.showMessageDialog(this,e.getMessage()); }
    }

    private void completeWO(){
        int r=woTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select Work Order"); return; }
        String woNo=(String)woModel.getValueAt(r,0); String status=(String)woModel.getValueAt(r,3);
        if("COMPLETED".equals(status)){ JOptionPane.showMessageDialog(this,"Already completed"); return; }
        try{
            ProductionService.completeWorkOrder(woNo, currentUser.id);
            com.pos.core.AppLogger.info("PRODUCTION", "WO completed "+woNo);
            hmiPanel.setMode("RUN");
            JOptionPane.showMessageDialog(this,"WO "+woNo+" completed - stock produced, components consumed");
            loadProduction(); loadProducts(); loadLedger();
        }catch(Exception e){ hmiPanel.setFault(true); com.pos.core.AppLogger.error("PRODUCTION", "WO complete failed "+woNo, e); JOptionPane.showMessageDialog(this,"Complete failed: "+e.getMessage()); }
    }

    private void updateStockLabel(){ int r=productTable.getSelectedRow(); if(r>=0) stockLabel.setText("STOCK: "+productTableModel.getValueAt(r,5)+"  (REORDER "+productTableModel.getValueAt(r,7)+")"); }

    private void dialogAddProduct(){
        JTextField nameF=new JTextField(), skuF=new JTextField("SKU-"+(int)(Math.random()*90000+10000)), barF=new JTextField("BAR-"+(int)(Math.random()*90000000+10000000)), priceF=new JTextField("19.99"), costF=new JTextField("10.00"), catF=new JTextField("General"), reorderF=new JTextField("10");
        for(JTextField f: new JTextField[]{nameF,skuF,barF,priceF,costF,catF,reorderF}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setBackground(Color.WHITE); }
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("NAME *",NAVY_DARK));p.add(nameF); p.add(styledLabel("SKU *",NAVY_DARK));p.add(skuF); p.add(styledLabel("BARCODE *",NAVY_DARK));p.add(barF);
        p.add(styledLabel("RETAIL PRICE *",NAVY_DARK));p.add(priceF); p.add(styledLabel("AVG COST",NAVY_DARK));p.add(costF);
        p.add(styledLabel("CATEGORY",NAVY_DARK));p.add(catF); p.add(styledLabel("REORDER LEVEL",NAVY_DARK));p.add(reorderF);
        JLabel calcLbl=new JLabel("Margin: - | Markup: - | VAT incl: -"); calcLbl.setFont(new Font(FONT_MAIN,Font.PLAIN,10)); calcLbl.setForeground(NAVY_LIGHT);
        Runnable calc=()->{ try{ double pr=Double.parseDouble(priceF.getText().trim()), co=Double.parseDouble(costF.getText().trim()); double vat=Double.parseDouble(DatabaseManager.getSetting("default_tax_rate","0.0")); calcLbl.setText(String.format("Margin: %.1f%% | Markup: %.1f%% | VAT incl: %.2f", com.pos.core.PriceCalculator.marginPct(co,pr), com.pos.core.PriceCalculator.markupPct(co,pr), com.pos.core.PriceCalculator.vatInclusive(pr,vat))); }catch(Exception ignored){} };
        priceF.getDocument().addDocumentListener(simpleListener(calc)); costF.getDocument().addDocumentListener(simpleListener(calc)); calc.run();
        p.add(calcLbl); p.add(new JLabel("VAT from Settings>Currency/Tax"));
        if(JOptionPane.showConfirmDialog(this,p,"ADD PRODUCT [F2]",JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            String name=nameF.getText().trim(), sku=skuF.getText().trim(), bar=barF.getText().trim(), cat=catF.getText().trim();
            if(name.isEmpty()||sku.isEmpty()||bar.isEmpty()){ JOptionPane.showMessageDialog(this,"NAME/SKU/BARCODE required"); return; }
            double price, cost; int reorder;
            try{ price=Double.parseDouble(priceF.getText().trim()); cost=Double.parseDouble(costF.getText().trim()); reorder=Integer.parseInt(reorderF.getText().trim());
                if(price<0||cost<0||reorder<0) throw new NumberFormatException();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Price/Cost/Reorder must be >=0 numbers"); return; }
            try(Connection conn=DatabaseManager.connect(); PreparedStatement ps=conn.prepareStatement("INSERT INTO products (id, barcode, sku, name, retail_price, avg_cost, category, reorder_level) VALUES (?,?,?,?,?,?,?,?)")){
                ps.setString(1,UUID.randomUUID().toString()); ps.setString(2,bar); ps.setString(3,sku); ps.setString(4,name); ps.setDouble(5,price); ps.setDouble(6,cost); ps.setString(7,cat.isEmpty()?"General":cat); ps.setInt(8,reorder); ps.executeUpdate(); withProgress("LOAD","Refreshing catalog...", d-> loadProducts());
                AuthService.log(currentUser.id,"ADD_PRODUCT",name);
                com.pos.core.AppLogger.info("CATALOG", "Added product "+name);
            }catch(Exception e){ com.pos.core.AppLogger.error("CATALOG", "Add product failed", e); JOptionPane.showMessageDialog(this,"Insert failed: "+e.getMessage());}
        }
    }

    private void dialogEditProduct(){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product to edit (click a row first)"); return; }
        String pid=(String)productTableModel.getValueAt(r,0);
        JTextField nameF=new JTextField(productTableModel.getValueAt(r,2).toString());
        JTextField skuF=new JTextField(productTableModel.getValueAt(r,1).toString());
        JTextField priceF=new JTextField(productTableModel.getValueAt(r,3).toString());
        JTextField costF=new JTextField(productTableModel.getValueAt(r,4).toString());
        JTextField catF=new JTextField(productTableModel.getValueAt(r,6).toString());
        JTextField reorderF=new JTextField(productTableModel.getValueAt(r,7).toString());
        // barcode from DB
        String bar=""; try(Connection conn=DatabaseManager.connect(); PreparedStatement ps=conn.prepareStatement("SELECT barcode FROM products WHERE id=?")){ ps.setString(1,pid); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) bar=rs.getString(1); } }catch(Exception e){}
        JTextField barF=new JTextField(bar);
        for(JTextField f: new JTextField[]{nameF,skuF,barF,priceF,costF,catF,reorderF}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setBackground(Color.WHITE); }
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("NAME *",NAVY_DARK));p.add(nameF); p.add(styledLabel("SKU *",NAVY_DARK));p.add(skuF); p.add(styledLabel("BARCODE *",NAVY_DARK));p.add(barF);
        p.add(styledLabel("RETAIL PRICE *",NAVY_DARK));p.add(priceF); p.add(styledLabel("AVG COST",NAVY_DARK));p.add(costF);
        p.add(styledLabel("CATEGORY",NAVY_DARK));p.add(catF); p.add(styledLabel("REORDER LEVEL",NAVY_DARK));p.add(reorderF);
        if(JOptionPane.showConfirmDialog(this,p,"EDIT PRODUCT: "+productTableModel.getValueAt(r,2),JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            String name=nameF.getText().trim(), sku=skuF.getText().trim(), barcode=barF.getText().trim(), cat=catF.getText().trim();
            if(name.isEmpty()||sku.isEmpty()||barcode.isEmpty()){ JOptionPane.showMessageDialog(this,"NAME/SKU/BARCODE required"); return; }
            double price, cost; int reorder;
            try{ price=Double.parseDouble(priceF.getText().trim()); cost=Double.parseDouble(costF.getText().trim()); reorder=Integer.parseInt(reorderF.getText().trim());
                if(price<0||cost<0||reorder<0) throw new NumberFormatException();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Price/Cost/Reorder must be >=0 numbers"); return; }
            try(Connection conn=DatabaseManager.connect(); PreparedStatement ps=conn.prepareStatement("UPDATE products SET barcode=?, sku=?, name=?, retail_price=?, avg_cost=?, category=?, reorder_level=? WHERE id=?")){
                ps.setString(1,barcode); ps.setString(2,sku); ps.setString(3,name); ps.setDouble(4,price); ps.setDouble(5,cost); ps.setString(6,cat.isEmpty()?"General":cat); ps.setInt(7,reorder); ps.setString(8,pid);
                ps.executeUpdate(); withProgress("LOAD","Refreshing catalog...", d-> loadProducts());
                AuthService.log(currentUser.id,"EDIT_PRODUCT",name);
                com.pos.core.AppLogger.info("CATALOG", "Edited product "+name);
            }catch(Exception e){ com.pos.core.AppLogger.error("CATALOG", "Edit product failed", e); JOptionPane.showMessageDialog(this,"Update failed (SKU/barcode duplicate?): "+e.getMessage());}
        }
    }

    private void dialogStockIn(){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product"); return; }
        String pid=(String)productTableModel.getValueAt(r,0);
        JTextField qtyF=new JTextField("10"), costF=new JTextField(productTableModel.getValueAt(r,4).toString());
        for(JTextField f: new JTextField[]{qtyF,costF}){ f.setBackground(Color.WHITE); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); }
        JTextField noteF=new JTextField("PO official receipt - supplier invoice"); noteF.setBackground(Color.WHITE); noteF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); noteF.setFont(new Font(FONT_MAIN,Font.PLAIN,11));
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("QUANTITY *",NAVY_DARK));p.add(qtyF); p.add(styledLabel("UNIT COST *",NAVY_DARK));p.add(costF); p.add(styledLabel("NOTE * (official)",NAVY_DARK));p.add(noteF);
        if(JOptionPane.showConfirmDialog(this,p,"STOCK IN PO [F4]: "+productTableModel.getValueAt(r,2),JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            double qty,cost;
            try{ qty=Double.parseDouble(qtyF.getText().trim()); cost=Double.parseDouble(costF.getText().trim()); if(qty<=0||cost<0) throw new NumberFormatException(); if(noteF.getText().trim().isEmpty()) throw new IllegalArgumentException("Note required"); }catch(Exception ex){ JOptionPane.showMessageDialog(this,ex.getMessage().contains("Note")?ex.getMessage():"Quantity >0, Cost >=0, Note required"); return; }
            String note=noteF.getText().trim();
            withProgress("STOCK IN","Posting stock in...", dlg->{ StockService.stockIn(pid, qty, cost, "PO-"+System.currentTimeMillis(), note); SwingUtilities.invokeLater(()->{ loadProducts(); loadLedger(); hmiPanel.setMode("RUN"); JOptionPane.showMessageDialog(this,"Stock In: Debit 1200 / Credit 2010 - "+String.format("%.2f",qty*cost)+" | Note: "+note); }); });
            try{ AuthService.log(currentUser.id,"STOCK_IN",pid+" qty "+qty); com.pos.core.AppLogger.info("STOCK", "Stock in "+pid+" qty "+qty); }catch(Exception e){}
        }
    }

    private void dialogAdjustment(){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product"); return; }
        String pid=(String)productTableModel.getValueAt(r,0);
        JTextField qtyF=new JTextField("1"), notesF=new JTextField("Spoilage");
        for(JTextField f: new JTextField[]{qtyF,notesF}){ f.setBackground(Color.WHITE); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); }
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("QTY LOSS *",NAVY_DARK));p.add(qtyF); p.add(styledLabel("NOTES",NAVY_DARK));p.add(notesF);
        if(JOptionPane.showConfirmDialog(this,p,"ADJUSTMENT LOSS: "+productTableModel.getValueAt(r,2),JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            double qty; try{ qty=Double.parseDouble(qtyF.getText().trim()); if(qty<=0) throw new NumberFormatException(); }catch(Exception ex){ JOptionPane.showMessageDialog(this,"Qty must be >0"); return; }
            withProgress("ADJUSTMENT","Posting adjustment...", dlg->{ StockService.adjustmentLoss(pid, qty, notesF.getText()); SwingUtilities.invokeLater(()->{ loadProducts(); loadLedger(); hmiPanel.setFault(qty>5); JOptionPane.showMessageDialog(this,"Adjustment: Debit 5090 / Credit 1200"); }); });
            try{ com.pos.core.AppLogger.warn("STOCK", "Adjustment "+pid+" qty "+qty+" notes "+notesF.getText()); }catch(Exception e){}
        }
    }

    private void dialogStockOut(){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product"); return; }
        String pid=(String)productTableModel.getValueAt(r,0);
        JTextField qtyF=new JTextField("1"), notesF=new JTextField("Official issuance - delivery receipt");
        for(JTextField f: new JTextField[]{qtyF,notesF}){ f.setBackground(Color.WHITE); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); }
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styledLabel("QTY OUT *",NAVY_DARK));p.add(qtyF); p.add(styledLabel("NOTE * (official)",NAVY_DARK));p.add(notesF);
        if(JOptionPane.showConfirmDialog(this,p,"STOCK OUT: "+productTableModel.getValueAt(r,2),JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            double qty; String note=notesF.getText().trim();
            try{ qty=Double.parseDouble(qtyF.getText().trim()); if(qty<=0) throw new NumberFormatException(); if(note.isEmpty()) throw new IllegalArgumentException("Note required"); }catch(Exception ex){ JOptionPane.showMessageDialog(this,ex.getMessage().contains("Note")?ex.getMessage():"Qty must be >0 + Note required"); return; }
            withProgress("STOCK OUT","Posting stock out...", dlg->{ try{ StockService.stockOut(pid, qty, note); SwingUtilities.invokeLater(()->{ loadProducts(); loadLedger(); JOptionPane.showMessageDialog(this,"Stock Out: "+qty+" | Note: "+note+" | STOCK_OUT ledger + 5090/1200"); }); }catch(Exception ex){ SwingUtilities.invokeLater(()->JOptionPane.showMessageDialog(this,ex.getMessage())); } });
            try{ AuthService.log(currentUser.id,"STOCK_OUT",pid+" qty "+qty+" note "+note); }catch(Exception e){}
        }
    }

    private void deleteProduct(){ int r=productTable.getSelectedRow(); if(r<0) return; if(JOptionPane.showConfirmDialog(this,"Delete "+productTableModel.getValueAt(r,2)+"? This will keep ledger history.", "Confirm", JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
            try(Connection conn=DatabaseManager.connect(); PreparedStatement ps=conn.prepareStatement("DELETE FROM products WHERE id=?")){ ps.setString(1,(String)productTableModel.getValueAt(r,0)); ps.executeUpdate(); com.pos.core.AppLogger.warn("CATALOG", "Deleted product "+productTableModel.getValueAt(r,2)); loadProducts(); }catch(Exception e){ com.pos.core.AppLogger.error("CATALOG", "Delete failed", e); JOptionPane.showMessageDialog(this,"Delete failed (has sales/ledger?): "+e.getMessage()); }
        }}

    private double getStockForProduct(String pid){
        try(Connection conn=DatabaseManager.connect(); PreparedStatement ps=conn.prepareStatement("SELECT COALESCE(SUM(quantity_change),0) FROM stock_ledger WHERE product_id=?")){ ps.setString(1,pid); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) return rs.getDouble(1); }}catch(Exception ignored){} return 0;
    }

    private void addSelectedToCart(double qty){
        int r=productTable.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(this,"Select product first (or type to search)"); return; }
        String pid=(String)productTableModel.getValueAt(r,0); String name=(String)productTableModel.getValueAt(r,2);
        double price=(Double)productTableModel.getValueAt(r,3); double cost=(Double)productTableModel.getValueAt(r,4); double stock=(Double)productTableModel.getValueAt(r,5);
        if(qty<=0){ JOptionPane.showMessageDialog(this,"Qty must be >0"); return; }
        if(qty>stock){ JOptionPane.showMessageDialog(this,"Insufficient stock: "+stock+" (reorder "+productTableModel.getValueAt(r,7)+")"); return; }
        for(int i=0;i<cartItems.size();i++){
            if(cartItems.get(i).productId.equals(pid)){
                double newQty=cartItems.get(i).quantity+qty;
                if(newQty>stock){ JOptionPane.showMessageDialog(this,"Merged qty exceeds stock: "+stock); return; }
                cartItems.get(i).quantity=newQty;
                cartTableModel.setValueAt(newQty,i,1);
                cartTableModel.setValueAt(String.format("%.2f", newQty*price), i, 3);
                updateCartTotals(); return;
            }
        }
        cartItems.add(new SalesService.CartItem(pid, qty, price, cost, 0.0));
        cartTableModel.addRow(new Object[]{name, qty, String.format("%.2f",price), String.format("%.2f",qty*price)});
        updateCartTotals();
    }

    private void removeCartSelected(){ int r=cartTable.getSelectedRow(); if(r>=0){ cartItems.remove(r); cartTableModel.removeRow(r); updateCartTotals(); }}
    private void clearCart(){ cartItems.clear(); cartTableModel.setRowCount(0); discountField.setText("0.0"); taxField.setText("0.0"); if(notesArea!=null) notesArea.setText(DatabaseManager.getSetting("receipt_footer","Thank you - please come again!")); updateCartTotals(); }

    private void updateCartTotals(){
        double subtotal=0; for(SalesService.CartItem it: cartItems) subtotal+=it.quantity*it.unitPrice;
        double disc=parseDouble(discountField.getText()), tax=parseDouble(taxField.getText());
        if(disc<0) disc=0; if(tax<0) tax=0; if(disc>subtotal+tax) disc=subtotal+tax;
        double total=subtotal+tax-disc;
        totalLabel.setText(String.format("TOTAL  %.2f | Sub %.2f", total, subtotal));
        double cogs=0; for(SalesService.CartItem it: cartItems) cogs+=it.quantity*it.unitCost;
        double profit=subtotal-cogs; double margin=subtotal>0?profit/subtotal*100:0;
        profitLabel.setText(String.format("COGS %.2f | Profit %.2f | %.1f%% margin", cogs, profit, margin));
    }

    private double parseDouble(String s){ try{ return Double.parseDouble(s.trim()); }catch(Exception e){ return 0; }}

    private void refreshPorts(){ portComboBox.removeAllItems(); SerialPort[] ports=PrinterService.getAvailablePorts(); if(ports.length==0) portComboBox.addItem("VIRTUAL_PRINTER_PORT"); else for(SerialPort p: ports) portComboBox.addItem(p.getSystemPortName()); }

    private void previewPdf(){
        if(cartItems.isEmpty()){ JOptionPane.showMessageDialog(this,"Cart empty - add items to preview PDF"); return; }
        try{
            double discount=parseDouble(discountField.getText()), tax=parseDouble(taxField.getText());
            double subtotal=0; for(SalesService.CartItem it: cartItems) subtotal+=it.quantity*it.unitPrice;
            double total=subtotal+tax-discount;
            List<String> names=new ArrayList<>(); for(int i=0;i<cartTableModel.getRowCount();i++) names.add((String)cartTableModel.getValueAt(i,0));
            String pay=(String)paymentCombo.getSelectedItem();
            String previewNote = "true".equals(DatabaseManager.getSetting("pdf_include_note","true")) ? notesArea.getText() : "";
            File pdf = PdfReceiptService.generateReceiptPdf(DatabaseManager.getSetting("store_name","I.M.S"), "PREVIEW-"+System.currentTimeMillis(), new ArrayList<>(cartItems), names, subtotal, tax, discount, total, pay, previewNote, currentUser == null ? "CASHIER-01" : currentUser.username);
            PdfReceiptService.openPdf(pdf);
            JOptionPane.showMessageDialog(this,"PDF preview:\n"+pdf.getAbsolutePath());
        }catch(Exception e){ com.pos.core.AppLogger.error("PDF", "Preview failed", e); JOptionPane.showMessageDialog(this,"PDF preview failed: "+e.getMessage());}
    }

    private void executeCheckout(){
        if(cartItems.isEmpty()){ JOptionPane.showMessageDialog(this,"Cart empty"); return; }
        discountField.setText(discountField.getText().trim().isEmpty()?"0":discountField.getText());
        taxField.setText(taxField.getText().trim().isEmpty()?"0":taxField.getText());
        updateCartTotals();
        double discount=parseDouble(discountField.getText()), tax=parseDouble(taxField.getText());
        String port=(String)portComboBox.getSelectedItem();
        String pay=(String)paymentCombo.getSelectedItem();
        String notes= "true".equals(DatabaseManager.getSetting("pdf_include_note","true")) && notesArea!=null ? notesArea.getText() : "";
        if(discount<0||tax<0){ JOptionPane.showMessageDialog(this,"Discount/Tax must be >=0"); return; }
        double subtotal=0; for(SalesService.CartItem it: cartItems) subtotal+=it.quantity*it.unitPrice;
        if(discount>subtotal+tax){ JOptionPane.showMessageDialog(this,"Discount cannot exceed total"); return; }
        try{
            List<SalesService.CartItem> copy=new ArrayList<>(cartItems);
            String receiptNo = SalesService.checkout(copy, pay, currentUser.id, discount, tax);
            double total=subtotal+tax-discount;
            String[][] lines=new String[copy.size()][3];
            for(int i=0;i<copy.size();i++){ lines[i][0]=(String)cartTableModel.getValueAt(i,0); lines[i][1]=String.valueOf(cartTableModel.getValueAt(i,1)); lines[i][2]=String.valueOf(cartTableModel.getValueAt(i,3)); }
            byte[] receiptBytes=PrinterService.buildReceiptDetailed(DatabaseManager.getSetting("store_name","I.M.S"), receiptNo, lines, subtotal, tax, discount, total);
            PrinterService.printDetailedToPort(port, receiptBytes, pay);
            List<String> names=new ArrayList<>(); for(int i=0;i<cartTableModel.getRowCount();i++) names.add((String)cartTableModel.getValueAt(i,0));
            File pdfFile = PdfReceiptService.generateReceiptPdf(DatabaseManager.getSetting("store_name","I.M.S"), receiptNo, copy, names, subtotal, tax, discount, total, pay, notes, currentUser == null ? "CASHIER-01" : currentUser.username);
            hmiPanel.setMode("RUN");
            AuthService.log(currentUser.id, "CHECKOUT", receiptNo+" total "+total);
            com.pos.core.AppLogger.info("SALES", "Checkout "+receiptNo+" total "+total);
            int open = JOptionPane.showConfirmDialog(this,"Checkout OK\nReceipt: "+receiptNo+" | "+pay+"\nESC/POS -> "+port+(pay.equals("CASH")?" + drawer":"")+"\nPDF: "+pdfFile.getAbsolutePath()+"\n\nOpen PDF?","Checkout Complete", JOptionPane.YES_NO_OPTION);
            if(open==JOptionPane.YES_OPTION) PdfReceiptService.openPdf(pdfFile);
            int print = JOptionPane.showConfirmDialog(this,"Also send PDF to system printer?","Print PDF", JOptionPane.YES_NO_OPTION);
            if(print==JOptionPane.YES_OPTION){ try{ PdfReceiptService.printPdfViaSystem(pdfFile); }catch(Exception ex){ JOptionPane.showMessageDialog(this,"System print failed: "+ex.getMessage()); } }
            clearCart(); loadProducts(); loadLedger(); loadJournals();
        }catch(Exception e){ hmiPanel.setFault(true); com.pos.core.AppLogger.error("SALES", "Checkout failed", e); JOptionPane.showMessageDialog(this,"Checkout failed: "+e.getMessage());}
    }

    private void showAnalytics(){
        try(Connection conn=DatabaseManager.connect(); ResultSet rs=SalesService.dailyProfit(conn)){
            String msg="No sales today";
            if(rs.next() && rs.getString(1)!=null) msg=String.format("Revenue: %s\nCOGS: %s\nProfit: %s\nMargin: %s%%", rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4));
            try(Statement st=conn.createStatement(); ResultSet r2=st.executeQuery("SELECT ROUND(SUM(stock * avg_cost),2) FROM (SELECT p.avg_cost as avg_cost, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id)")){
                if(r2.next()) msg+="\nInventory Valuation: "+r2.getString(1);
            }
            JOptionPane.showMessageDialog(this, msg, "Daily Analytics (PDF Page 3 Query)", JOptionPane.INFORMATION_MESSAGE);
        }catch(Exception e){ com.pos.core.AppLogger.error("ANALYTICS", "Failed", e); JOptionPane.showMessageDialog(this,e.getMessage());}
    }

    private void generateZReport(){
        try{ File pdf = ZReportService.generateZReport(); com.pos.core.AppLogger.info("REPORT", "Z-Report "+pdf.getName()); int o=JOptionPane.showConfirmDialog(this,"Z-Report generated:\n"+pdf.getAbsolutePath()+"\nOpen now?","Z-Report",JOptionPane.YES_NO_OPTION); if(o==JOptionPane.YES_OPTION) PdfReceiptService.openPdf(pdf); JOptionPane.showMessageDialog(this,"Reports folder: "+new File(DatabaseManager.resolveDataDir(),"reports").getAbsolutePath()); }catch(Exception e){ com.pos.core.AppLogger.error("REPORT", "Z-Report failed", e); JOptionPane.showMessageDialog(this,"Z-Report failed: "+e.getMessage()); }
    }
    private void doBackup(){
        try{ File f = BackupService.backupDb(); AuthService.log(currentUser.id,"BACKUP",f.getName()); com.pos.core.AppLogger.info("BACKUP", "Backup "+f.getName()); JOptionPane.showMessageDialog(this,"Backup OK:\n"+f.getAbsolutePath()+"\n\nBackups folder: "+new File(DatabaseManager.resolveDataDir(),"backups").getAbsolutePath()); }catch(Exception e){ com.pos.core.AppLogger.error("BACKUP", "Failed", e); JOptionPane.showMessageDialog(this,"Backup failed: "+e.getMessage()); }
    }
    private void doExport(){
        try{
            File p = BackupService.exportProductsCsv(); File l = BackupService.exportLedgerCsv();
            AuthService.log(currentUser.id,"EXPORT","products+ledger");
            com.pos.core.AppLogger.info("EXPORT", "CSV "+p.getName()+" "+l.getName());
            JOptionPane.showMessageDialog(this,"CSV exported:\n"+p.getAbsolutePath()+"\n"+l.getAbsolutePath());
            if(java.awt.Desktop.isDesktopSupported()){ int o=JOptionPane.showConfirmDialog(this,"Open reports folder?","Export",JOptionPane.YES_NO_OPTION); if(o==JOptionPane.YES_OPTION) java.awt.Desktop.getDesktop().open(new File(DatabaseManager.resolveDataDir(),"reports")); }
        }catch(Exception e){ com.pos.core.AppLogger.error("EXPORT", "Failed", e); JOptionPane.showMessageDialog(this,"Export failed: "+e.getMessage()); }
    }
    private String cur(){ return ""; }
    private String money(double v){ return String.format("%.2f", v); }
    private void showSettings(){
        if (!"ADMIN".equals(currentUser.role)) { JOptionPane.showMessageDialog(this,"SETTINGS requires ADMIN role"); return; }
        JDialog dlg = new JDialog(this, "SETTINGS - I.M.S | All Functions", true);
        dlg.setSize(760, 580); dlg.setLocationRelativeTo(this); dlg.setLayout(new BorderLayout(0,0)); dlg.getContentPane().setBackground(Color.WHITE);
        // Top header bar
        JPanel dlgHeader = new JPanel(new BorderLayout(0,2)); dlgHeader.setBackground(UiTheme.NAVY_DARK); dlgHeader.setBorder(new EmptyBorder(12,16,10,16));
        JLabel dhTitle = new JLabel("Settings"); dhTitle.setFont(UiTheme.fontSegoe(Font.BOLD, 14)); dhTitle.setForeground(Color.WHITE);
        JLabel dhSub = new JLabel("Organize all functions  •  changes saved to pos_erp.db settings"); dhSub.setFont(UiTheme.fontMain(Font.PLAIN, 10)); dhSub.setForeground(new Color(180,210,255));
        dlgHeader.add(dhTitle, BorderLayout.WEST); dlgHeader.add(dhSub, BorderLayout.SOUTH); dlg.add(dlgHeader, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane(JTabbedPane.LEFT); tabs.setFont(new Font(FONT_MAIN, Font.BOLD, 10)); tabs.setBackground(Color.WHITE);
        tabs.putClientProperty("JTabbedPane.tabWidthMode", "compact");
        // --- General
        JTextField storeF=new JTextField(DatabaseManager.getSetting("store_name","I.M.S"));
        JTextField headerF=new JTextField(DatabaseManager.getSetting("store_header","Light Blue | Navy | Portable"));
        JTextField footerF=new JTextField(DatabaseManager.getSetting("receipt_footer","Thank you - please come again!"));
        JTextField versionF=new JTextField(""); versionF.setEditable(false); versionF.setBackground(new Color(240,247,255));
        for(JTextField f: new JTextField[]{storeF,headerF,footerF,versionF}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8))); f.setBackground(f==versionF?new Color(240,247,255):Color.WHITE); }
        JPanel general=new JPanel(); general.setLayout(new BoxLayout(general, BoxLayout.Y_AXIS)); general.setBackground(Color.WHITE); general.setBorder(new EmptyBorder(12,12,12,12));
        general.add(sectionPanel("Branding", new String[]{"STORE NAME","RECEIPT HEADER","RECEIPT FOOTER"}, new JComponent[]{storeF, headerF, footerF}));
        general.add(Box.createVerticalStrut(10));
        general.add(sectionPanel("System Info", new String[]{"VERSION","DATA DIR"}, new JComponent[]{versionF, new JTextField(DatabaseManager.resolveDataDir()!=null?DatabaseManager.resolveDataDir().getAbsolutePath():""){{setEditable(false); setFont(new Font(FONT_MAIN,Font.PLAIN,9)); setBackground(new Color(240,247,255)); setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8)));}}}));
        tabs.addTab("  General  ", new JScrollPane(general){{getViewport().setBackground(Color.WHITE); setBorder(null);}});
        // --- Display
        String curFontSz = DatabaseManager.getSetting("ui_font_size","13");
        JSpinner fontSizeSpinner = new JSpinner(new SpinnerNumberModel(Integer.parseInt(curFontSz), 10, 28, 1));
        fontSizeSpinner.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); ((JSpinner.DefaultEditor)fontSizeSpinner.getEditor()).getTextField().setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
        JSlider fontSlider = new JSlider(10, 28, Integer.parseInt(curFontSz)); fontSlider.setBackground(Color.WHITE); fontSlider.setPaintTicks(true); fontSlider.setPaintLabels(true); fontSlider.setMajorTickSpacing(6); fontSlider.setMinorTickSpacing(1); fontSlider.setSnapToTicks(false);
        fontSlider.addChangeListener(e -> fontSizeSpinner.setValue(fontSlider.getValue())); fontSizeSpinner.addChangeListener(e -> fontSlider.setValue((Integer)fontSizeSpinner.getValue()));
        JSpinner rowHSpinner = new JSpinner(new SpinnerNumberModel(Integer.parseInt(DatabaseManager.getSetting("ui_row_height","28")), 20, 40, 1));
        rowHSpinner.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); ((JSpinner.DefaultEditor)rowHSpinner.getEditor()).getTextField().setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
        JComboBox<String> themeC=new JComboBox<>(new String[]{"Light","Dark"}); themeC.setSelectedItem(DatabaseManager.getSetting("ui_theme","Light"));
        JPanel display=new JPanel(new GridBagLayout()); display.setBackground(Color.WHITE); display.setBorder(new EmptyBorder(12,12,12,12));
        GridBagConstraints dgbc=new GridBagConstraints(); dgbc.fill=GridBagConstraints.HORIZONTAL; dgbc.insets=new Insets(4,4,4,4); dgbc.gridx=0; dgbc.weightx=0; dgbc.gridy=0; display.add(styledLabel("FONT SIZE (10-28)",NAVY_DARK), dgbc); dgbc.gridx=1; dgbc.weightx=1; display.add(fontSizeSpinner, dgbc);
        dgbc.gridx=0; dgbc.gridy=1; dgbc.gridwidth=2; display.add(fontSlider, dgbc); dgbc.gridwidth=1;
        dgbc.gridy=2; dgbc.gridx=0; dgbc.weightx=0; display.add(styledLabel("ROW HEIGHT (20-40)",NAVY_DARK), dgbc); dgbc.gridx=1; dgbc.weightx=1; display.add(rowHSpinner, dgbc);
        dgbc.gridy=3; dgbc.gridx=0; dgbc.weightx=0; display.add(styledLabel("THEME",NAVY_DARK), dgbc); dgbc.gridx=1; dgbc.weightx=1; display.add(themeC, dgbc);
        tabs.addTab("Display", display);
        // --- Currency & Tax
        JTextField currencyF=new JTextField(DatabaseManager.getSetting("currency_symbol","$"));
        JComboBox<String> currencyPreset=new JComboBox<>(new String[]{"$ (USD)","P (PHP)","Rp (IDR)","RM (MYR)","S$ (SGD)","THB","VND","Custom..."});
        String curSym=DatabaseManager.getSetting("currency_symbol","$"); String[] syms={"$","P","Rp","RM","S$","THB","VND"}; int selIdx=0; for(int i=0;i<syms.length;i++){ if(syms[i].equals(curSym)) selIdx=i; } if(selIdx==0 && !curSym.equals("$")){ currencyPreset.setSelectedItem("Custom..."); } else { currencyPreset.setSelectedIndex(selIdx); }
        currencyPreset.addActionListener(e->{ String s=(String)currencyPreset.getSelectedItem(); if(s==null) return; if(s.startsWith("Custom")){ currencyF.setEditable(true); currencyF.requestFocus(); } else { String sym=s.split(" ")[0]; currencyF.setText(sym); } });
        JComboBox<String> currencyPos=new JComboBox<>(new String[]{"Before amount ($10.00)","After amount (10.00 $)"}); currencyPos.setSelectedIndex("after".equals(DatabaseManager.getSetting("currency_position","before"))?1:0);
        JTextField taxF=new JTextField(DatabaseManager.getSetting("default_tax_rate","0.0")); JTextField discountF2=new JTextField(DatabaseManager.getSetting("default_discount","0.0"));
        for(JTextField f: new JTextField[]{currencyF,taxF,discountF2}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8))); f.setBackground(Color.WHITE); }
        JPanel currencyP=new JPanel(new GridLayout(0,2,8,8)); currencyP.setBackground(Color.WHITE); currencyP.setBorder(new EmptyBorder(12,12,12,12));
        currencyP.add(styledLabel("CURRENCY PRESET",NAVY_DARK)); currencyP.add(currencyPreset);
        currencyP.add(styledLabel("CURRENCY SYMBOL",NAVY_DARK)); currencyP.add(currencyF);
        currencyP.add(styledLabel("CURRENCY POSITION",NAVY_DARK)); currencyP.add(currencyPos);
        currencyP.add(styledLabel("DEFAULT TAX %",NAVY_DARK)); currencyP.add(taxF);
        currencyP.add(styledLabel("DEFAULT DISCOUNT",NAVY_DARK)); currencyP.add(discountF2);
        tabs.addTab("Currency/Tax", currencyP);
        // --- Inventory
        JTextField reorderF2=new JTextField(DatabaseManager.getSetting("default_reorder_level","5")); JTextField lowF=new JTextField(DatabaseManager.getSetting("low_stock_threshold","5")); JTextField barcodePrefixF=new JTextField(DatabaseManager.getSetting("barcode_prefix",""));
        for(JTextField f: new JTextField[]{reorderF2,lowF,barcodePrefixF}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8))); f.setBackground(Color.WHITE); }
        JPanel inv=new JPanel(new GridLayout(0,2,8,8)); inv.setBackground(Color.WHITE); inv.setBorder(new EmptyBorder(12,12,12,12));
        inv.add(styledLabel("DEFAULT REORDER LEVEL",NAVY_DARK)); inv.add(reorderF2);
        inv.add(styledLabel("LOW STOCK THRESHOLD",NAVY_DARK)); inv.add(lowF);
        inv.add(styledLabel("BARCODE PREFIX",NAVY_DARK)); inv.add(barcodePrefixF);
        tabs.addTab("Inventory", inv);
        // --- Hardware
        JComboBox<String> portBox=new JComboBox<>(); for(String n: PrinterService.getAvailablePorts().length==0?new String[]{"VIRTUAL_PRINTER_PORT"}: java.util.Arrays.stream(PrinterService.getAvailablePorts()).map(p->p.getSystemPortName()).toArray(String[]::new)) portBox.addItem(n);
        String savedPort=DatabaseManager.getSetting("printer_port","VIRTUAL_PRINTER_PORT"); portBox.setSelectedItem(savedPort); if(portBox.getSelectedIndex()<0 && portBox.getItemCount()>0) portBox.setSelectedIndex(0);
        JTextField baudF=new JTextField(DatabaseManager.getSetting("printer_baud","9600")); JCheckBox autoPrintC=new JCheckBox("Auto print on checkout", "true".equals(DatabaseManager.getSetting("auto_print","false"))); autoPrintC.setBackground(Color.WHITE);
        JCheckBox drawerC=new JCheckBox("Open drawer on cash", "true".equals(DatabaseManager.getSetting("drawer_open","true"))); drawerC.setBackground(Color.WHITE);
        baudF.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); baudF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8)));
        JPanel hw=new JPanel(new GridLayout(0,2,8,8)); hw.setBackground(Color.WHITE); hw.setBorder(new EmptyBorder(12,12,12,12));
        hw.add(styledLabel("PRINTER PORT",NAVY_DARK)); hw.add(portBox);
        hw.add(styledLabel("BAUD RATE",NAVY_DARK)); hw.add(baudF);
        hw.add(autoPrintC); hw.add(drawerC);
        tabs.addTab("Hardware", hw);
        // --- System/API
        JCheckBox apiEnabledC=new JCheckBox("API Enabled (--api)", "true".equals(DatabaseManager.getSetting("api_enabled","false"))); apiEnabledC.setBackground(Color.WHITE);
        JTextField apiPortF=new JTextField(DatabaseManager.getSetting("api_port","8080")); apiPortF.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); apiPortF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8)));
        JTextField backupRetF=new JTextField(DatabaseManager.getSetting("backup_retention_days","7")); backupRetF.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); backupRetF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8)));
        JPanel sys=new JPanel(new GridLayout(0,2,8,8)); sys.setBackground(Color.WHITE); sys.setBorder(new EmptyBorder(12,12,12,12));
        sys.add(apiEnabledC); sys.add(new JLabel(""));
        sys.add(styledLabel("API PORT",NAVY_DARK)); sys.add(apiPortF);
        sys.add(styledLabel("BACKUP RETENTION (days)",NAVY_DARK)); sys.add(backupRetF);
        JButton openDataBtn=createSecondaryButton("OPEN DATA FOLDER"); openDataBtn.addActionListener(e->{ try{ java.awt.Desktop.getDesktop().open(DatabaseManager.resolveDataDir()); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, ex.getMessage()); }}); sys.add(openDataBtn);
        JButton backupNowBtn=createPrimaryButton("BACKUP NOW", NAVY); backupNowBtn.addActionListener(e->{ try{ File f=BackupService.backupDb(); JOptionPane.showMessageDialog(dlg, "Backup: "+f.getAbsolutePath()); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, ex.getMessage()); }}); sys.add(backupNowBtn);
        tabs.addTab("System", sys);
        // --- PDF Layout (Typesetting editor)
        JComboBox<String> pageSizeC=new JComboBox<>(new String[]{"A4","Letter","A5"}); pageSizeC.setSelectedItem(DatabaseManager.getSetting("pdf_page_size","A4"));
        JTextField marginF=new JTextField(DatabaseManager.getSetting("pdf_margin","36")); JTextField hdrFontF=new JTextField(DatabaseManager.getSetting("pdf_header_font_size","18")); JTextField bodyFontF=new JTextField(DatabaseManager.getSetting("pdf_body_font_size","9"));
        JTextField widthsF=new JTextField(DatabaseManager.getSetting("pdf_table_widths","3.5,1,1.5,1.5")); JTextArea pdfFooterA=new JTextArea(DatabaseManager.getSetting("pdf_footer_text","Thank you for your purchase!  •  This PDF is the official fiscal record (double-entry ledger balanced)"),2,20); pdfFooterA.setLineWrap(true); pdfFooterA.setWrapStyleWord(true);
        for(JTextField f: new JTextField[]{marginF,hdrFontF,bodyFontF,widthsF}){ f.setFont(new Font(FONT_MAIN,Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8))); f.setBackground(Color.WHITE); }
        pdfFooterA.setFont(new Font(FONT_MAIN,Font.PLAIN,10)); pdfFooterA.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(5,8,5,8)));
        JPanel pdfP=new JPanel(new GridLayout(0,2,8,8)); pdfP.setBackground(Color.WHITE); pdfP.setBorder(new EmptyBorder(12,12,12,12));
        pdfP.add(styledLabel("PAGE SIZE",NAVY_DARK)); pdfP.add(pageSizeC);
        pdfP.add(styledLabel("MARGIN (pt)",NAVY_DARK)); pdfP.add(marginF);
        pdfP.add(styledLabel("HEADER FONT SIZE",NAVY_DARK)); pdfP.add(hdrFontF);
        pdfP.add(styledLabel("BODY FONT SIZE",NAVY_DARK)); pdfP.add(bodyFontF);
        pdfP.add(styledLabel("TABLE WIDTHS (4 nums)",NAVY_DARK)); pdfP.add(widthsF);
        pdfP.add(styledLabel("FOOTER TEXT",NAVY_DARK)); pdfP.add(new JScrollPane(pdfFooterA));
        JButton previewBtn=createSecondaryButton("PREVIEW SAMPLE PDF"); previewBtn.addActionListener(e->{ try{ java.util.List<SalesService.CartItem> sample=java.util.Arrays.asList(new SalesService.CartItem("sample",1,10.00,5.00,0)); java.util.List<String> names=java.util.Arrays.asList("Sample Product"); File f=com.pos.core.PdfReceiptService.generateReceiptPdf(DatabaseManager.getSetting("store_name","I.M.S"), "PREVIEW-"+System.currentTimeMillis(), sample, names, 10,0,0,10,"CASH","Preview from typesetting editor", currentUser == null ? "CASHIER-01" : currentUser.username); com.pos.core.PdfReceiptService.openPdf(f); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, ex.getMessage()); }}); pdfP.add(previewBtn);
        pdfP.add(new JLabel("Widths: e.g. 3.5,1,1.5,1.5"));
        tabs.addTab("PDF Layout", pdfP);
        dlg.add(tabs, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.RIGHT,8,8)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        JButton cancelBtn=createGhostButton("CANCEL"); JButton saveBtn=createPrimaryButton("SAVE ALL", SUCCESS); btns.add(cancelBtn); btns.add(saveBtn); dlg.add(btns, BorderLayout.SOUTH);
        cancelBtn.addActionListener(e->dlg.dispose());
        saveBtn.addActionListener(e->{
            DatabaseManager.setSetting("store_name", storeF.getText().trim()); DatabaseManager.setSetting("store_header", headerF.getText().trim()); DatabaseManager.setSetting("receipt_footer", footerF.getText().trim());
            String sym=currencyF.getText().trim(); if(sym.isEmpty()) sym="$"; DatabaseManager.setSetting("currency_symbol", sym); DatabaseManager.setSetting("currency_position", currencyPos.getSelectedIndex()==1?"after":"before");
            DatabaseManager.setSetting("default_tax_rate", taxF.getText().trim()); DatabaseManager.setSetting("default_discount", discountF2.getText().trim());
            int newFontSize=(Integer)fontSizeSpinner.getValue(); DatabaseManager.setSetting("ui_font_size", String.valueOf(newFontSize)); DatabaseManager.setSetting("ui_row_height", String.valueOf((Integer)rowHSpinner.getValue())); DatabaseManager.setSetting("ui_theme", (String)themeC.getSelectedItem());
            DatabaseManager.setSetting("default_reorder_level", reorderF2.getText().trim()); DatabaseManager.setSetting("low_stock_threshold", lowF.getText().trim()); DatabaseManager.setSetting("barcode_prefix", barcodePrefixF.getText().trim());
            DatabaseManager.setSetting("printer_port", (String)portBox.getSelectedItem()); DatabaseManager.setSetting("printer_baud", baudF.getText().trim()); DatabaseManager.setSetting("auto_print", String.valueOf(autoPrintC.isSelected())); DatabaseManager.setSetting("drawer_open", String.valueOf(drawerC.isSelected()));
            DatabaseManager.setSetting("api_enabled", String.valueOf(apiEnabledC.isSelected())); DatabaseManager.setSetting("api_port", apiPortF.getText().trim()); DatabaseManager.setSetting("backup_retention_days", backupRetF.getText().trim());
            DatabaseManager.setSetting("pdf_page_size", (String)pageSizeC.getSelectedItem()); DatabaseManager.setSetting("pdf_margin", marginF.getText().trim()); DatabaseManager.setSetting("pdf_header_font_size", hdrFontF.getText().trim()); DatabaseManager.setSetting("pdf_body_font_size", bodyFontF.getText().trim()); DatabaseManager.setSetting("pdf_table_widths", widthsF.getText().trim()); DatabaseManager.setSetting("pdf_footer_text", pdfFooterA.getText().trim());
            notesArea.setText(footerF.getText().trim()); taxField.setText(taxF.getText().trim()); discountField.setText(discountF2.getText().trim());
            try{ AuthService.log(currentUser.id,"SETTINGS","Updated all settings"); com.pos.core.AppLogger.info("SETTINGS","Updated all: currency "+sym+" font "+newFontSize); }catch(Exception ex){}
            boolean fontChanged=!String.valueOf(newFontSize).equals(curFontSz); JOptionPane.showMessageDialog(dlg,"Settings saved"+(fontChanged?" - Restart to apply font/theme":"")+"."); dlg.dispose(); loadProducts(); updateCartTotals();
        });
        dlg.setVisible(true);
    }

    private void showUserManagement(){
        if (!"ADMIN".equals(currentUser.role)) { JOptionPane.showMessageDialog(this,"USERS requires ADMIN"); return; }
        JDialog dlg = new JDialog(this, "USERS & ACCESS - I.M.S | ADMIN ONLY", true);
        dlg.setSize(780, 460); dlg.setLocationRelativeTo(this); dlg.setLayout(new BorderLayout(0,0));
        dlg.getContentPane().setBackground(Color.WHITE);
        DefaultTableModel um = new DefaultTableModel(new String[]{"ID","USERNAME","ROLE"},0){ public boolean isCellEditable(int r,int c){return false;}};
        JTable ut = new JTable(um); ut.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); ut.setRowHeight(22); styleTable(ut);
        ut.getColumnModel().getColumn(0).setMinWidth(0); ut.getColumnModel().getColumn(0).setMaxWidth(0);
        JScrollPane sp = new JScrollPane(ut); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        Runnable refresh = ()->{
            um.setRowCount(0);
            try{ for(AuthService.User u: AuthService.listUsers()) um.addRow(new Object[]{u.id, u.username, u.role}); }catch(Exception e){ JOptionPane.showMessageDialog(dlg,e.getMessage()); }
        };
        refresh.run();
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0, BORDER_BLUE));
        JButton addBtn = createPrimaryButton("ADD USER", NAVY); btns.add(addBtn);
        JButton editBtn = createSecondaryButton("EDIT USERNAME/ROLE"); btns.add(editBtn);
        JButton pwdBtn = createSecondaryButton("RESET PASSWORD"); btns.add(pwdBtn);
        JButton delBtn = createGhostButton("DELETE USER"); btns.add(delBtn);
        JButton closeBtn = createGhostButton("CLOSE"); btns.add(closeBtn);
        addBtn.addActionListener(e->{
            JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
            JTextField uF=new JTextField(); JPasswordField pwF=new JPasswordField(); JComboBox<String> roleC=new JComboBox<>(new String[]{"OPERATOR","ADMIN"});
            for(JComponent f: new JComponent[]{uF, pwF, roleC}){ f.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); if(f instanceof JTextField) ((JTextField)f).setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); }
            roleC.setBackground(Color.WHITE);
            p.add(styledLabel("USERNAME *", NAVY_DARK)); p.add(uF);
            p.add(styledLabel("PASSWORD *", NAVY_DARK)); p.add(pwF);
            p.add(styledLabel("ROLE *", NAVY_DARK)); p.add(roleC);
            if(JOptionPane.showConfirmDialog(dlg,p,"ADD USER",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
                try{ AuthService.createUser(uF.getText().trim(), new String(pwF.getPassword()), (String)roleC.getSelectedItem());
                    AuthService.log(currentUser.id,"USER_CREATE",uF.getText().trim()); com.pos.core.AppLogger.info("USER", "Created "+uF.getText().trim()); refresh.run();
                }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,ex.getMessage()); com.pos.core.AppLogger.error("USER", "Create failed", ex); }
            }
        });
        editBtn.addActionListener(e->{
            int r=ut.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(dlg,"Select user"); return; }
            String id=(String)um.getValueAt(r,0); String oldU=(String)um.getValueAt(r,1); String oldR=(String)um.getValueAt(r,2);
            JTextField uF=new JTextField(oldU); JComboBox<String> roleC=new JComboBox<>(new String[]{"OPERATOR","ADMIN"}); roleC.setSelectedItem(oldR);
            uF.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); uF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7)));
            roleC.setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
            JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
            p.add(styledLabel("USERNAME", NAVY_DARK)); p.add(uF);
            p.add(styledLabel("ROLE", NAVY_DARK)); p.add(roleC);
            if(JOptionPane.showConfirmDialog(dlg,p,"EDIT USER",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
                try{ AuthService.updateUser(id, uF.getText().trim(), (String)roleC.getSelectedItem());
                    AuthService.log(currentUser.id,"USER_EDIT",oldU+" -> "+uF.getText().trim()); com.pos.core.AppLogger.info("USER", "Edited "+oldU); refresh.run();
                }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,ex.getMessage()); }
            }
        });
        pwdBtn.addActionListener(e->{
            int r=ut.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(dlg,"Select user"); return; }
            String id=(String)um.getValueAt(r,0); String uname=(String)um.getValueAt(r,1);
            JPasswordField pwF=new JPasswordField(); pwF.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); pwF.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7)));
            JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
            p.add(styledLabel("NEW PASSWORD FOR "+uname, NAVY_DARK)); p.add(pwF);
            if(JOptionPane.showConfirmDialog(dlg,p,"RESET PASSWORD",JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
                try{ String np=new String(pwF.getPassword()); AuthService.updatePassword(id, np);
                    AuthService.log(currentUser.id,"PWD_RESET",uname); com.pos.core.AppLogger.info("USER", "Password reset "+uname); JOptionPane.showMessageDialog(dlg,"Password updated for "+uname);
                }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,ex.getMessage()); com.pos.core.AppLogger.error("USER", "Pwd reset failed", ex); }
            }
        });
        delBtn.addActionListener(e->{
            int r=ut.getSelectedRow(); if(r<0){ JOptionPane.showMessageDialog(dlg,"Select user"); return; }
            String id=(String)um.getValueAt(r,0); String uname=(String)um.getValueAt(r,1);
            if(JOptionPane.showConfirmDialog(dlg,"Delete user "+uname+"?","Confirm",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                try{ AuthService.deleteUser(id, currentUser.id); AuthService.log(currentUser.id,"USER_DELETE",uname); com.pos.core.AppLogger.warn("USER", "Deleted "+uname); refresh.run(); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg,ex.getMessage()); }
            }
        });
        closeBtn.addActionListener(e-> dlg.dispose());
        dlg.add(sp, BorderLayout.CENTER);
        dlg.add(btns, BorderLayout.SOUTH);
        JLabel hint=new JLabel("ADMIN ONLY | Passwords stored in users table | Use MY PASSWORD to change own | All actions logged to shift_log");
        hint.setFont(new Font(FONT_MAIN, Font.PLAIN, 9)); hint.setForeground(new Color(100,100,100)); hint.setBorder(new EmptyBorder(4,8,4,8));
        dlg.add(hint, BorderLayout.NORTH);
        dlg.setVisible(true);
    }

    private void changeMyPassword(){
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        JPasswordField curF=new JPasswordField(), newF=new JPasswordField(), confF=new JPasswordField();
        for(JPasswordField f: new JPasswordField[]{curF,newF,confF}){ f.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); }
        p.add(styledLabel("CURRENT PASSWORD", NAVY_DARK)); p.add(curF);
        p.add(styledLabel("NEW PASSWORD", NAVY_DARK)); p.add(newF);
        p.add(styledLabel("CONFIRM NEW", NAVY_DARK)); p.add(confF);
        if(JOptionPane.showConfirmDialog(this,p,"MY PASSWORD | USER: "+currentUser.username,JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION){
            String cur=new String(curF.getPassword()), nw=new String(newF.getPassword()), cf=new String(confF.getPassword());
            if(!nw.equals(cf)){ JOptionPane.showMessageDialog(this,"New passwords do not match"); return; }
            try{
                if(!AuthService.verifyPassword(currentUser.id, cur)){ JOptionPane.showMessageDialog(this,"Current password incorrect"); com.pos.core.AppLogger.warn("AUTH", "Failed pwd change for "+currentUser.username); return; }
                AuthService.updatePassword(currentUser.id, nw);
                AuthService.log(currentUser.id,"PWD_CHANGE","Self change");
                com.pos.core.AppLogger.info("AUTH", "Password changed for "+currentUser.username);
                JOptionPane.showMessageDialog(this,"Password changed for "+currentUser.username+" - use new password next login");
            }catch(Exception e){ com.pos.core.AppLogger.error("AUTH", "Pwd change error", e); JOptionPane.showMessageDialog(this,e.getMessage()); }
        }
    }

    private void showLogsViewer(){
        if (!"ADMIN".equals(currentUser.role)) { JOptionPane.showMessageDialog(this,"LOGS requires ADMIN"); return; }
        JDialog dlg=new JDialog(this, "LOGS & AUDIT | I.M.S | ADMIN ONLY", true);
        dlg.setSize(900, 540); dlg.setLocationRelativeTo(this); dlg.setLayout(new BorderLayout(0,0));
        dlg.getContentPane().setBackground(Color.WHITE);
        JTabbedPane ltabs=new JTabbedPane(); ltabs.setFont(new Font(FONT_MAIN, Font.BOLD, 10)); ltabs.setBackground(Color.WHITE);
        String[] logs=new String[]{"app.log","error.log","warning.log", new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date())};
        String[] keys=new String[]{"app.log","error.log","warning.log","keylog-" + new java.text.SimpleDateFormat("yyyy-MM-dd").format(new java.util.Date()) + ".log"};
        for(int i=0;i<keys.length;i++){
            JTextArea ta=new JTextArea(); ta.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); ta.setEditable(false);
            ta.setBackground(Color.WHITE); ta.setBorder(new EmptyBorder(6,8,6,8));
            File f=new File(com.pos.core.DatabaseManager.resolveDataDir(), "logs/"+keys[i]);
            try{ if(f.exists()) ta.setText(new String(java.nio.file.Files.readAllBytes(f.toPath()))); else ta.setText("(no file yet) "+f.getAbsolutePath()); }catch(Exception e){ ta.setText(e.getMessage()); }
            ta.setCaretPosition(0);
            JScrollPane sp=new JScrollPane(ta); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
            ltabs.addTab(i==3?"KEYLOG TODAY":"  "+logs[i].toUpperCase()+"  ", sp);
        }
        // Bottom info
        JPanel info=new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4)); info.setBackground(LIGHT_BLUE); info.setBorder(new EmptyBorder(4,8,4,8));
        JLabel inf=new JLabel("LOGS: data/logs/ | error.log + warning.log + app.log + keylog-YYYY-MM-DD.log | Keylogger: audit trail per user, ADMIN-only, auto-rotated daily");
        inf.setFont(new Font(FONT_MAIN, Font.PLAIN, 9)); inf.setForeground(NAVY_DARK); info.add(inf);
        JButton openFolder=new JButton("OPEN LOGS FOLDER"); openFolder.setFont(new Font(FONT_MAIN, Font.BOLD, 9)); openFolder.setBackground(Color.WHITE);
        openFolder.addActionListener(e->{ try{ java.awt.Desktop.getDesktop().open(new File(com.pos.core.DatabaseManager.resolveDataDir(), "logs")); }catch(Exception ex){ JOptionPane.showMessageDialog(dlg, ex.getMessage()); }});
        info.add(openFolder);
        dlg.add(ltabs, BorderLayout.CENTER);
        dlg.add(info, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private void showCleanupDialog(){
        if (!"ADMIN".equals(currentUser.role)) { JOptionPane.showMessageDialog(this,"CLEANUP requires ADMIN"); return; }
        JPanel p=new JPanel(new BorderLayout(0,8)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,12,10,12));
        JLabel warn=new JLabel("AUTHORIZED CLEANUP | This will permanently delete history. Backup is created first.", SwingConstants.CENTER);
        warn.setFont(new Font(FONT_MAIN, Font.BOLD, 10)); warn.setForeground(new Color(160,40,20));
        warn.setBorder(new CompoundBorder(new LineBorder(new Color(230,160,150),1,false), new EmptyBorder(6,8,6,8))); warn.setOpaque(true); warn.setBackground(new Color(255,235,230));
        p.add(warn, BorderLayout.NORTH);
        JPanel opts=new JPanel(new GridLayout(0,1,4,4)); opts.setBackground(Color.WHITE);
        JCheckBox cbLedger=new JCheckBox("Stock Ledger (stock_ledger) - quantity history", true);
        JCheckBox cbJournal=new JCheckBox("Journal (journal_entries + journal_lines) - double-entry", true);
        JCheckBox cbSales=new JCheckBox("Sales Orders + Items (sales_orders, sales_order_items)", true);
        JCheckBox cbProd=new JCheckBox("Work Orders + Shift Log (production + logs)", false);
        JCheckBox keepProd=new JCheckBox("Keep Products (master data) - unchecked = DELETE ALL PRODUCTS + BOM", true);
        keepProd.setSelected(true);
        for(JCheckBox cb: new JCheckBox[]{cbLedger,cbJournal,cbSales,cbProd,keepProd}){ cb.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); cb.setBackground(Color.WHITE); opts.add(cb); }
        p.add(opts, BorderLayout.CENTER);
        JPanel auth=new JPanel(new GridLayout(0,2,6,6)); auth.setBackground(Color.WHITE); auth.setBorder(new CompoundBorder(new LineBorder(new Color(184,212,240),1,false), new EmptyBorder(8,8,8,8)));
        JTextField adminUserF=new JTextField(currentUser.username); adminUserF.setEditable(false); adminUserF.setBackground(new Color(240,247,255));
        JPasswordField adminPassF=new JPasswordField();
        JTextField confirmF=new JTextField(); confirmF.setFont(new Font(FONT_MAIN, Font.PLAIN, 10)); confirmF.setBorder(new CompoundBorder(new LineBorder(new Color(230,160,150),1,false), new EmptyBorder(4,7,4,7)));
        adminUserF.setFont(new Font(FONT_MAIN, Font.PLAIN, 11)); adminPassF.setFont(new Font(FONT_MAIN, Font.PLAIN, 11));
        for(JComponent f: new JComponent[]{adminUserF, adminPassF, confirmF}){ if(f instanceof JTextField) ((JTextField)f).setBorder(new CompoundBorder(new LineBorder(new Color(184,212,240),1,false), new EmptyBorder(4,7,4,7))); }
        auth.add(styledLabel("ADMIN USER", NAVY_DARK)); auth.add(adminUserF);
        auth.add(styledLabel("ADMIN PASSWORD *", NAVY_DARK)); auth.add(adminPassF);
        auth.add(styledLabel("TYPE 'CONFIRM' *", new Color(160,40,20))); auth.add(confirmF);
        p.add(auth, BorderLayout.SOUTH);
        JPanel presets=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0)); presets.setBackground(Color.WHITE);
        JButton presetFull=new JButton("FULL CLEANUP (KEEP PRODUCTS)"); presetFull.setFont(new Font(FONT_MAIN, Font.PLAIN, 9));
        presetFull.addActionListener(e->{ cbLedger.setSelected(true); cbJournal.setSelected(true); cbSales.setSelected(true); cbProd.setSelected(true); keepProd.setSelected(true); });
        JButton presetNewStart=new JButton("NEW STARTUP (DELETE PRODUCTS)"); presetNewStart.setFont(new Font(FONT_MAIN, Font.PLAIN, 9));
        presetNewStart.addActionListener(e->{ cbLedger.setSelected(true); cbJournal.setSelected(true); cbSales.setSelected(true); cbProd.setSelected(true); keepProd.setSelected(false); });
        presets.add(presetFull); presets.add(presetNewStart);
        p.add(presets, BorderLayout.AFTER_LAST_LINE);
        JPanel wrapper=new JPanel(new BorderLayout(0,0)); wrapper.setBackground(Color.WHITE);
        wrapper.add(p, BorderLayout.CENTER);
        wrapper.add(presets, BorderLayout.SOUTH);
        int r=JOptionPane.showConfirmDialog(this, wrapper, "AUTHORIZED CLEANUP | I.M.S", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if(r!=JOptionPane.OK_OPTION) return;
        String pwd=new String(adminPassF.getPassword());
        String conf=confirmF.getText().trim();
        if(!"CONFIRM".equals(conf)){ JOptionPane.showMessageDialog(this,"You must type CONFIRM"); return; }
        try{
            if(!AuthService.verifyPassword(currentUser.id, pwd)){ JOptionPane.showMessageDialog(this,"Admin password incorrect"); com.pos.core.AppLogger.warn("CLEANUP", "Failed auth for "+currentUser.username); return; }
        }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage()); return; }
        if(!cbLedger.isSelected() && !cbJournal.isSelected() && !cbSales.isSelected() && !cbProd.isSelected()){
            JOptionPane.showMessageDialog(this,"Select at least one history to clear"); return;
        }
        int confirm2=JOptionPane.showConfirmDialog(this, "FINAL CONFIRM: This will PERMANENTLY DELETE selected history.\nBackup will be created at data/backups/.\n\nContinue?", "FINAL CONFIRM", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if(confirm2!=JOptionPane.YES_OPTION) return;
        withProgress("CLEANUP","Authorizing and backing up...", dlg->{
            File backup=CleanupService.backupBeforeCleanup();
            CleanupService.Result res=new CleanupService.Result();
            if(cbLedger.isSelected() && cbJournal.isSelected() && cbSales.isSelected()){
                boolean keep=keepProd.isSelected();
                res=CleanupService.fullCleanup(keep);
            } else {
                if(cbLedger.isSelected()){ CleanupService.Result t=CleanupService.clearLedger(); res.ledger=t.ledger; }
                if(cbJournal.isSelected()){ CleanupService.Result t=CleanupService.clearJournal(); res.journalEntries=t.journalEntries; res.journalLines=t.journalLines; }
                if(cbSales.isSelected()){ CleanupService.Result t=CleanupService.clearSales(); res.orders=t.orders; res.orderItems=t.orderItems; }
                if(cbProd.isSelected()){ CleanupService.Result t=CleanupService.clearProductionAndLogs(); res.workOrders=t.workOrders; res.shiftLogs=t.shiftLogs; }
            }
            try{ AuthService.log(currentUser.id, "CLEANUP", "Backup "+backup.getName()+" | "+CleanupService.formatResult(res) + " | keepProducts="+keepProd.isSelected()); com.pos.core.AppLogger.warn("CLEANUP", "Executed "+CleanupService.formatResult(res)); }catch(Exception e){}
            String msg="CLEANUP COMPLETE\nBackup: "+backup.getAbsolutePath()+"\n"+CleanupService.formatResult(res);
            SwingUtilities.invokeLater(()->{
                JOptionPane.showMessageDialog(this, msg, "Cleanup Done", JOptionPane.INFORMATION_MESSAGE);
                hmiPanel.setMode("IDLE");
                loadProducts(); loadLedger(); loadJournals(); loadProduction();
            });
        });
    }
}
