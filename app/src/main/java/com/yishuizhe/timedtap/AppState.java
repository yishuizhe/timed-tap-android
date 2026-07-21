package com.yishuizhe.timedtap;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class AppState {
    static final class Schedule {
        long id;
        int minuteOfDay;
        int endMinuteOfDay;
        boolean randomWindow;
        boolean weekdaysOnly;
        boolean enabled;

        Schedule(long id, int minuteOfDay, boolean weekdaysOnly, boolean enabled) {
            this(id, minuteOfDay, minuteOfDay, false, weekdaysOnly, enabled);
        }

        Schedule(long id, int minuteOfDay, int endMinuteOfDay, boolean randomWindow,
                 boolean weekdaysOnly, boolean enabled) {
            this.id = id;
            this.minuteOfDay = minuteOfDay;
            this.endMinuteOfDay = endMinuteOfDay;
            this.randomWindow = randomWindow;
            this.weekdaysOnly = weekdaysOnly;
            this.enabled = enabled;
        }
    }

    static final class TapStep {
        static final String TAP = "tap";
        static final String HOME = "home";
        String type;
        float xRatio;
        float yRatio;
        long delayMs;

        TapStep(float xRatio, float yRatio, long delayMs) {
            this(TAP, xRatio, yRatio, delayMs);
        }

        TapStep(String type, float xRatio, float yRatio, long delayMs) {
            this.type = type;
            this.xRatio = xRatio;
            this.yRatio = yRatio;
            this.delayMs = delayMs;
        }

        static TapStep home(long delayMs) { return new TapStep(HOME, 0, 0, delayMs); }
    }

    private static final String PREFS = "timed_tap_state";
    private static final String DEFAULT_HOLIDAYS = String.join(",", Arrays.asList(
            "2025-01-01", "2025-01-28", "2025-01-29", "2025-01-30", "2025-01-31",
            "2025-02-01", "2025-02-02", "2025-02-03", "2025-02-04", "2025-04-04",
            "2025-04-05", "2025-04-06", "2025-05-01", "2025-05-02", "2025-05-03",
            "2025-05-04", "2025-05-05", "2025-05-31", "2025-06-01", "2025-06-02",
            "2025-10-01", "2025-10-02", "2025-10-03", "2025-10-04", "2025-10-05",
            "2025-10-06", "2025-10-07", "2025-10-08",
            "2026-01-01", "2026-01-02", "2026-01-03", "2026-02-15", "2026-02-16",
            "2026-02-17", "2026-02-18", "2026-02-19", "2026-02-20", "2026-02-21",
            "2026-02-22", "2026-02-23", "2026-04-04", "2026-04-05", "2026-04-06",
            "2026-05-01", "2026-05-02", "2026-05-03", "2026-05-04", "2026-05-05",
            "2026-06-19", "2026-06-20", "2026-06-21", "2026-09-25", "2026-09-26",
            "2026-09-27", "2026-10-01", "2026-10-02", "2026-10-03", "2026-10-04",
            "2026-10-05", "2026-10-06", "2026-10-07"
    ));

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static List<Schedule> schedules(Context context) {
        List<Schedule> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs(context).getString("schedules", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                int minute = o.getInt("minute");
                result.add(new Schedule(o.getLong("id"), minute, o.optInt("endMinute", minute),
                        o.optBoolean("randomWindow", false), o.optBoolean("weekdays", true),
                        o.optBoolean("enabled", true)));
            }
        } catch (Exception ignored) { }
        return result;
    }

    static void saveSchedules(Context context, List<Schedule> schedules) {
        JSONArray array = new JSONArray();
        try {
            for (Schedule s : schedules) {
                JSONObject o = new JSONObject();
                o.put("id", s.id);
                o.put("minute", s.minuteOfDay);
                o.put("endMinute", s.endMinuteOfDay);
                o.put("randomWindow", s.randomWindow);
                o.put("weekdays", s.weekdaysOnly);
                o.put("enabled", s.enabled);
                array.put(o);
            }
        } catch (Exception ignored) { }
        prefs(context).edit().putString("schedules", array.toString()).apply();
    }

    static List<TapStep> steps(Context context) {
        List<TapStep> result = new ArrayList<>();
        if (prefs(context).getInt("recording_format", 1) < 2) return result;
        try {
            JSONArray array = new JSONArray(prefs(context).getString("steps", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                result.add(new TapStep(o.optString("type", TapStep.TAP),
                        (float) o.optDouble("x", 0), (float) o.optDouble("y", 0), o.getLong("delay")));
            }
        } catch (Exception ignored) { }
        return result;
    }

    static void saveSteps(Context context, List<TapStep> steps) {
        JSONArray array = new JSONArray();
        try {
            for (TapStep step : steps) {
                JSONObject o = new JSONObject();
                o.put("type", step.type);
                o.put("x", step.xRatio);
                o.put("y", step.yRatio);
                o.put("delay", step.delayMs);
                array.put(o);
            }
        } catch (Exception ignored) { }
        prefs(context).edit().putString("steps", array.toString()).putInt("recording_format", 2).apply();
    }

    static String holidayText(Context context) { return prefs(context).getString("holidays", DEFAULT_HOLIDAYS); }
    static void setHolidayText(Context context, String value) { prefs(context).edit().putString("holidays", value).apply(); }
    static void setLastResult(Context context, String value) { prefs(context).edit().putString("last_result", value).apply(); }
    static String lastResult(Context context) { return prefs(context).getString("last_result", "尚未执行"); }

    static String notifyEndpoint(Context context) {
        return prefs(context).getString("notify_endpoint", BuildConfig.TIMEDTAP_NOTIFY_ENDPOINT);
    }

    static String notifyToken(Context context) {
        return prefs(context).getString("notify_token", BuildConfig.TIMEDTAP_NOTIFY_TOKEN);
    }

    static boolean notifyEnabled(Context context) {
        boolean configuredByBuild = !BuildConfig.TIMEDTAP_NOTIFY_ENDPOINT.isEmpty()
                && !BuildConfig.TIMEDTAP_NOTIFY_TOKEN.isEmpty();
        return prefs(context).getBoolean("notify_enabled", configuredByBuild);
    }

    static void saveNotifySettings(Context context, boolean enabled, String endpoint, String token) {
        prefs(context).edit().putBoolean("notify_enabled", enabled)
                .putString("notify_endpoint", endpoint.trim())
                .putString("notify_token", token.trim()).apply();
    }

    static void setNotifyEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean("notify_enabled", enabled).apply();
    }

    static Set<LocalDate> holidays(Context context) {
        Set<LocalDate> dates = new HashSet<>();
        for (String raw : holidayText(context).split("[,，\\s]+")) {
            try { if (!raw.isEmpty()) dates.add(LocalDate.parse(raw.trim())); } catch (Exception ignored) { }
        }
        return dates;
    }
}
