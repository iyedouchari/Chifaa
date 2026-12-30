package com.example.chifaa.data;

import com.example.chifaa.BuildConfig;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.*;

public final class ChifaaApi {
    public static final class ApiFailure extends Exception {
        public ApiFailure(String code) { super(code); }
    }

    public JSONObject request(String path, String method, JSONObject body, String token) throws Exception {
        String url = BuildConfig.CHIFAA_API_URL.replaceAll("/+$", "");
        if (!BuildConfig.DEBUG && !url.startsWith("https://")) throw new ApiFailure("HTTPS_REQUIRED");
        HttpURLConnection conn = (HttpURLConnection) new URL(url + path).openConnection();
        try {
            conn.setRequestMethod(method);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) conn.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int status = conn.getResponseCode();
            if (status == 401) throw new ApiFailure("AUTH_REQUIRED");
            boolean ok = status >= 200 && status < 300;
            StringBuilder raw = new StringBuilder();
            try (InputStream in = ok ? conn.getInputStream() : conn.getErrorStream()) {
                if (in != null) {
                    Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8);
                    char[] buffer = new char[4096];
                    int size;
                    while ((size = reader.read(buffer)) != -1) raw.append(buffer, 0, size);
                }
            }
            JSONObject response;
            try { response = new JSONObject(raw.toString()); }
            catch (JSONException e) { response = new JSONObject(); }
            if (!ok) {
                JSONObject error = response.optJSONObject("error");
                throw new ApiFailure(error == null ? "HTTP_ERROR" : error.optString("code"));
            }
            return response;
        } finally {
            conn.disconnect();
        }
    }
}
