package org.cis120.electiongame;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Face-down deal from the torn wrapper to a centered, count-sized row. */
final class PackTableDeal {
    static final double STAGGER = .105;
    static final double FLIGHT = .600;
    final double duration;
    static final double ROW_Y = 483;
    final double width, height;
    private final int count;
    private final double pitch;
    private static final double STACK_X = 720, STACK_Y = 475;
    private static final double STACK_WIDTH = 315, STACK_HEIGHT = 420;
    private static final double EDGE = STACK_WIDTH * .011;

    PackTableDeal(int count) {
        this.count = count;
        double scale = count <= 5 ? 1 : Math.min(.85, 1220.0 / (count * 238.5 - 18));
        width = 220.5 * scale;
        height = 294 * scale;
        pitch = width + (count <= 5 ? 21.5 : 18 * scale);
        duration = (count - 1) * STAGGER + FLIGHT;
    }

    double slotX(int index) {
        return 720 + (index - (count - 1) / 2.0) * pitch;
    }

    void paint(Graphics2D canvas, BufferedImage back, double t) {
        if (t <= 0) {
            PackWrapperMotion.drawStack(canvas, back, STACK_X, STACK_Y, STACK_WIDTH, STACK_HEIGHT, count);
            return;
        }

        // One back leaves the stack on every beat. Preserve the paper-edge offsets
        // when exposing the next card underneath it.
        int dealt = Math.min(count, 1 + (int) (t / STAGGER));
        PackWrapperMotion.drawStack(canvas, back, STACK_X + dealt * EDGE, STACK_Y - dealt * EDGE,
                STACK_WIDTH, STACK_HEIGHT, count - dealt);
        for (int index = dealt - 1; index >= 0; index--) {
            double u = Math.min(1, (t - index * STAGGER) / FLIGHT);
            if (u >= 1) {
                PackWrapperMotion.drawStack(canvas, back, slotX(index), ROW_Y, width, height, 1);
                continue;
            }
            double travel = u * u * (3 - 2 * u);
            double lift = Math.sin(Math.PI * travel);
            double side = count == 1 ? 0 : 2.0 * index / (count - 1) - 1;
            double cx = mix(STACK_X + index * EDGE, slotX(index), travel);
            double cy = mix(STACK_Y - index * EDGE, ROW_Y, travel) - (73 - 20 * Math.abs(side)) * lift;
            // A little wrist-like turn on release; the centre card lifts straight up.
            double angle = side * .19 * lift;
            Graphics2D moving = (Graphics2D) canvas.create();
            moving.rotate(angle, cx, cy);
            PackWrapperMotion.drawStack(moving, back, cx, cy, mix(STACK_WIDTH, width, travel),
                    mix(STACK_HEIGHT, height, travel), 1);
            moving.dispose();
        }
    }

    private static double mix(double start, double end, double progress) {
        return start + (end - start) * progress;
    }
}
