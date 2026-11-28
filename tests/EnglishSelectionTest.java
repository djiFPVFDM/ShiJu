package cn.dayline.app;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.Random;

/** Standalone behavioral tests; no Android, JUnit, or network dependency. */
public final class EnglishSelectionTest {
    private static int checks;
    private static final String[] ORDERS = {"all", "normal", "question", "inversion"};
    private static final String[] TENSES = {"all", "present_simple", "present_continuous",
            "present_perfect", "past_simple", "past_continuous", "past_perfect",
            "future_simple", "future_perfect"};
    private static final String[] CLAUSES = {"all", "none", "relative", "object",
            "adverbial", "subject", "predicative"};

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expectIllegal(Runnable action, String message) {
        try { action.run(); } catch (IllegalArgumentException expected) {
            checks++; return;
        }
        throw new AssertionError(message);
    }

    private static void filterCombinations() {
        // Seven deliberately different fixtures. The independent bit sets below
        // define which fixture belongs to each label, including empty labels.
        String[][] rows = {
                {"normal", "present_simple", "none"},
                {"question", "present_simple", "object"},
                {"inversion", "past_perfect", "adverbial"},
                {"normal", "future_perfect", "subject"},
                {"normal", "past_simple", "predicative"},
                {"question", "present_continuous", "relative"},
                {"normal", "present_perfect", "relative"}
        };
        int[] orderBits = {127, 89, 34, 4};
        int[] tenseBits = {127, 3, 32, 64, 16, 0, 4, 0, 8};
        int[] clauseBits = {127, 1, 96, 2, 4, 8, 16};
        int combinations = 0;
        for (int o = 0; o < ORDERS.length; o++)
            for (int t = 0; t < TENSES.length; t++)
                for (int c = 0; c < CLAUSES.length; c++) {
                    int actual = 0;
                    for (int i = 0; i < rows.length; i++) {
                        if (EnglishSelection.matches(rows[i][0], ORDERS[o])
                                && EnglishSelection.matches(rows[i][1], TENSES[t])
                                && EnglishSelection.matches(rows[i][2], CLAUSES[c])) actual |= 1 << i;
                    }
                    check(actual == (orderBits[o] & tenseBits[t] & clauseBits[c]),
                            "three filters must intersect: " + o + ":" + t + ":" + c);
                    combinations++;
                }
        check(combinations == 252, "all filter combinations covered");
        check(!EnglishSelection.matches("normal", "unknown"), "unknown filter does not match");
    }

    private static void dailyChoices() {
        check(EnglishSelection.dailyIndex("2026-11-27", "all_all_all", 0) == -1, "empty daily pool");
        check(EnglishSelection.dailyIndex("2026-11-27", "all_all_all", -1) == -1, "negative daily size");
        expectIllegal(() -> EnglishSelection.dailyIndex(null, "all", 2), "missing date rejected");
        expectIllegal(() -> EnglishSelection.dailyIndex("2026-11-27", null, 2), "missing filters rejected");
        Calendar day = new GregorianCalendar(2024, Calendar.JANUARY, 1);
        int[] sizes = {1, 2, 17, 96, Integer.MAX_VALUE};
        for (int d = 0; d < 366; d++) {
            String date = String.format(Locale.ROOT, "%04d-%02d-%02d",
                    day.get(Calendar.YEAR), day.get(Calendar.MONTH) + 1, day.get(Calendar.DAY_OF_MONTH));
            for (String order : ORDERS) for (String tense : TENSES) for (String clause : CLAUSES) {
                String filters = order + "_" + tense + "_" + clause;
                for (int size : sizes) {
                    int selected = EnglishSelection.dailyIndex(date, filters, size);
                    check(selected >= 0 && selected < size, "daily choice in range");
                    check(selected == EnglishSelection.dailyIndex(date, filters, size), "same day and filters stable");
                }
            }
            int reading = EnglishSelection.dailyIndex(date, "reading", 24);
            check(reading >= 0 && reading < 24, "reading pool bounds");
            check(reading == EnglishSelection.dailyIndex(date, "reading", 24), "reading choice stable");
            day.add(Calendar.DAY_OF_MONTH, 1);
        }
        int seed = EnglishSelection.dailyIndex("2026-11-27", "all_all_all", Integer.MAX_VALUE);
        check(seed != EnglishSelection.dailyIndex("2026-11-28", "all_all_all", Integer.MAX_VALUE), "date contributes to recommendation");
        check(seed != EnglishSelection.dailyIndex("2026-11-27", "question_all_all", Integer.MAX_VALUE), "filters contribute to recommendation");
    }

    private static void refreshChoices() {
        Random random = new Random(782321L);
        check(EnglishSelection.randomIndex(random, 0, 0) == -1, "empty refresh pool");
        check(EnglishSelection.randomIndex(random, -1, 0) == -1, "negative refresh size");
        check(EnglishSelection.randomIndex(random, 1, 0) == 0, "singleton refresh can repeat");
        expectIllegal(() -> EnglishSelection.randomIndex(null, 2, -1), "missing random rejected");
        for (int size = 2; size <= 100; size++) {
            for (int avoid = -1; avoid <= size; avoid++) {
                for (int repeat = 0; repeat < 20; repeat++) {
                    int choice = EnglishSelection.randomIndex(random, size, avoid);
                    check(choice >= 0 && choice < size, "refresh in range");
                    if (avoid >= 0 && avoid < size) check(choice != avoid, "refresh excludes previous choice");
                }
            }
        }
        check(EnglishSelection.randomIndex(random, 2, 0) == 1, "two-item refresh from first");
        check(EnglishSelection.randomIndex(random, 2, 1) == 0, "two-item refresh from last");
        for (int i = 0; i < 100; i++) {
            int choice = EnglishSelection.randomIndex(random, Integer.MAX_VALUE, Integer.MAX_VALUE - 1);
            check(choice >= 0 && choice < Integer.MAX_VALUE - 1, "large refresh pool bounds");
        }
        int[] bins = new int[8];
        for (int i = 0; i < 140000; i++) bins[EnglishSelection.randomIndex(random, bins.length, 3)]++;
        check(bins[3] == 0, "excluded slot receives no samples");
        for (int i = 0; i < bins.length; i++) if (i != 3) {
            check(Math.abs(bins[i] - 20000) < 1000, "refresh retains every other option without bias");
        }
    }

    private static void answerValidation() {
        int[] counts = {-1, 0, 1, 4, 12};
        int[] indices = {Integer.MIN_VALUE, -1, 0, 1, 2, 3, 4, 11, 12, Integer.MAX_VALUE};
        for (int count : counts) for (int selected : indices) for (int correct : indices) {
            boolean expected = count > 0 && selected >= 0 && selected < count && correct >= 0 && correct < count;
            check(EnglishSelection.validAnswer(selected, correct, count) == expected, "answer validation boundaries");
            if (expected) {
                check(EnglishSelection.isCorrect(selected, correct, count) == (selected == correct), "answer equality only after validation");
            } else {
                final int s = selected, c = correct, n = count;
                expectIllegal(() -> EnglishSelection.isCorrect(s, c, n), "invalid answers cannot be scored");
            }
        }
    }

    public static void main(String[] args) {
        filterCombinations(); dailyChoices(); refreshChoices(); answerValidation();
        System.out.println("PASS: " + checks + " English selection/filter/answer checks");
    }
}
