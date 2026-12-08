package cn.dayline.app;

import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** User-owned annotations and excerpts; the bundled corpus always remains read-only. */
final class LibraryStore {
    static final Object LOCK = new Object();
    static final String ENTRIES = "library_v1", RECENT = "recent_v1";
    static final int MAX_ENTRIES = 20000, MAX_CUSTOM = 5000;
    private final SharedPreferences prefs;
    private String cachedRaw;
    private JSONObject cachedEntries;

    LibraryStore(SharedPreferences prefs) { this.prefs = prefs; }

    JSONObject entries() { return object(prefs.getString(ENTRIES, "{}")); }
    private synchronized JSONObject snapshot(){String raw=prefs.getString(ENTRIES,"{}");if(cachedEntries==null||!raw.equals(cachedRaw)){cachedRaw=raw;cachedEntries=object(raw);}return cachedEntries;}
    Set<String> favorites() { return new HashSet<>(prefs.getStringSet("favorites", new HashSet<String>())); }
    boolean isFavorite(int id) { return favorites().contains(String.valueOf(id)); }
    boolean toggle(int id) {
        synchronized (LOCK) {
            Set<String> ids = favorites();
            boolean added = ids.add(String.valueOf(id));
            if (!added) ids.remove(String.valueOf(id));
            prefs.edit().putStringSet("favorites", ids).apply();
            return added;
        }
    }
    JSONObject detail(int id) {
        JSONObject value = snapshot().optJSONObject(String.valueOf(id));
        return value == null ? new JSONObject() : object(value.toString());
    }
    String folder(int id) { return detail(id).optString("folder"); }
    String note(int id) { return detail(id).optString("note"); }
    String tags(int id) { return detail(id).optString("tags"); }
    Set<String> folders() {
        Set<String> result = new java.util.TreeSet<>();
        JSONObject all = snapshot();
        for (Iterator<String> it = all.keys(); it.hasNext();) {
            JSONObject entry = all.optJSONObject(it.next());
            if (entry != null && !entry.optString("folder").isEmpty()) result.add(entry.optString("folder"));
        }
        return result;
    }
    void annotate(int id, String folder, String tags, String note) throws JSONException {
        synchronized (LOCK) {
            JSONObject all = entries(), entry = detail(id);
            if (!all.has(String.valueOf(id)) && all.length() >= MAX_ENTRIES) throw new JSONException("收藏记录已达上限");
            entry.put("folder", limited(folder, 40)).put("tags", cleanTags(tags)).put("note", limited(note, 4000));
            all.put(String.valueOf(id), entry);
            prefs.edit().putString(ENTRIES, all.toString()).apply();
        }
    }
    Quote saveCustom(Quote previous, String text, String author, String source) throws JSONException {
        if(previous!=null&&previous.id>=0)throw new JSONException("内置句子不能改写，请另存为自己的摘抄");
        text = limited(text, 6000);
        if (text.isEmpty()) throw new JSONException("请写下一句话");
        synchronized (LOCK) {
            JSONObject all = entries();
            if (previous == null && (customQuotes().size() >= MAX_CUSTOM || all.length() >= MAX_ENTRIES)) throw new JSONException("摘抄数量已达上限");
            int id = previous == null ? nextId(all) : previous.id;
            JSONObject entry = detail(id);
            entry.put("text", text).put("author", limited(author, 200)).put("source", limited(source, 300));
            if (!entry.has("uuid")) entry.put("uuid", UUID.randomUUID().toString());
            all.put(String.valueOf(id), entry);
            Set<String> ids = favorites(); ids.add(String.valueOf(id));
            prefs.edit().putString(ENTRIES, all.toString()).putStringSet("favorites", ids).apply();
            return custom(id, entry);
        }
    }
    void deleteCustom(int id) {
        if (id >= 0) return;
        synchronized (LOCK) {
            JSONObject all = entries(); all.remove(String.valueOf(id));
            Set<String> ids = favorites(); ids.remove(String.valueOf(id));
            JSONArray recent = new JSONArray(); for (int n : recent()) if (n != id) recent.put(n);
            prefs.edit().putString(ENTRIES, all.toString()).putStringSet("favorites", ids).putString(RECENT, recent.toString()).apply();
        }
    }
    Quote customById(int id) { return id < 0 ? custom(id, detail(id)) : null; }
    List<Quote> customQuotes() {
        List<Quote> result = new ArrayList<>(); JSONObject all = snapshot();
        for (Iterator<String> it = all.keys(); it.hasNext();) {
            String key = it.next();
            try { Quote q = custom(Integer.parseInt(key), all.getJSONObject(key)); if (q != null) result.add(q); } catch (Exception ignored) { }
        }
        java.util.Collections.sort(result, (a,b) -> Integer.compare(a.id,b.id)); return result;
    }
    String searchable(Quote q) {
        JSONObject e = snapshot().optJSONObject(String.valueOf(q.id));if(e==null)e=new JSONObject();
        return (q.text + " " + q.author + " " + q.source + " " + e.optString("folder") + " " + e.optString("tags") + " " + e.optString("note")).toLowerCase(Locale.ROOT);
    }
    void remember(int id) {
        synchronized (LOCK) {
            List<Integer> old = recent(); if (!old.isEmpty() && old.get(0) == id) return;
            JSONArray rows = new JSONArray(); rows.put(id);
            for (int value : old) if (value != id && rows.length() < 100) rows.put(value);
            prefs.edit().putString(RECENT, rows.toString()).apply();
        }
    }
    List<Integer> recent() {
        List<Integer> result = new ArrayList<>();
        try { JSONArray rows = new JSONArray(prefs.getString(RECENT, "[]")); for (int i=0;i<Math.min(100,rows.length());i++) result.add(rows.getInt(i)); } catch (JSONException ignored) { }
        return result;
    }
    static JSONObject object(String value) { try { return new JSONObject(value); } catch (JSONException e) { return new JSONObject(); } }
    static int nextId(JSONObject rows) { int id=-1; while(rows.has(String.valueOf(id))) id--; return id; }
    static Quote custom(int id, JSONObject entry) {
        return id < 0 && entry != null && !entry.optString("text").isEmpty() ? new Quote(id,entry.optString("text"),entry.optString("source"),entry.optString("author"),"personal") : null;
    }
    static String limited(String value, int max) throws JSONException {
        String text=value==null?"":value.trim(); if(text.length()>max)throw new JSONException("文字过长，最多 "+max+" 字"); return text;
    }
    static String cleanTags(String raw) throws JSONException {
        Set<String> tags=new LinkedHashSet<>();
        for(String part:limited(raw,220).split("[，,、;；\\n]")){String tag=limited(part,20);if(!tag.isEmpty())tags.add(tag);}
        if(tags.size()>10)throw new JSONException("最多添加 10 个标签");
        StringBuilder out=new StringBuilder(); for(String tag:tags){if(out.length()>0)out.append("，");out.append(tag);} return out.toString();
    }
}
