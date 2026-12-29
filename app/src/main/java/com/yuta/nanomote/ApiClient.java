package com.yuta.nanomote;

import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class ApiClient {
    public static final String BASE = "https://bdcodeshop.com/api/";
    private static volatile String token = "";
    private ApiClient() {}
    public static void setToken(String value) { token = value == null ? "" : value; }
    public static String token() { return token; }

    public static JSONObject call(String path, JSONObject body, String method) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        c.setRequestMethod(method);
        c.setConnectTimeout(12000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("X-Client", "NANO-MOTE-Android/1.0");
        if (!token.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + token);
        if (body != null) {
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = c.getResponseCode();
        InputStream stream = status < 400 ? c.getInputStream() : c.getErrorStream();
        StringBuilder raw = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) raw.append(line);
            }
        }
        c.disconnect();
        JSONObject result;
        try { result = new JSONObject(raw.toString()); }
        catch (Exception ignored) { result = new JSONObject().put("error", raw.toString().isEmpty() ? "Empty server response" : raw.toString()); }
        result.put("_http", status);
        return result;
    }

    public static JSONObject json(String... pairs) throws Exception {
        JSONObject result = new JSONObject();
        for (int i = 0; i + 1 < pairs.length; i += 2) result.put(pairs[i], pairs[i + 1]);
        return result;
    }

    public static String error(JSONObject result) {
        return result.optString("error", result.optString("message", "Something went wrong. Please try again."));
    }
}
