package com.pos.ui;

import java.awt.*;

/** Centralized theme - single source for colors/fonts. Edit here, all panels update. */
public final class UiTheme {
    private UiTheme(){}
    public static final Color NAVY_DARK   = new Color(10, 38, 71);
    public static final Color NAVY        = new Color(20, 66, 114);
    public static final Color NAVY_LIGHT  = new Color(32, 83, 117);
    public static final Color BLUE_MID    = new Color(44, 116, 179);
    public static final Color LIGHT_BLUE  = new Color(232, 244, 255);
    public static final Color LIGHT_BG    = new Color(240, 247, 255);
    public static final Color CARD_BG     = Color.WHITE;
    public static final Color BORDER_BLUE = new Color(184, 212, 240);
    public static final Color TEXT_DARK   = new Color(15, 30, 55);
    public static final Color SUCCESS     = new Color(16, 120, 80);
    public static final Color WARN_BG     = new Color(255, 235, 230);
    public static final Color WARN_FG     = new Color(160, 40, 20);
    public static final String FONT_MAIN = "Consolas";
    public static Font fontMain(int style, int size){ return new Font(FONT_MAIN, style, size); }
    public static Font fontSegoe(int style, int size){ return new Font("Segoe UI", style, size); }
}
