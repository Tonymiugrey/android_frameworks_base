/* Copyright (C) 2026 Smartisan OS Modern. Licensed under the Apache License, Version 2.0. */
package com.android.internal.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.graphics.FontListParser;
import android.graphics.fonts.FontCustomizationParser;
import android.text.FontConfig;
import android.util.Xml;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SmartisanFontCustomizationTest {
    @Test
    public void existingCustomizationAndConstructorsKeepPlatformFallbackOrder() throws Exception {
        FontCustomizationParser.Result[] results = {
                new FontCustomizationParser.Result(),
                new FontCustomizationParser.Result(Collections.emptyMap(),
                        Collections.emptyList(), Collections.emptyList()),
                parseCustomization("")
        };
        for (FontCustomizationParser.Result result : results) {
            assertTrue(result.getAdditionalDefaultFallbackFamilies().isEmpty());
            FontConfig config = readSystem(result);
            assertEquals(2, config.getFontFamilies().size());
            assertEquals("platform.otf", config.getFontFamilies().get(0)
                    .getFontList().get(0).getFile().getName());
        }
    }

    @Test
    public void explicitGlobalFamiliesPrecedePlatformFallbacksInDocumentOrder() throws Exception {
        FontCustomizationParser.Result result = parseCustomization(
                "<family customizationType='new-default-fallback-family' variant='compact'>"
                + "<font>Roboto-Regular.ttf</font></family>"
                + "<family customizationType='new-default-fallback-family' variant='elegant'>"
                + "<font>Roboto-Regular.ttf</font></family>");
        FontConfig config = readSystem(result);
        List<FontConfig.FontFamily> families = config.getFontFamilies();
        assertEquals(4, families.size());
        assertEquals(FontConfig.FontFamily.VARIANT_COMPACT, families.get(0).getVariant());
        assertEquals(FontConfig.FontFamily.VARIANT_ELEGANT, families.get(1).getVariant());
        assertEquals("platform.otf", families.get(2).getFontList().get(0).getFile().getName());
        assertEquals(1, config.getNamedFamilyLists().size());
        assertEquals("sans-serif", config.getNamedFamilyLists().get(0).getName());
    }

    @Test(expected = IllegalArgumentException.class)
    public void globalFallbackFamilyRejectsNamedFamilyAttributes() throws Exception {
        parseCustomization("<family customizationType='new-default-fallback-family' name='bad'>"
                + "<font>Roboto-Regular.ttf</font></family>");
    }

    @Test
    public void emptyAndMissingGlobalFamiliesDoNotDisplaceWorkingFonts() throws Exception {
        FontCustomizationParser.Result result = parseCustomization(
                "<family customizationType='new-default-fallback-family'/>"
                + "<family customizationType='new-default-fallback-family'>"
                + "<font>SmartisanFontCustomizationTest-absent.otf</font></family>"
                + "<family customizationType='new-default-fallback-family'>"
                + "<font>Roboto-Regular.ttf</font></family>");
        assertEquals(1, result.getAdditionalDefaultFallbackFamilies().size());
        assertEquals(3, readSystem(result).getFontFamilies().size());
    }

    private static FontCustomizationParser.Result parseCustomization(String families)
            throws Exception {
        String xml = "<fonts-modification>" + families + "</fonts-modification>";
        return FontCustomizationParser.parse(bytes(xml), "/system/fonts/", null);
    }

    private static FontConfig readSystem(FontCustomizationParser.Result customization)
            throws Exception {
        String xml = "<familyset><family name='sans-serif'><font>platform.otf</font></family>"
                + "<family lang='und-Arab'><font>fallback.otf</font></family></familyset>";
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(bytes(xml), "UTF-8");
        parser.nextTag();
        return FontListParser.readFamilies(parser, "/system/fonts/", customization, null,
                0L, 0, true);
    }

    private static ByteArrayInputStream bytes(String xml) {
        return new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8));
    }
}
