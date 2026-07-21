package com.yishuizhe.timedtap;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class OpenClawNotifier {
    interface Callback { void onComplete(boolean success); }

    private OpenClawNotifier() { }

    static void sendSuccess(Context context, String event, Callback callback) {
        String endpoint = AppState.notifyEndpoint(context);
        String token = AppState.notifyToken(context);
        new Thread(() -> {
            boolean sent = postSuccess(endpoint, token, event);
            new Handler(Looper.getMainLooper()).post(() -> callback.onComplete(sent));
        }, "OpenClawNotifier").start();
    }

    static boolean isConfigured(Context context) {
        return AppState.notifyEndpoint(context).startsWith("https://")
                && !AppState.notifyToken(context).isEmpty();
    }

    private static boolean postSuccess(String endpoint, String token, String event) {
        if (!endpoint.startsWith("https://") || token.isEmpty()) return false;
        HttpURLConnection connection = null;
        try {
            JSONObject body = new JSONObject();
            body.put("event", event);
            body.put("occurredAt", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date()));
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);

            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(8_000);
            connection.setReadTimeout(15_000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Authorization", "Bearer " + token);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
            }
            return connection.getResponseCode() >= 200 && connection.getResponseCode() < 300;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (connection != null) connection.disconnect();
        }
    }
}
