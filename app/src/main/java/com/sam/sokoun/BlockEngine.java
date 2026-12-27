package com.sam.sokoun;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Turns the user's choice into the VpnService.Builder app lists.
 *
 * Android lets a VpnService route either a named set of apps into the tunnel
 * (addAllowedApplication) or everything except a named set
 * (addDisallowedApplication) - never both. Everything that enters the tunnel is
 * dropped, so:
 *
 *  - "block these apps": only the chosen apps enter the tunnel, everything else
 *    keeps the normal network path.
 *  - "allow only these apps": everything except the chosen apps (and this app
 *    itself) enters the tunnel.
 */
public final class BlockEngine {

    private BlockEngine() {}

    /** Packages to route into the tunnel explicitly (empty in allow-mode). */
    public static List<String> allowedAppsForVpn(Set<String> selected, int mode, String selfPkg) {
        List<String> out = new ArrayList<>();
        if (mode != Prefs.MODE_BLOCK) return out;
        for (String p : new LinkedHashSet<>(selected)) {
            if (p == null || p.isEmpty()) continue;
            if (p.equals(selfPkg)) continue;
            out.add(p);
        }
        return out;
    }

    /** Packages kept out of the tunnel. */
    public static List<String> disallowedAppsForVpn(Set<String> selected, int mode, String selfPkg) {
        List<String> out = new ArrayList<>();
        if (selfPkg != null) out.add(selfPkg);
        if (mode == Prefs.MODE_ALLOW) {
            for (String p : new LinkedHashSet<>(selected)) {
                if (p == null || p.isEmpty() || p.equals(selfPkg)) continue;
                out.add(p);
            }
        }
        return out;
    }

    /** Whether the tunnel is worth starting at all. */
    public static boolean shouldRun(Set<String> selected, int mode, boolean protecting) {
        if (!protecting) return false;
        if (selected == null || selected.isEmpty()) return false;
        return true;
    }

    /** Label for the log and the UI. */
    public static String modeLabel(int mode) {
        return mode == Prefs.MODE_ALLOW ? "اسمح بالمحدد فقط" : "احجب المحدد";
    }
}
