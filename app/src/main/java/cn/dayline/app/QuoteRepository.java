package cn.dayline.app;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/** Read-only corpus access. Construct and query on a worker thread. */
public final class QuoteRepository implements java.io.Closeable {
    private static final String COLUMNS = "id, text, source, author, category";
    private final Map<String, Integer> counts = new HashMap<String, Integer>();
    private final Random random = new Random();
    private final SQLiteDatabase database;
    private boolean closed;

    public QuoteRepository(Context context) throws IOException {
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        int versionCode;
        try {
            versionCode = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            throw new IOException("Could not determine corpus version", e);
        }
        File directory = new File(app.getFilesDir(), "quote-corpus");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create corpus directory");
        }
        File destination = new File(directory, "quotes-v" + versionCode + ".db");
        // Serialize first-use copies from multiple activity instances.
        synchronized (QuoteRepository.class) {
            SQLiteDatabase opened = null;
            if (destination.isFile()) {
                try {
                    opened = openAndValidate(destination);
                } catch (IOException ignored) {
                    // Repair an incomplete/corrupt previous copy from the packaged asset.
                }
            }
            if (opened == null) {
                copyAtomically(app, destination);
                opened = openAndValidate(destination);
            }
            database = opened;
        }
    }

    public synchronized int count(String category) {
        ensureOpen();
        String key = normalizeCategory(category);
        Integer cached = counts.get(key);
        if (cached != null) return cached;
        String sql = "SELECT COUNT(*) FROM quotes" + (key.isEmpty() ? "" : " WHERE category = ?");
        Cursor cursor = database.rawQuery(sql, key.isEmpty() ? null : new String[] {key});
        try {
            int result = cursor.moveToFirst() ? cursor.getInt(0) : 0;
            counts.put(key, result);
            return result;
        } finally {
            cursor.close();
        }
    }

    public synchronized Quote daily(String category) {
        String key = normalizeCategory(category);
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date());
        int index = QuoteSelector.dailyIndex(date, key, count(key));
        return quoteAt(key, index);
    }

    public synchronized Quote random(String category, int avoidId) {
        String key = normalizeCategory(category);
        int size = count(key);
        int avoidIndex = -1;
        if (size > 1 && avoidId > 0) {
            Quote previous = byId(avoidId);
            if (previous != null && (key.isEmpty() || key.equals(previous.category))) {
                String sql = "SELECT COUNT(*) FROM quotes WHERE id < ?"
                        + (key.isEmpty() ? "" : " AND category = ?");
                String[] args = key.isEmpty() ? new String[] {String.valueOf(avoidId)}
                        : new String[] {String.valueOf(avoidId), key};
                Cursor cursor = database.rawQuery(sql, args);
                try {
                    if (cursor.moveToFirst()) avoidIndex = cursor.getInt(0);
                } finally {
                    cursor.close();
                }
            }
        }
        return quoteAt(key, QuoteSelector.randomIndex(random, size, avoidIndex));
    }

    public synchronized Quote byId(int id) {
        ensureOpen();
        if (id <= 0) return null;
        Cursor cursor = database.rawQuery("SELECT " + COLUMNS + " FROM quotes WHERE id = ?",
                new String[] {String.valueOf(id)});
        try {
            return cursor.moveToFirst() ? readQuote(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    /** Literal substring search: user % and _ are not SQL wildcards. */
    public synchronized List<Quote> search(String query, String category, int limit) {
        ensureOpen();
        String key=normalizeCategory(category);
        String escaped=query.trim().replace("\\","\\\\").replace("%","\\%").replace("_","\\_");
        String like="%"+escaped+"%";
        String sql="SELECT "+COLUMNS+" FROM quotes WHERE (text LIKE ? ESCAPE '\\' OR author LIKE ? ESCAPE '\\' OR source LIKE ? ESCAPE '\\')"+(key.isEmpty()?"":" AND category = ?")+" ORDER BY id LIMIT ?";
        String[] args=key.isEmpty()?new String[]{like,like,like,String.valueOf(Math.max(1,Math.min(1000,limit)))}:new String[]{like,like,like,key,String.valueOf(Math.max(1,Math.min(1000,limit)))};
        Cursor cursor=database.rawQuery(sql,args);List<Quote> result=new ArrayList<>();
        try{while(cursor.moveToNext())result.add(readQuote(cursor));}finally{cursor.close();}return result;
    }

    /** Missing IDs (for example after a corpus update) and invalid IDs are ignored. */
    public synchronized List<Quote> favorites(Set<String> ids) {
        ensureOpen();
        List<Quote> result = new ArrayList<Quote>();
        if (ids == null || ids.isEmpty()) return result;
        TreeSet<Integer> cleanIds = new TreeSet<Integer>();
        for (String value : ids) {
            try {
                int id = Integer.parseInt(value);
                if (id > 0) cleanIds.add(id);
            } catch (NumberFormatException ignored) {
                // Preferences are treated as untrusted local input.
            }
        }
        List<Integer> ordered = new ArrayList<Integer>(cleanIds);
        // Stay below SQLite's bind-variable limit on older Android versions.
        for (int start = 0; start < ordered.size(); start += 500) {
            int end = Math.min(start + 500, ordered.size());
            StringBuilder sql = new StringBuilder("SELECT " + COLUMNS + " FROM quotes WHERE id IN (");
            String[] args = new String[end - start];
            for (int i = start; i < end; i++) {
                if (i > start) sql.append(',');
                sql.append('?');
                args[i - start] = String.valueOf(ordered.get(i));
            }
            sql.append(')');
            Cursor cursor = database.rawQuery(sql.toString(), args);
            try {
                while (cursor.moveToNext()) result.add(readQuote(cursor));
            } finally {
                cursor.close();
            }
        }
        Collections.sort(result, new Comparator<Quote>() {
            @Override public int compare(Quote a, Quote b) {
                return a.id == b.id ? 0 : (a.id > b.id ? -1 : 1);
            }
        });
        return result;
    }

    @Override public synchronized void close() {
        if (!closed) {
            closed = true;
            database.close();
        }
    }

    private Quote quoteAt(String category, int offset) {
        ensureOpen();
        if (offset < 0) return null;
        String sql = "SELECT " + COLUMNS + " FROM quotes"
                + (category.isEmpty() ? "" : " WHERE category = ?")
                + " ORDER BY id LIMIT 1 OFFSET ?";
        String[] args = category.isEmpty() ? new String[] {String.valueOf(offset)}
                : new String[] {category, String.valueOf(offset)};
        Cursor cursor = database.rawQuery(sql, args);
        try {
            return cursor.moveToFirst() ? readQuote(cursor) : null;
        } finally {
            cursor.close();
        }
    }

    private static Quote readQuote(Cursor cursor) {
        return new Quote(cursor.getInt(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4));
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isEmpty() || "all".equals(category)) return "";
        if (category.length() != 1 || category.charAt(0) < 'a' || category.charAt(0) > 'l') {
            throw new IllegalArgumentException("Unknown quote category: " + category);
        }
        return category;
    }

    private void ensureOpen() {
        if (closed) throw new IllegalStateException("Quote repository is closed");
    }

    private static SQLiteDatabase openAndValidate(File file) throws IOException {
        SQLiteDatabase opened = null;
        try {
            opened = SQLiteDatabase.openDatabase(file.getAbsolutePath(), null,
                    SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            Cursor quickCheck = opened.rawQuery("PRAGMA quick_check(1)", null);
            try {
                if (!quickCheck.moveToFirst() || !"ok".equals(quickCheck.getString(0))) {
                    throw new IOException("Quote corpus integrity check failed");
                }
            } finally {
                quickCheck.close();
            }
            Cursor schema = opened.rawQuery("SELECT " + COLUMNS + " FROM quotes LIMIT 1", null);
            try {
                if (!schema.moveToFirst()) throw new IOException("Quote corpus is empty");
            } finally {
                schema.close();
            }
            return opened;
        } catch (RuntimeException e) {
            if (opened != null) opened.close();
            throw new IOException("Could not read quote corpus", e);
        } catch (IOException e) {
            if (opened != null) opened.close();
            throw e;
        }
    }

    private static void copyAtomically(Context context, File destination) throws IOException {
        File temp = new File(destination.getParentFile(), "corpus-" + UUID.randomUUID() + ".tmp");
        boolean published = false;
        try {
            InputStream input = context.getAssets().open("quotes.db", AssetManager.ACCESS_STREAMING);
            try {
                FileOutputStream output = new FileOutputStream(temp);
                try {
                    byte[] buffer = new byte[65536];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                    }
                    output.flush();
                    output.getFD().sync();
                } finally {
                    output.close();
                }
            } finally {
                input.close();
            }
            SQLiteDatabase checked = openAndValidate(temp);
            checked.close();
            // Both files live in the same private directory, so Android renames atomically.
            if (!temp.renameTo(destination)) throw new IOException("Could not publish quote corpus");
            published = true;
        } finally {
            if (!published && temp.exists()) temp.delete();
        }
    }
}
