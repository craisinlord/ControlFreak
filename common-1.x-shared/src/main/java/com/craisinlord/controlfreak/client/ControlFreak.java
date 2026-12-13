package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Profiles;
import com.craisinlord.controlfreak.core.TapHolds;
import com.craisinlord.controlfreak.core.Wheels;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ControlFreak {
    public static final Logger LOG = LoggerFactory.getLogger("control_freak");
    public static final String CATEGORY = "key.categories.control_freak";
    public static KeyMapping OPEN;
    public static KeyMapping CYCLE;
    public static final KeyMapping[] WHEEL_OPEN = new KeyMapping[Wheels.SLOTS];
    public static final KeyMapping[] WHEEL_FIRE = new KeyMapping[Wheels.SLOTS];
    public static final KeyMapping[] TAP_HOLD = new KeyMapping[TapHolds.SLOTS];
    private static Runnable smoke;

    private ControlFreak() {
    }

    // the dev test run is not part of the repo or release jars, so it is only found by name
    private static Runnable newSmoke(File dir) {
        try {
            var c = Class.forName("com.craisinlord.controlfreak.client.Smoke").getDeclaredConstructor(File.class);
            c.setAccessible(true);
            return (Runnable) c.newInstance(dir);
        } catch (ReflectiveOperationException e) {
            LOG.warn("control_freak.smoke is set but this jar has no smoke test");
            return null;
        }
    }

    public static void init(Loader loader) {
        Keys.loader = loader;
        OPEN = loader.newKey("key.control_freak.open", CATEGORY);
        CYCLE = loader.newKey("key.control_freak.cycle", CATEGORY);
        for (int i = 0; i < WHEEL_OPEN.length; i++) {
            WHEEL_OPEN[i] = loader.newKey(Wheels.openId(i + 1), CATEGORY);
            WHEEL_FIRE[i] = loader.newKey(Wheels.fireId(i + 1), CATEGORY);
        }
        for (int i = 0; i < TAP_HOLD.length; i++) {
            TAP_HOLD[i] = loader.newKey(TapHolds.id(i + 1), CATEGORY);
        }
        String dir = System.getProperty("control_freak.smoke", "");
        if (!dir.isEmpty()) {
            smoke = newSmoke(new File(dir));
        }
    }

    public static Loader loader() {
        return Keys.loader;
    }

    public static List<KeyMapping> keys() {
        List<KeyMapping> keys = new ArrayList<>(List.of(OPEN, CYCLE));
        for (int i = 0; i < WHEEL_OPEN.length; i++) {
            keys.add(WHEEL_OPEN[i]);
            keys.add(WHEEL_FIRE[i]);
        }
        keys.addAll(List.of(TAP_HOLD));
        return keys;
    }

    public static void preTick() {
        WheelRun.preTick();
    }

    public static Screen opening(Screen screen) {
        if (Mc.keyBinds(screen) && !State.I.handBack) {
            return new ControlFreakScreen(Mc.parent(screen));
        }
        return screen;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        State state = State.I;
        if (!state.loaded) {
            // wait till options + every mod's keys exist
            if (mc.options == null || mc.getOverlay() != null || (mc.screen == null && mc.level == null)) {
                return;
            }
            state.load();
        }
        state.tick();
        while (OPEN.consumeClick()) {
            mc.setScreen(new ControlFreakScreen(mc.screen));
        }
        while (CYCLE.consumeClick()) {
            state.switchProfile(state.profiles.next(), true);
        }
        WheelRun.tick(mc.screen != null);
        TapHoldRun.tick(mc.screen != null);
        BehaviourRun.tick(mc.screen != null);
        if (smoke != null) {
            smoke.run();
        }
    }

    public static void input(Combo pressed, int mods) {
        Minecraft mc = Minecraft.getInstance();
        State state = State.I;
        if (!state.loaded || mc.screen != null || mc.level == null) {
            return;
        }
        BehaviourRun.input(pressed, mods);
        for (Profiles.Profile p : state.profiles.list) {
            Combo hk = p.hotkey;
            if (!hk.isNone() && hk.type() == pressed.type() && hk.code() == pressed.code() && (hk.mod() == Combo.NO_MOD || hk.mod() == Keys.modFromBits(mods))) {
                state.switchProfile(p.name, true);
                return;
            }
        }
    }

    public static void release(Combo released) {
        BehaviourRun.release(released);
    }
}
