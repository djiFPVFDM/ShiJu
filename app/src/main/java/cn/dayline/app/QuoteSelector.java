package cn.dayline.app;

import java.util.Random;

/** Platform-independent selection rules. The repository supplies the local date. */
public final class QuoteSelector {
    private QuoteSelector() {}

    /** Returns -1 for an empty collection; otherwise the same date/category is stable. */
    public static int dailyIndex(String localDate, String category, int count) {
        if (count <= 0) return -1;
        if (localDate == null) throw new IllegalArgumentException("localDate is required");
        String key = localDate + "|" + (category == null ? "all" : category);
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < key.length(); i++) {
            hash ^= key.charAt(i);
            hash *= 0x100000001b3L;
        }
        // Final mixing avoids adjacent dates clustering in small collections.
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        return (int) ((hash & Long.MAX_VALUE) % count);
    }

    /** Uniformly samples allowed indices, excluding avoidIndex when possible. */
    public static int randomIndex(Random random, int count, int avoidIndex) {
        if (count <= 0) return -1;
        if (random == null) throw new IllegalArgumentException("random is required");
        if (count == 1) return 0;
        if (avoidIndex < 0 || avoidIndex >= count) return random.nextInt(count);
        int selected = random.nextInt(count - 1);
        return selected >= avoidIndex ? selected + 1 : selected;
    }
}
