package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.TapHolds;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class TapHoldRun {
    private static final long NONE = Long.MIN_VALUE;
    private static final long[] since = new long[TapHolds.SLOTS + 1];
    private static final boolean[] holding = new boolean[TapHolds.SLOTS + 1];
    static int lastFired = -1;

    static {
        java.util.Arrays.fill(since, NONE);
    }

    private TapHoldRun() {
    }

    public static void tick(boolean screenOpen) {
        State state = State.I;
        if (!state.loaded || ControlFreak.TAP_HOLD[0] == null) {
            return;
        }
        boolean blocked = screenOpen || Minecraft.getInstance().player == null;
        long now = System.nanoTime() / 1_000_000L;
        for (int slot = 1; slot <= TapHolds.SLOTS; slot++) {
            KeyMapping m = ControlFreak.TAP_HOLD[slot - 1];
            boolean pressed = false;
            while (m.consumeClick()) {
                pressed = true;
            }
            TapHolds.Key k = state.tapHolds.find(slot);
            boolean down = m.isDown();
            if (k == null || blocked) {
                since[slot] = NONE;
                holding[slot] = down && holding[slot];
                continue;
            }
            if (holding[slot]) {
                // Fire once per press: while the key stays down after a hold, ignore the
                // clicks that OS key-repeat adds, so the hold never starts over.
                if (down) {
                    continue;
                }
                holding[slot] = false;
                if (!pressed) {
                    continue;
                }
            }
            if (since[slot] == NONE) {
                if (!pressed && !down) {
                    continue;
                }
                since[slot] = now;
            }
            switch (TapHolds.decide(since[slot], now, down, k.holdMs(state.holdMs))) {
                case WAIT -> {
                }
                case TAP -> {
                    since[slot] = NONE;
                    fire(k, slot, false, null);
                }
                case HOLD -> {
                    since[slot] = NONE;
                    holding[slot] = down;
                    fire(k, slot, true, down ? m : null);
                }
            }
        }
    }

    private static void fire(TapHolds.Key k, int slot, boolean hold, KeyMapping heldBy) {
        lastFired = slot * 2 + (hold ? 1 : 0);
        WheelRun.pressOnce(k.side(hold), heldBy);
    }

    static boolean waiting(int slot) {
        return since[slot] != NONE;
    }

    static double ringProgress() {
        long now = System.nanoTime() / 1_000_000L;
        State state = State.I;
        double progress = 0;
        for (int slot = 1; slot <= TapHolds.SLOTS; slot++) {
            if (since[slot] != NONE) {
                TapHolds.Key key = state.tapHolds.find(slot);
                if (key != null) {
                    progress = Math.max(progress, Math.min(1.0, (double) (now - since[slot]) / key.holdMs(state.holdMs)));
                }
            }
        }
        return progress;
    }

    public static void reset() {
        java.util.Arrays.fill(since, NONE);
        java.util.Arrays.fill(holding, false);
        lastFired = -1;
    }
}
