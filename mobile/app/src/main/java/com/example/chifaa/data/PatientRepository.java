package com.example.chifaa.data;

import com.example.chifaa.BuildConfig;
import java.io.IOException;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.*;

public final class PatientRepository {
    @FunctionalInterface
    interface Fetch {
        JSONObject get(String path, String token) throws Exception;
    }

    private final Fetch remote;
    private final PublicCache.Documents cache;

    public PatientRepository(ChifaaApi api, PublicCache.Documents cache) {
        this((path, token) -> api.request(path, "GET", null, token), cache);
    }

    PatientRepository(Fetch remote, PublicCache.Documents cache) {
        this.remote = remote;
        this.cache = cache;
    }

    public static List<JSONObject> rows(JSONArray array) {
        List<JSONObject> rows = new ArrayList<>();
        if (array != null) for (int i = 0; i < array.length(); i++) {
            JSONObject row = array.optJSONObject(i);
            if (row != null) rows.add(row);
        }
        return rows;
    }

    public static String today() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date());
    }

    public static boolean valid(String date) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        try { return date.length() == 10 && format.format(format.parse(date)).equals(date); }
        catch (Exception invalid) { return false; }
    }

    public static List<JSONObject> published(List<JSONObject> items) {
        String now = today();
        List<JSONObject> eligible = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JSONObject item : items) {
            String review = item.optString("review_date");
            String expiry = item.optString("expiry_date");
            if (Arrays.asList("French", "MSA", "Darija").contains(item.optString("language"))
                    && "Clinically approved".equals(item.optString("approval_status"))
                    && valid(expiry) && expiry.compareTo(now) >= 0
                    && valid(review) && review.compareTo(now) <= 0) {
                eligible.add(item);
                ids.add(item.optString("content_id"));
            }
        }
        eligible.removeIf(item -> ids.contains(item.optString("superseded_by")));
        return eligible;
    }

    public static class Listing {
        public final List<JSONObject> items;
        public final boolean offline;
        Listing(List<JSONObject> items, boolean offline) {
            this.items = items;
            this.offline = offline;
        }
    }

    private JSONObject read(String path) throws JSONException {
        String raw = cache.read(BuildConfig.CHIFAA_API_URL + path);
        if (raw == null) return new JSONObject();
        return raw.startsWith("[") ? new JSONObject().put("items", new JSONArray(raw)) : new JSONObject(raw);
    }

    private void save(String path, List<JSONObject> items, long time) throws JSONException {
        PublicCache.Entry entry = new PublicCache.Entry();
        entry.bucket = BuildConfig.CHIFAA_API_URL + path;
        entry.payload = new JSONObject().put("items", new JSONArray(items)).put("synced_at", time).toString();
        cache.put(entry);
    }

    public synchronized Listing list(String path, String token) throws Exception {
        if (!path.equals("/library") && !path.equals("/directory")) throw new IllegalArgumentException();
        JSONObject stored = read(path);
        List<JSONObject> old = rows(stored.optJSONArray("items"));
        List<JSONObject> items;
        boolean offline = false;
        try { items = rows(remote.get(path, token).getJSONArray("items")); }
        catch (IOException e) {
            if (old.isEmpty()) throw e;
            offline = true;
            items = old;
        }
        long time = offline ? stored.optLong("synced_at") : System.currentTimeMillis();
        if (path.equals("/directory")) {
            if (!offline) save(path, items, time);
        } else {
            items = published(items);
            Set<String> viewed = new HashSet<>();
            for (JSONObject row : old) viewed.add(row.optString("content_id"));
            List<JSONObject> keep = new ArrayList<>(items);
            keep.removeIf(item -> !viewed.contains(item.optString("content_id")));
            save(path, keep, time);
        }
        return new Listing(items, offline);
    }

    public synchronized void viewed(JSONObject item) throws JSONException {
        JSONObject stored = read("/library");
        List<JSONObject> items = rows(stored.optJSONArray("items"));
        items.removeIf(old -> old.optString("content_id").equals(item.optString("content_id")));
        items.add(0, item);
        save("/library", published(items), stored.optLong("synced_at"));
    }
}
