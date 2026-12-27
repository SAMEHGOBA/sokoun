package com.sam.sokoun;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * The rules that decide whether a release is worth offering. A wrong card is
 * worse than no card, so every refusal case is pinned here.
 */
public class UpdateCheckTest {

    private static final String HEX =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test public void offersANewerCode() {
        UpdateCheck.Result r = UpdateCheck.evaluate("versionCode: 2\nSHA-256: " + HEX + "\n- أول تحديث", 1, true);
        assertTrue(r.offer);
        assertEquals(2, r.versionCode);
        assertEquals(HEX, r.sha256);
    }

    @Test public void refusesWhenTheLineIsMissing() {
        assertFalse(UpdateCheck.evaluate("## 1.1\n- تحديث", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("", 1, true).offer);
        assertFalse(UpdateCheck.evaluate(null, 1, true).offer);
    }

    @Test public void refusesWhenTheLineIsNotABareLine() {
        assertFalse(UpdateCheck.evaluate("التحديث ده versionCode: 9", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("## versionCode: 9", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("versionCode: abc", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("versionCode: 9 extra words", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("versionCode: -3", 1, true).offer);
        assertFalse(UpdateCheck.evaluate("versionCode: 99999999999", 1, true).offer);
    }

    @Test public void refusesWhenTheLineAppearsTwiceWithDifferentNumbers() {
        assertFalse(UpdateCheck.evaluate("versionCode: 9\nversionCode: 10", 1, true).offer);
    }

    @Test public void acceptsTheSameLineTwice() {
        UpdateCheck.Result r = UpdateCheck.evaluate("versionCode: 9\nversionCode: 9", 1, true);
        assertTrue(r.offer);
        assertEquals(9, r.versionCode);
    }

    @Test public void refusesUnlessStrictlyNewer() {
        assertFalse(UpdateCheck.evaluate("versionCode: 5", 5, true).offer);
        assertFalse(UpdateCheck.evaluate("versionCode: 4", 5, true).offer);
        assertTrue(UpdateCheck.evaluate("versionCode: 6", 5, true).offer);
    }

    @Test public void refusesWithoutAnApkAsset() {
        assertFalse(UpdateCheck.evaluate("versionCode: 9", 1, false).offer);
    }

    @Test public void toleratesSpacingAroundTheLine() {
        assertTrue(UpdateCheck.evaluate("  versionCode:   12  \n", 1, true).offer);
        assertEquals(12, UpdateCheck.evaluate("versionCode:12", 1, true).versionCode);
    }

    @Test public void readsTheHashOnlyFromItsOwnLine() {
        assertEquals(HEX, UpdateCheck.sha256("versionCode: 2\nSHA-256: " + HEX));
        assertEquals(HEX, UpdateCheck.sha256("SHA-256: `" + HEX + "`"));
        assertNull(UpdateCheck.sha256("SHA-256: not-a-hash"));
        assertNull(UpdateCheck.sha256("versionCode: 2"));
        assertNull(UpdateCheck.sha256(null));
    }

    @Test public void anOfferWithoutAHashIsStillAnOffer() {
        UpdateCheck.Result r = UpdateCheck.evaluate("versionCode: 3", 2, true);
        assertTrue(r.offer);
        assertNull(r.sha256);
    }
}
