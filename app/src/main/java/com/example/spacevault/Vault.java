package com.example.spacevault;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** كل الإعدادات: كلمات السر، المساحات، شكل الآلة الحاسبة. */
public final class Vault {

    private Vault() {}

    public static SharedPreferences p(Context c) {
        return c.getSharedPreferences("vault", Context.MODE_PRIVATE);
    }

    public static List<String> pins(Context c) {
        String raw = p(c).getString("pins", "");
        List<String> out = new ArrayList<>();
        if (!raw.isEmpty()) {
            for (String s : raw.split(",")) {
                if (!s.isEmpty()) out.add(s);
            }
        }
        return out;
    }

    private static void savePins(Context c, List<String> pins) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pins.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(pins.get(i));
        }
        p(c).edit().putString("pins", sb.toString()).apply();
    }

    public static int spaceOfPin(Context c, String pin) {
        return pins(c).indexOf(pin);
    }

    public static boolean addPin(Context c, String pin) {
        if (pin == null || pin.length() < 4) return false;
        List<String> all = pins(c);
        if (all.contains(pin)) return false;
        all.add(pin);
        savePins(c, all);
        return true;
    }

    public static boolean removePin(Context c, String pin) {
        List<String> all = pins(c);
        if (all.size() <= 1) return false;
        boolean ok = all.remove(pin);
        if (ok) savePins(c, all);
        return ok;
    }

    public static String spaceName(Context c, int space) {
        return p(c).getString("space_name_" + space, "مساحة " + (space + 1));
    }

    public static void setSpaceName(Context c, int space, String name) {
        p(c).edit().putString("space_name_" + space, name).apply();
    }

    public static int spaceOfApp(Context c, String pkg) {
        return p(c).getInt("app_space_" + pkg, 0);
    }

    public static void setSpaceOfApp(Context c, String pkg, int space) {
        p(c).edit().putInt("app_space_" + pkg, space).apply();
    }

    public static int theme(Context c) {
        return p(c).getInt("theme", 0);
    }

    public static void setTheme(Context c, int theme) {
        p(c).edit().putInt("theme", theme).apply();
    }

    public static int[] colors(int theme) {
        switch (theme) {
            case 1:  return new int[]{0xFF0B1E2E, 0xFF15324A, 0xFFFFFFFF};
            case 2:  return new int[]{0xFF0C1F13, 0xFF1B3A24, 0xFFFFFFFF};
            case 3:  return new int[]{0xFFF2F2F2, 0xFFFFFFFF, 0xFF000000};
            case 4:  return new int[]{0xFF1A0B22, 0xFF2C1440, 0xFFFFFFFF};
            default: return new int[]{0xFF000000, 0xFF1C1C1E, 0xFFFFFFFF};
        }
    }

    public static String themeName(int theme) {
        switch (theme) {
            case 1: return "أزرق";
            case 2: return "أخضر";
            case 3: return "أبيض";
            case 4: return "بنفسجي";
            default: return "أسود";
        }
    }
}
