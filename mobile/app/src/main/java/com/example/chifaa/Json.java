package com.example.chifaa;

import org.json.*;

final class Json {
    static JSONObject json(Object... pairs) {
        JSONObject data = new JSONObject();
        try {
            for (int i = 0; i < pairs.length; i += 2) data.put((String) pairs[i], pairs[i + 1]);
        } catch (JSONException invalid) { throw new IllegalArgumentException(invalid); }
        return data;
    }

    static String value(JSONObject obj, String key) {
        return obj == null || obj.isNull(key) ? "" : obj.optString(key);
    }

    static String first(String text, int n) { return text.substring(0, Math.min(n, text.length())); }

    static String date(String text) {
        String[] parts = first(text, 10).split("-");
        return parts.length == 3 ? parts[2] + "/" + parts[1] + "/" + parts[0] : text;
    }
}
