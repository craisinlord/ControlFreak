package com.craisinlord.controlfreak.fabric;

import com.craisinlord.controlfreak.core.Combo;
import de.siphalor.amecs.key_modifiers.api.AmecsKeyModifierCombination;
import de.siphalor.amecs.key_modifiers.api.AmecsKeyModifiersApi;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

// amecs gives fabric real modifier keys. only touched when its loaded so the classes never load otherwise
final class Amecs {
    static final boolean LOADED = FabricLoader.getInstance().isModLoaded("amecs_key_modifiers");

    private Amecs() {
    }

    static int mod(KeyMapping k) {
        return from(AmecsKeyModifiersApi.getBoundModifiers(k));
    }

    static int defaultMod(KeyMapping k) {
        return from(AmecsKeyModifiersApi.getDefaultModifiers(k));
    }

    static void set(KeyMapping k, int mod) {
        AmecsKeyModifierCombination m = AmecsKeyModifiersApi.getBoundModifiers(k);
        m.unset();
        m.setControl((mod & Combo.CTRL) != 0);
        m.setShift((mod & Combo.SHIFT) != 0);
        m.setAlt((mod & Combo.ALT) != 0);
    }

    private static int from(AmecsKeyModifierCombination m) {
        return (m.getControl() ? Combo.CTRL : 0) | (m.getShift() ? Combo.SHIFT : 0) | (m.getAlt() ? Combo.ALT : 0);
    }
}
