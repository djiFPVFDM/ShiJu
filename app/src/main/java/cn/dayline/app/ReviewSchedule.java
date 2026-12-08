package cn.dayline.app;

/** Small, deterministic review schedule shared by the UI and backup validation. */
final class ReviewSchedule {
    private static final int[] DAYS={1,3,7,14,30};
    static int stage(int previous, boolean remembered) { return remembered ? Math.min(5,Math.max(0,previous)+1) : 0; }
    static long due(long now,int stage) { return stage<=0?now:now+DAYS[Math.min(stage,5)-1]*86400000L; }
}
