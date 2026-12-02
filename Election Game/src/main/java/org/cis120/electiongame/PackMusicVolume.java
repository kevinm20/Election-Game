package org.cis120.electiongame;

/** A music-only gain envelope shared by successive songs and pack screens. */
final class PackMusicVolume {
    private static final double PACK_GAIN = 0.16;
    private static final long FADE_DOWN = 550_000_000L;
    private static final long FADE_UP = 800_000_000L;
    private static final long REVEAL_HOLD = 1_000_000_000L;

    private int openPacks;
    private long downAt = System.nanoTime(), upAt = downAt;
    private double downFrom = 1, upFrom = 1;

    synchronized void enterPack() {
        if (openPacks == 0) {
            long now = System.nanoTime();
            downFrom = gainAt(now);
            downAt = now;
        }
        openPacks++;
    }

    synchronized void leavePack(boolean lastCardRevealed) {
        if (openPacks == 0 || --openPacks != 0) return;
        upAt = System.nanoTime() + (lastCardRevealed ? REVEAL_HOLD : 0);
        upFrom = fade(downFrom, PACK_GAIN, upAt - downAt, FADE_DOWN);
    }

    synchronized double gain() {
        return gainAt(System.nanoTime());
    }

    private double gainAt(long now) {
        if (openPacks == 0 && now >= upAt) return fade(upFrom, 1, now - upAt, FADE_UP);
        return fade(downFrom, PACK_GAIN, now - downAt, FADE_DOWN);
    }

    private static double fade(double from, double to, long elapsed, long duration) {
        if (elapsed >= duration) return to;
        double t = Math.max(0L, elapsed) / (double) duration;
        return from + (to - from) * t;
    }
}
