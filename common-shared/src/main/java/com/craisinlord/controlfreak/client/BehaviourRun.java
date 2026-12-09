package com.craisinlord.controlfreak.client;

import com.craisinlord.controlfreak.core.Bind;
import com.craisinlord.controlfreak.core.Combo;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class BehaviourRun {
    private static final Set<String> toggled = new HashSet<>();

    private BehaviourRun() {
    }

    public static void input(Combo pressed, int mods) {
        State state = State.I;
        Minecraft mc = Minecraft.getInstance();
        if (!state.loaded || Mc.screen() != null || mc.player == null) {
            return;
        }
        for (Bind bind : state.binds()) {
            boolean same = bind.current.type() == pressed.type() && bind.current.code() == pressed.code()
                    && (bind.current.mod() == Combo.NO_MOD || bind.current.mod() == Keys.modFromBits(mods));
            if (bind.behaviour == Bind.Behaviour.TOGGLE && !bind.held && same) {
                if (!toggled.add(bind.id)) {
                    toggled.remove(bind.id);
                }
            }
        }
    }

    public static void release(Combo released) {
        State state = State.I;
        Minecraft mc = Minecraft.getInstance();
        if (!state.loaded || mc.player == null) {
            return;
        }
        for (Bind bind : state.binds()) {
            if (bind.behaviour == Bind.Behaviour.PRESS_RELEASE && !bind.held && bind.current.type() == released.type() && bind.current.code() == released.code()) {
                KeyMapping mapping = state.mapping(bind.id);
                if (mapping != null) {
                    mapping.clickCount++;
                }
            }
        }
    }

    public static void tick(boolean screenOpen) {
        State state = State.I;
        if (!state.loaded) {
            return;
        }
        for (Bind bind : state.binds()) {
            KeyMapping mapping = state.mapping(bind.id);
            if (mapping == null || bind.held || bind.current.isNone()) {
                continue;
            }
            if (bind.behaviour == Bind.Behaviour.TOGGLE && toggled.contains(bind.id)) {
                mapping.setDown(true);
            }
        }
        Iterator<String> iterator = toggled.iterator();
        while (iterator.hasNext()) {
            String id = iterator.next();
            Bind bind = state.bind(id);
            if (bind == null || bind.behaviour != Bind.Behaviour.TOGGLE || bind.held || bind.current.isNone()) {
                KeyMapping mapping = state.mapping(id);
                if (mapping != null) {
                    mapping.setDown(false);
                }
                iterator.remove();
            }
        }
    }

    public static boolean toggle(String id) {
        if (toggled.remove(id)) {
            return false;
        }
        toggled.add(id);
        return true;
    }

    public static boolean isOn(String id) {
        return toggled.contains(id);
    }

    public static void clear(String id) {
        toggled.remove(id);
        KeyMapping mapping = State.I.mapping(id);
        if (mapping != null) {
            mapping.setDown(false);
        }
    }

    public static void reset() {
        for (String id : toggled) {
            KeyMapping mapping = State.I.mapping(id);
            if (mapping != null) {
                mapping.setDown(false);
            }
        }
        toggled.clear();
    }
}
