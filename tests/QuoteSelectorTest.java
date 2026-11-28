package cn.dayline.app;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.Random;

/** Standalone assertion test: compile with QuoteSelector.java and run this main. */
public final class QuoteSelectorTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        check(QuoteSelector.dailyIndex("2026-11-26", "a", 0) == -1, "empty daily");
        check(QuoteSelector.dailyIndex("2026-11-26", "a", 1) == 0, "singleton daily");
        check(QuoteSelector.randomIndex(new Random(1), 0, 0) == -1, "empty random");
        check(QuoteSelector.randomIndex(new Random(1), 1, 0) == 0, "singleton random");
        Calendar day = new GregorianCalendar(2024, Calendar.JANUARY, 1);
        int[] sizes = {1, 2, 17, 10000, Integer.MAX_VALUE};
        for (int d = 0; d < 366; d++) {
            String iso = String.format(Locale.ROOT, "%04d-%02d-%02d",
                    day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH));
            for (int size : sizes) {
                for (char category = 'a'; category <= 'l'; category++) {
                    String key = String.valueOf(category);
                    int actual = QuoteSelector.dailyIndex(iso, key, size);
                    check(actual >= 0 && actual < size, "daily bounds");
                    check(actual == QuoteSelector.dailyIndex(iso, key, size), "daily stability");
                }
            }
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        Random random = new Random(73921);
        for (int size = 2; size <= 100; size++) {
            for (int avoid = -1; avoid <= size; avoid++) {
                for (int run = 0; run < 20; run++) {
                    int value = QuoteSelector.randomIndex(random, size, avoid);
                    check(value >= 0 && value < size, "random bounds");
                    if (avoid >= 0 && avoid < size) check(value != avoid, "avoid previous");
                }
            }
        }
        int[] bins = new int[10];
        for (int i = 0; i < 900000; i++) {
            bins[QuoteSelector.randomIndex(random, bins.length, 3)]++;
        }
        check(bins[3] == 0, "excluded bin stays empty");
        for (int bin = 0; bin < bins.length; bin++) {
            if (bin != 3) check(Math.abs(bins[bin] - 100000) < 2000, "sampling distribution");
        }
        Quote quote = new Quote(7, null, null, null, null);
        check(quote.id == 7 && quote.text.equals("") && quote.source.equals("")
                && quote.author.equals("") && quote.category.equals(""), "quote null handling");
        System.out.println("PASS: " + checks + " selection/model checks");
    }
}
