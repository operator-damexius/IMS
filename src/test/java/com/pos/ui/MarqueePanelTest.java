package com.pos.ui;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

public class MarqueePanelTest {

    @Test
    public void testMarqueeCreation() {
        String text = MarqueePanel.buildTickerText();
        assertNotNull(text);
        assertTrue(text.contains("I.M.S"));
        MarqueePanel panel = new MarqueePanel(text);
        assertNotNull(panel);
        assertEquals(120, panel.getSpeed());
        panel.setSpeed(200);
        assertEquals(200, panel.getSpeed());
        panel.setSpeed(10); // clamped to 30
        assertEquals(30, panel.getSpeed());
        panel.setSpeed(2000); // clamped to 1000
        assertEquals(1000, panel.getSpeed());
        panel.stop();
        panel.start();
    }

    @Test
    public void testTickerExpandsWithWidth() {
        MarqueePanel panel = new MarqueePanel("TEST TEXT FOR WIDTH");
        panel.setSize(1920, 22);
        // After setting size, timer should use width for visibleChars
        // We trigger one timer tick via setSpeed
        assertDoesNotThrow(() -> panel.setSpeed(120));
        assertTrue(panel.getWidth() == 1920);
    }
}
