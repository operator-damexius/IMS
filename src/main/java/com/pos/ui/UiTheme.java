package com.pos.ui;

import java.awt.*;

/**
 * Centralized theme — single source for colors/fonts/spacing.
 * Aligned to BOOKLET.md §3 (60-30-10 light theme): white/slate surfaces,
 * slate text, industrial blue #2563EB primary, amber #D97706 warnings.
 * Legacy constant names are kept (mapped to the new tokens) so every
 * panel updates from this one file — no hardcoded hex in forms.
 */
public final class UiTheme {
    private UiTheme(){}

    // --- BOOKLET §3 tokens ---
    public static final Color SURFACE        = new Color(0xFFFFFF); // cards, sidebar, canvas (60%)
    public static final Color SURFACE_ALT    = new Color(0xF8FAFC); // Slate 50
    public static final Color BORDER         = new Color(0xE2E8F0); // Slate 200 hairlines
    public static final Color TEXT           = new Color(0x0F172A); // Slate 900 (30%)
    public static final Color TEXT_SECONDARY = new Color(0x475569); // Slate 600
    public static final Color TEXT_MUTED     = new Color(0x94A3B8); // Slate 400 — placeholders/disabled only
    public static final Color BRAND          = new Color(0x2563EB); // Industrial blue (10%)
    public static final Color BRAND_HOVER    = new Color(0x1D4ED8);
    public static final Color BRAND_TINT     = new Color(0xEFF6FF); // Blue 50
    public static final Color AMBER          = new Color(0xD97706);
    public static final Color AMBER_BG       = new Color(0xFFFBEB);
    public static final Color OK             = new Color(0x059669); // Emerald
    public static final Color ERR            = new Color(0xDC2626); // Crimson

    // --- Legacy names -> new tokens (all panels inherit the alignment) ---
    public static final Color NAVY_DARK   = TEXT;                  // was deep navy; now Slate 900
    public static final Color NAVY        = BRAND_HOVER;           // primary buttons/headers
    public static final Color NAVY_LIGHT  = BRAND;                 // links/accents
    public static final Color BLUE_MID    = new Color(0x3B82F6);
    public static final Color LIGHT_BLUE  = BRAND_TINT;
    public static final Color LIGHT_BG    = SURFACE_ALT;
    public static final Color CARD_BG     = SURFACE;
    public static final Color BORDER_BLUE = BORDER;
    public static final Color TEXT_DARK   = TEXT;
    public static final Color SUCCESS     = OK;
    public static final Color WARN_BG     = AMBER_BG;
    public static final Color WARN_FG     = new Color(0xB45309);   // readable amber-brown on AMBER_BG

    // --- On-dark tokens (header chips on Slate 900) ---
    public static final Color TEXT_ON_DARK   = new Color(0xFFFFFF);
    public static final Color MUTED_ON_DARK  = new Color(0xCBD5E1); // Slate 300
    public static final Color OK_ON_DARK     = new Color(0xA7F3D0); // Emerald 200 (readable on dark)
    public static final Color CHIP_ON_DARK   = new Color(0x1E293B); // Slate 800 chip fill

    // --- Layout scale (BOOKLET §3: 1440x900, 220px sidebar, 52px topbar, 38px rows) ---
    // Spacing scale (8pt base): 4 / 8 / 12 / 16 / 20 / 24 — always pick from the scale, never arbitrary.
    public static final int PAD       = 20;  // page padding
    public static final int PAD_SM    = 12;  // card inset
    public static final int GAP       = 16;  // card gaps
    public static final int GAP_SM    = 8;
    public static final int GAP_XS    = 4;
    public static final int GAP_LG    = 24;
    public static final int SIDEBAR_W = 220;
    public static final int TOPBAR_H  = 52;
    public static final int ROW_H     = 38;
    public static final int ARC       = 8;   // corner radius (cards/inputs/buttons)
    public static final int BTN_H     = 36;  // standard button height (Fitts: generous target, still dense-tool friendly)
    public static final int BTN_H_SM  = 32;  // compact/secondary actions

    // --- Type: Segoe UI everywhere; monospace only for codes/numbers via fontMono ---
    public static final String FONT_MAIN = "Segoe UI";
    public static Font fontMain(int style, int size){ return new Font(FONT_MAIN, style, size); }
    public static Font fontSegoe(int style, int size){ return new Font("Segoe UI", style, size); }
    public static Font fontMono(int style, int size){ return new Font("Consolas", style, size); }
}
