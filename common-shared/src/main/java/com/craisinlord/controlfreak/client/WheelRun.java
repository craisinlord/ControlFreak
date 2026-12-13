package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Combo;
import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Wheels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;

public final class WheelRun {
    static final int TAP_TICKS = 3;
    static final int FLASH_TICKS = 30;

    record Pending(KeyMapping key, int ticks) {
    }

    record Held(KeyMapping key, KeyMapping fireKey, boolean releaseClick) {
    }

    static Wheels.Wheel open;
    static int page;
    static double cx;
    static double cy;
    static int hovered = -1;
    static String flash = "";
    static int flashTicks;
    static final Map<Integer, Wheels.Notch> primed = new HashMap<>();
    private static final Map<Integer, Integer> lastPage = new HashMap<>();
    private static final List<Pending> pending = new ArrayList<>();
    private static final List<Held> held = new ArrayList<>();
    private static float lockYaw;
    private static float lockPitch;
    private static double lastX = Double.NaN;
    private static double lastY;

    private WheelRun() {
    }

    public static boolean isOpen() {
        return open != null;
    }

    static double radius() {
        return Math.max(40, Minecraft.getInstance().getWindow().getScreenHeight() * 0.12);
    }

    static List<Wheels.Notch> notches() {
        return open == null ? List.of() : open.page(page);
    }

    public static void tick(boolean screenOpen) {
        State state = State.I;
        Minecraft mc = Minecraft.getInstance();
        releaseTaps();
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (!state.loaded) {
            return;
        }
        boolean blocked = screenOpen || mc.player == null;
        if (blocked && open != null) {
            close();
        }
        for (Wheels.Wheel w : state.wheels.list) {
            KeyMapping openKey = ControlFreak.WHEEL_OPEN[w.slot - 1];
            while (openKey.consumeClick()) {
                if (blocked) {
                    continue;
                }
                if (open == null) {
                    show(w, mc.player);
                } else if (open == w && w.pick == Wheels.Pick.CLICK) {
                    close();
                }
            }
            if (open == w && w.pick == Wheels.Pick.HOLD && !openKey.isDown()) {
                choose(hovered);
            }
            KeyMapping fireKey = ControlFreak.WHEEL_FIRE[w.slot - 1];
            while (fireKey.consumeClick()) {
                Wheels.Notch n = primed.get(w.slot);
                if (!blocked && w.fire == Wheels.Fire.PRIME && n != null) {
                    press(n, fireKey);
                }
            }
        }
        primed.keySet().removeIf(slot -> {
            Wheels.Wheel w = state.wheels.find(slot);
            return w == null || w.fire != Wheels.Fire.PRIME;
        });
    }

    public static void preTick() {
        Minecraft mc = Minecraft.getInstance();
        if (open == null || mc.options == null) {
            return;
        }
        KeyMapping[] slots = mc.options.keyHotbarSlots;
        for (int i = 0; i < slots.length; i++) {
            boolean hit = false;
            while (slots[i].consumeClick()) {
                hit = true;
            }
            if (hit && open != null) {
                choose(i);
            }
        }
    }

    private static void releaseTaps() {
        for (Iterator<Pending> it = pending.iterator(); it.hasNext();) {
            Pending p = it.next();
            if (p.ticks() <= 1) {
                p.key().setDown(false);
                it.remove();
            }
        }
        pending.replaceAll(p -> new Pending(p.key(), p.ticks() - 1));
        for (Iterator<Held> it = held.iterator(); it.hasNext();) {
            Held h = it.next();
            if (!h.fireKey().isDown()) {
                h.key().setDown(false);
                if (h.releaseClick()) {
                    h.key().clickCount++;
                }
                it.remove();
            }
        }
    }

    static void show(Wheels.Wheel w, LocalPlayer player) {
        open = w;
        page = Math.min(lastPage.getOrDefault(w.slot, 0), w.pages.size() - 1);
        cx = 0;
        cy = 0;
        hovered = -1;
        lastX = Double.NaN;
        if (player != null) {
            lockYaw = player.getYRot();
            lockPitch = player.getXRot();
        }
    }

    static void close() {
        if (open != null) {
            lastPage.put(open.slot, page);
        }
        open = null;
        hovered = -1;
    }

    static void choose(int i) {
        Wheels.Wheel w = open;
        List<Wheels.Notch> notches = notches();
        close();
        if (w == null || i < 0 || i >= notches.size()) {
            return;
        }
        Wheels.Notch n = notches.get(i);
        if (n.isEmpty()) {
            return;
        }
        if (w.fire == Wheels.Fire.PRIME) {
            primed.put(w.slot, n);
            flash(I18n.get("control_freak.wheel.primed", label(n, i)));
        } else {
            press(n, null);
            flash(label(n, i));
        }
    }

    static String label(Wheels.Notch n, int i) {
        if (!n.name.isBlank()) {
            return n.name;
        }
        if (!n.binds.isEmpty()) {
            var b = State.I.bind(n.binds.get(0));
            return b != null ? b.name : n.binds.get(0);
        }
        return String.valueOf(i + 1);
    }

    private static void flash(String text) {
        flash = text;
        flashTicks = FLASH_TICKS;
    }

    static int press(Wheels.Notch n, KeyMapping fireKey) {
        return press(n.binds, fireKey);
    }

    static int press(List<String> ids, KeyMapping fireKey) {
        return press(ids, fireKey, false);
    }

    // Tap/hold actions: each bind gets one short press, even while the trigger is still held.
    // Only Press-and-release binds stay down until the trigger is let go, since they need the release.
    static int pressOnce(List<String> ids, KeyMapping fireKey) {
        return press(ids, fireKey, true);
    }

    private static int press(List<String> ids, KeyMapping fireKey, boolean once) {
        int done = 0;
        for (String id : ids) {
            KeyMapping k = State.I.mapping(id);
            if (k == null) {
                continue;
            }
            Bind bind = State.I.bind(id);
            if (bind != null && bind.behaviour == Bind.Behaviour.TOGGLE) {
                boolean on = BehaviourRun.toggle(id);
                k.setDown(on);
                done++;
                continue;
            }
            k.clickCount++;
            k.setDown(true);
            boolean pressRelease = bind != null && bind.behaviour == Bind.Behaviour.PRESS_RELEASE;
            if (fireKey != null && (!once || pressRelease)) {
                held.add(new Held(k, fireKey, pressRelease));
            } else {
                pending.add(new Pending(k, TAP_TICKS));
            }
            done++;
        }
        return done;
    }

    public static boolean mouse(double dx, double dy) {
        if (open == null) {
            return false;
        }
        cx += dx;
        cy += dy;
        double r = radius();
        double len = Math.sqrt(cx * cx + cy * cy);
        if (len > r) {
            cx *= r / len;
            cy *= r / len;
        }
        hovered = Wheels.pick(cx, cy, notches().size(), r * 0.3);
        return true;
    }

    public static void takeMouse() {
        if (open == null) {
            return;
        }
        MouseHandler m = Minecraft.getInstance().mouseHandler;
        mouse(m.accumulatedDX, m.accumulatedDY);
        m.accumulatedDX = 0;
        m.accumulatedDY = 0;
    }

    public static void lockView() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (open == null || p == null) {
            lastX = Double.NaN;
            return;
        }
        double x = Mc.mouseX(mc);
        double y = Mc.mouseY(mc);
        if (!Double.isNaN(lastX)) {
            mouse(x - lastX, y - lastY);
        }
        lastX = x;
        lastY = y;
        p.setYRot(lockYaw);
        p.setXRot(lockPitch);
        p.yRotO = lockYaw;
        p.xRotO = lockPitch;
    }

    public static boolean click(int button) {
        if (open == null) {
            return false;
        }
        Combo pressed = Combo.mouse(button);
        if (same(ControlFreak.WHEEL_OPEN[open.slot - 1], pressed) || same(ControlFreak.WHEEL_FIRE[open.slot - 1], pressed)) {
            return false;
        }
        if (button == 0) {
            if (hovered >= 0) {
                choose(hovered);
            }
        } else if (button == 1) {
            close();
        }
        return true;
    }

    private static boolean same(KeyMapping k, Combo c) {
        Combo cur = Keys.current(k);
        return cur.type() == c.type() && cur.code() == c.code();
    }

    public static boolean scroll(double amount) {
        if (open == null) {
            return false;
        }
        int pages = open.pages.size();
        if (pages > 1 && amount != 0) {
            page = Math.floorMod(page - (int) Math.signum(amount), pages);
            hovered = Wheels.pick(cx, cy, notches().size(), radius() * 0.3);
        }
        return true;
    }

    static void reset() {
        close();
        primed.clear();
        lastPage.clear();
        pending.forEach(p -> p.key().setDown(false));
        pending.clear();
        held.forEach(h -> h.key().setDown(false));
        held.clear();
        flashTicks = 0;
    }

    static int pendingCount() {
        return pending.size() + held.size();
    }
}
