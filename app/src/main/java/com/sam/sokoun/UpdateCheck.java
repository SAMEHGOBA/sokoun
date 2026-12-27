package com.sam.sokoun;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The rule for offering an update, kept away from the network so it can be
 * tested on its own.
 *
 * A release is only offered when its body carries a bare {@code versionCode:}
 * line, that line appears with a single value, an APK asset is attached, and the
 * code is strictly higher than the installed one. Anything else is refused: a
 * card offering a build we could not read is worse than no card at all.
 */
public final class UpdateCheck {

    private static final Pattern CODE_LINE = Pattern.compile("^versionCode:\\s*([0-9]+)\\s*$");
    private static final Pattern SHA_LINE = Pattern.compile("(?i)^SHA-256:\\s*`?([0-9a-f]{64})`?\\s*$");

    public static final class Result {
        public final boolean offer;
        public final int versionCode;
        public final String sha256;
        public final String reason;

        Result(boolean offer, int versionCode, String sha256, String reason) {
            this.offer = offer;
            this.versionCode = versionCode;
            this.sha256 = sha256;
            this.reason = reason;
        }

        static Result no(String reason) { return new Result(false, 0, null, reason); }
    }

    private UpdateCheck() {}

    public static Result evaluate(String body, int installedCode, boolean hasApk) {
        if (body == null || body.isEmpty()) return Result.no("no release body");

        List<Integer> codes = new ArrayList<>();
        for (String raw : body.split("\r?\n")) {
            Matcher m = CODE_LINE.matcher(raw.trim());
            if (!m.matches()) continue;
            long value;
            try {
                value = Long.parseLong(m.group(1));
            } catch (Throwable t) {
                return Result.no("versionCode is not a number");
            }
            if (value <= 0 || value > Integer.MAX_VALUE) return Result.no("versionCode out of range");
            codes.add((int) value);
        }

        if (codes.isEmpty()) return Result.no("no versionCode line");
        int code = codes.get(0);
        for (int other : codes) {
            if (other != code) return Result.no("versionCode line disagrees with itself");
        }
        if (!hasApk) return Result.no("no apk in the release");
        if (code <= installedCode) return Result.no("not newer than " + installedCode);

        return new Result(true, code, sha256(body), "");
    }

    /** The hash the release body declares, or null when it declares none. */
    public static String sha256(String body) {
        if (body == null) return null;
        for (String raw : body.split("\r?\n")) {
            Matcher m = SHA_LINE.matcher(raw.trim());
            if (m.matches()) return m.group(1).toLowerCase(java.util.Locale.US);
        }
        return null;
    }
}
