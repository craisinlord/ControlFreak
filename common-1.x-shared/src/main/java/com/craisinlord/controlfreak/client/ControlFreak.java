package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Profiles;
import java.io.File;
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
        String dir = System.getProperty("control_freak.smoke", "");
        if (!dir.isEmpty()) {
            smoke = newSmoke(new File(dir));
        }
    }

    public static Loader loader() {
        return Keys.loader;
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
        for (Profiles.Profile p : state.profiles.list) {
            Combo hk = p.hotkey;
            if (!hk.isNone() && hk.type() == pressed.type() && hk.code() == pressed.code() && (hk.mod() == Combo.NO_MOD || hk.mod() == Keys.modFromBits(mods))) {
                state.switchProfile(p.name, true);
                return;
            }
        }
    }
}
