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
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ControlFreak {
    public static final Logger LOG = LoggerFactory.getLogger("control_freak");
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath("control_freak", "main"));
    public static KeyMapping OPEN;
    public static KeyMapping CYCLE;
    public static final KeyMapping[] TAP_HOLD = new KeyMapping[TapHolds.SLOTS];
    public static final KeyMapping[] WHEEL_OPEN = new KeyMapping[Wheels.SLOTS];
    public static final KeyMapping[] WHEEL_FIRE = new KeyMapping[Wheels.SLOTS];
    private static String smokeDir = "";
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
        for (int i = 0; i < TAP_HOLD.length; i++) {
            TAP_HOLD[i] = loader.newKey(TapHolds.PREFIX + (i + 1), CATEGORY);
        }
        for (int i = 0; i < WHEEL_OPEN.length; i++) {
            WHEEL_OPEN[i] = loader.newKey(Wheels.openId(i + 1), CATEGORY);
            WHEEL_FIRE[i] = loader.newKey(Wheels.fireId(i + 1), CATEGORY);
        }
        // Minecraft doesnt exist yet on 26.x, smoke starts on the first tick
        smokeDir = System.getProperty("control_freak.smoke", "");
        if (!smokeDir.isEmpty()) {
            System.setProperty("control_freak.home", new File(smokeDir, "personal-home").getAbsolutePath());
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
        if (screen instanceof KeyBindsScreen && !State.I.handBack) {
            return new ControlFreakScreen(((OptionsSubScreen) screen).lastScreen);
        }
        return screen;
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        State state = State.I;
        if (!state.loaded) {
            // wait till options + every mod's keys exist and the first resource load is done:
            // the first tick can come before the loading overlay, and lang files are read on load
            if (mc.options == null || Mc.loading() || (Mc.screen() == null && mc.level == null)) {
                return;
            }
            state.load();
        }
        state.tick();
        boolean screenOpen = Mc.screen() != null;
        BehaviourRun.tick(screenOpen);
        TapHoldRun.tick(screenOpen);
        WheelRun.tick(screenOpen);
        while (OPEN.consumeClick()) {
            Mc.setScreen(new ControlFreakScreen(Mc.screen()));
        }
        while (CYCLE.consumeClick()) {
            state.switchProfile(state.profiles.next(), true);
        }
        if (!smokeDir.isEmpty()) {
            if (smoke == null) {
                smoke = newSmoke(new File(smokeDir));
                if (smoke == null) {
                    smokeDir = "";
                    return;
                }
            }
            smoke.run();
        }
    }

    public static void release(Combo released) {
        BehaviourRun.release(released);
    }

    public static void input(Combo pressed, int mods) {
        BehaviourRun.input(pressed, mods);
        Minecraft mc = Minecraft.getInstance();
        State state = State.I;
        if (!state.loaded || Mc.screen() != null || mc.level == null) {
            return;
        }
        for (Profiles.Profile p : state.profiles.list) {
            Combo hk = p.hotkey;
            if (!hk.isNone() && hk.type() == pressed.type() && hk.code() == pressed.code() && (hk.mod() == Combo.NO_MOD || hk.mod() == Keys.modFromBits(mods))) {
                state.switchProfile(p.name, true);
                return;
            }
        }
    }
}
