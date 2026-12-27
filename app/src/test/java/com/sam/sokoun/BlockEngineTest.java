package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class BlockEngineTest {

    private static Set<String> set(String... v) { return new HashSet<>(Arrays.asList(v)); }

    @Test public void blockModeRoutesOnlyTheChosenAppsIntoTunnel() {
        Set<String> chosen = set("com.instagram.android", "com.zhiliaoapp.musically");
        List<String> allowed = BlockEngine.allowedAppsForVpn(chosen, Prefs.MODE_BLOCK, "com.sam.sokoun");
        assertEquals(2, allowed.size());
        assertTrue(allowed.contains("com.instagram.android"));
        // nothing is excluded from the tunnel in block mode except our own app
        List<String> disallowed = BlockEngine.disallowedAppsForVpn(chosen, Prefs.MODE_BLOCK, "com.sam.sokoun");
        assertEquals(1, disallowed.size());
        assertEquals("com.sam.sokoun", disallowed.get(0));
    }

    @Test public void allowModeExcludesTheChosenAppsAndThisApp() {
        Set<String> chosen = set("com.whatsapp");
        List<String> allowed = BlockEngine.allowedAppsForVpn(chosen, Prefs.MODE_ALLOW, "com.sam.sokoun");
        assertTrue(allowed.isEmpty());
        List<String> disallowed = BlockEngine.disallowedAppsForVpn(chosen, Prefs.MODE_ALLOW, "com.sam.sokoun");
        assertEquals(2, disallowed.size());
        assertTrue(disallowed.contains("com.whatsapp"));
        assertTrue(disallowed.contains("com.sam.sokoun"));
    }

    @Test public void thisAppIsNeverRoutedIntoItsOwnTunnel() {
        Set<String> chosen = set("com.sam.sokoun", "com.instagram.android");
        List<String> allowed = BlockEngine.allowedAppsForVpn(chosen, Prefs.MODE_BLOCK, "com.sam.sokoun");
        assertFalse(allowed.contains("com.sam.sokoun"));
        assertEquals(1, allowed.size());
    }

    @Test public void noSelectionMeansNoTunnel() {
        assertFalse(BlockEngine.shouldRun(set(), Prefs.MODE_BLOCK, true));
        assertFalse(BlockEngine.shouldRun(set("a"), Prefs.MODE_BLOCK, false));
        assertTrue(BlockEngine.shouldRun(set("a"), Prefs.MODE_BLOCK, true));
        assertTrue(BlockEngine.shouldRun(set("a"), Prefs.MODE_ALLOW, true));
    }
}
