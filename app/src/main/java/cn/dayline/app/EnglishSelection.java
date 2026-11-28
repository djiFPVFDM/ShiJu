package cn.dayline.app;

import java.util.Random;

/** Small, Android-independent rules used by the English screen. */
public final class EnglishSelection {
    private EnglishSelection() {}
    public static int dailyIndex(String localDate, String filters, int count) {
        if (count <= 0) return -1;
        if (localDate == null || filters == null) throw new IllegalArgumentException("Date and filters are required");
        String key = localDate + "|english-v1|" + filters;
        long hash = 0xcbf29ce484222325L;
        for (int i = 0; i < key.length(); i++) { hash ^= key.charAt(i); hash *= 0x100000001b3L; }
        hash ^= hash >>> 33; hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33; hash *= 0xc4ceb9fe1a85ec53L;
        hash ^= hash >>> 33;
        return (int)((hash & Long.MAX_VALUE) % count);
    }
    public static int randomIndex(Random random, int count, int avoidIndex) {
        if (count <= 0) return -1;
        if (random == null) throw new IllegalArgumentException("Random is required");
        if (count == 1) return 0;
        if (avoidIndex < 0 || avoidIndex >= count) return random.nextInt(count);
        int value = random.nextInt(count - 1);
        return value >= avoidIndex ? value + 1 : value;
    }
    public static boolean matches(String actual, String selected) {
        return "all".equals(selected) || actual.equals(selected);
    }
    public static boolean validAnswer(int selected, int correct, int optionCount) {
        return selected >= 0 && selected < optionCount && correct >= 0 && correct < optionCount;
    }
    public static boolean isCorrect(int selected, int correct, int optionCount) {
        if (!validAnswer(selected, correct, optionCount)) throw new IllegalArgumentException("Invalid answer index");
        return selected == correct;
    }
}
