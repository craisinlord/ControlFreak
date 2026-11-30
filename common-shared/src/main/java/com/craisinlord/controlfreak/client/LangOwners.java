package com.craisinlord.controlfreak.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

// some mods put binds in minecraft's own categories with ids that do not name the mod.
// the mod that ships the bind's name in its en_us.json is the owner
final class LangOwners {
    private static Map<String, String> owners;

    private LangOwners() {
    }

    static String owner(String id) {
        if (owners == null) {
            owners = load();
        }
        return owners.get(id);
    }

    static void clear() {
        owners = null;
    }

    private static Map<String, String> load() {
        Map<String, String> out = new HashMap<>();
        Set<String> wanted = new HashSet<>();
        for (KeyMapping k : Minecraft.getInstance().options.keyMappings) {
            wanted.add(k.getName());
        }
        long start = System.currentTimeMillis();
        try {
            var found = Minecraft.getInstance().getResourceManager().listResourceStacks("lang", path -> path.getPath().endsWith("/en_us.json"));
            for (var e : found.entrySet()) {
                String ns = e.getKey().getNamespace();
                if (ns.equals("minecraft") || ns.equals("realms")) {
                    continue;
                }
                for (var res : e.getValue()) {
                    try (Reader in = res.openAsReader()) {
                        JsonElement json = JsonParser.parseReader(in);
                        if (!json.isJsonObject()) {
                            continue;
                        }
                        for (String key : json.getAsJsonObject().keySet()) {
                            if (wanted.contains(key)) {
                                out.putIfAbsent(key, ns);
                            }
                        }
                    } catch (Exception ignored) {
                        // a broken lang file says nothing about owners
                    }
                }
            }
        } catch (RuntimeException e) {
            ControlFreak.LOG.warn("Could not read lang files to find bind owners", e);
        }
        ControlFreak.LOG.debug("Bind owners from lang files: {} in {} ms", out.size(), System.currentTimeMillis() - start);
        return out;
    }
}
