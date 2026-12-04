package com.gathin.tvhome;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TrendingModelsTest {

    @Test
    public void isPremiere_within45Days() {
        TrendingModels.Item i = new TrendingModels.Item();
        i.releaseDate = "2026-11-01";
        long now = 1795305600000L; // 2026-11-22 UTC
        assertTrue(TrendingModels.isPremiere(i, now, 45));
        i.releaseDate = "2025-01-01";
        assertFalse(TrendingModels.isPremiere(i, now, 45));
    }

    @Test
    public void clipboardTitle_includesYear() {
        TrendingModels.Item i = new TrendingModels.Item();
        i.title = "Dune";
        i.year = "2026";
        assertEquals("Dune (2026)", TrendingModels.clipboardTitle(i));
    }
}
