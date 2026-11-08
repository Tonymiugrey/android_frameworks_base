/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.fonts.SystemFonts;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.text.FontConfig;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.List;

/** Requires the paired trident product font configuration and original font files. */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanSystemFontsTest {
    private static final int[] WEIGHTS = {100, 300, 400, 500, 900, 700};
    private static final String[] STYLES = {"Thin", "Light", "Regular", "Medium", "Heavy", "Bold"};

    @Test
    public void modernAndLegacyConfigurationsResolveOriginalDefaultFamily() {
        assertDefaultFamily(SystemFonts.getSystemPreinstalledFontConfig());
        assertDefaultFamily(SystemFonts.getSystemPreinstalledFontConfigFromLegacyXml());
    }

    @Test
    public void existingWeightAliasStillTargetsDefaultFamily() {
        FontConfig config = SystemFonts.getSystemPreinstalledFontConfig();
        FontConfig.Alias medium = null;
        for (FontConfig.Alias alias : config.getAliases()) {
            if ("sans-serif-medium".equals(alias.getName())) {
                medium = alias;
                break;
            }
        }
        assertNotNull(medium);
        assertEquals("sans-serif", medium.getOriginal());
        assertEquals(500, medium.getWeight());
        assertTrue(Typeface.getSystemFontMap().containsKey("lato"));
        assertTrue(Typeface.getSystemFontMap().containsKey("rubik"));
    }

    @Test
    public void defaultTextShapingUsesOriginalFilesAtEveryWeight() {
        for (int i = 0; i < WEIGHTS.length; i++) {
            PositionedGlyphs glyphs = shape("锤子Smartisan0123", WEIGHTS[i], false);
            assertTrue(glyphs.glyphCount() > 0);
            for (int j = 0; j < glyphs.glyphCount(); j++) {
                assertNotEquals(0, glyphs.getGlyphId(j));
                assertEquals(fontFile(STYLES[i]), glyphs.getFont(j).getFile());
            }
        }
    }

    @Test
    public void emojiAndArabicRetainSystemFallback() {
        for (String text : new String[] {"😀", "مرحبا"}) {
            PositionedGlyphs glyphs = shape(text, 400, "مرحبا".equals(text));
            assertTrue(glyphs.glyphCount() > 0);
            for (int i = 0; i < glyphs.glyphCount(); i++) {
                assertNotEquals(0, glyphs.getGlyphId(i));
                File file = glyphs.getFont(i).getFile();
                assertNotNull(file);
                assertFalse(file.getName().startsWith("Smartisan_Compact-"));
            }
        }
    }

    private static void assertDefaultFamily(FontConfig config) {
        FontConfig.NamedFamilyList sans = null;
        int matches = 0;
        for (FontConfig.NamedFamilyList family : config.getNamedFamilyLists()) {
            if ("sans-serif".equals(family.getName())) {
                sans = family;
                matches++;
            }
        }
        assertEquals(1, matches);
        List<FontConfig.Font> fonts = sans.getFamilies().get(0).getFontList();
        assertEquals(WEIGHTS.length, fonts.size());
        for (int i = 0; i < WEIGHTS.length; i++) {
            assertEquals(WEIGHTS[i], fonts.get(i).getStyle().getWeight());
            assertEquals(fontFile(STYLES[i]), fonts.get(i).getFile());
            assertTrue(fonts.get(i).getFile().isFile());
        }
        assertFalse(config.getFontFamilies().isEmpty());
    }

    private static File fontFile(String style) {
        return new File("/product/fonts/Smartisan_Compact-" + style + ".otf");
    }

    private static PositionedGlyphs shape(String text, int weight, boolean rtl) {
        Paint paint = new Paint();
        paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, weight, false));
        paint.setTextSize(32f);
        return TextRunShaper.shapeTextRun(text, 0, text.length(), 0, text.length(),
                0f, 0f, rtl, paint);
    }
}
