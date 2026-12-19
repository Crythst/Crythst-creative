package io.mikaple.crythst.creative.essential;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import io.mikaple.crythst.creative.CrythstCreative;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Persistent homes and warps for the Essentials port.
 *
 * <p>Stored in {@code config/crythst/essential.json}. Names are case-insensitive
 * and kept lower-case; locations carry their dimension so homes and warps work
 * across worlds. All access happens on the server thread.</p>
 */
public final class EssentialStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("crythst").resolve("essential.json");
    private static Data data;

    private EssentialStore() {
    }

    public record StoredLocation(String dimension, double x, double y, double z,
                                 float yaw, float pitch) {
        public static StoredLocation of(ServerPlayer player) {
            return new StoredLocation(player.level().dimension().identifier().toString(),
                    player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot());
        }

        public Optional<ServerLevel> level(MinecraftServer server) {
            final Identifier id = Identifier.tryParse(dimension);
            if (id == null) {
                return Optional.empty();
            }
            return Optional.ofNullable(server.getLevel(
                    ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION, id)));
        }
    }

    public record Home(String name, StoredLocation location) {
    }

    public static final class Data {
        public Map<String, List<Home>> homes = new LinkedHashMap<>();
        public Map<String, StoredLocation> warps = new LinkedHashMap<>();
        public Map<String, Boolean> tptoggle = new LinkedHashMap<>();
        public Map<String, Boolean> entityCollision = new LinkedHashMap<>();
        public Map<String, Double> resizeScale = new LinkedHashMap<>();
        public Map<String, Boolean> god = new LinkedHashMap<>();
        public Map<String, Boolean> keepInventory = new LinkedHashMap<>();
    }

    public static synchronized List<Home> homes(String player) {
        return List.copyOf(data().homes.getOrDefault(key(player), List.of()));
    }

    public static synchronized Optional<StoredLocation> home(String player, String name) {
        final String key = normalize(name);
        for (Home home : data().homes.getOrDefault(key(player), List.of())) {
            if (key.equals(normalize(home.name()))) {
                return Optional.of(home.location());
            }
        }
        return Optional.empty();
    }

    public static synchronized boolean setHome(String player, String name,
                                               StoredLocation location, int limit) {
        final String nameKey = normalize(name);
        if (nameKey.isEmpty()) {
            return false;
        }
        final List<Home> list = new ArrayList<>(
                data().homes.getOrDefault(key(player), List.of()));
        final int existing = indexOf(list, nameKey);
        if (existing >= 0) {
            list.set(existing, new Home(nameKey, location));
        } else {
            if (list.size() >= limit) {
                return false;
            }
            list.add(new Home(nameKey, location));
        }
        data().homes.put(key(player), list);
        save();
        return true;
    }

    public static synchronized boolean removeHome(String player, String name) {
        final String nameKey = normalize(name);
        final List<Home> list = new ArrayList<>(
                data().homes.getOrDefault(key(player), List.of()));
        final int index = indexOf(list, nameKey);
        if (index < 0) {
            return false;
        }
        list.remove(index);
        data().homes.put(key(player), list);
        save();
        return true;
    }

    public static synchronized boolean tpAllowed(String player) {
        return data().tptoggle.getOrDefault(key(player), true);
    }

    public static synchronized boolean toggleTp(String player) {
        final boolean next = !tpAllowed(player);
        data().tptoggle.put(key(player), next);
        save();
        return next;
    }

    public static synchronized boolean entityCollision(String player) {
        return data().entityCollision.getOrDefault(key(player), false);
    }

    public static synchronized void setEntityCollision(String player, boolean enabled) {
        data().entityCollision.put(key(player), enabled);
        save();
    }

    public static synchronized boolean hasResizeScale(String player) {
        return data().resizeScale.containsKey(key(player));
    }

    public static synchronized double resizeScale(String player) {
        return data().resizeScale.getOrDefault(key(player), 1.0D);
    }

    public static synchronized void setResizeScale(String player, double scale) {
        data().resizeScale.put(key(player), scale);
        save();
    }

    public static synchronized boolean god(String player) {
        return data().god.getOrDefault(key(player), false);
    }

    public static synchronized void setGod(String player, boolean enabled) {
        data().god.put(key(player), enabled);
        save();
    }

    public static synchronized boolean keepInventory(String player) {
        return data().keepInventory.getOrDefault(key(player), false);
    }

    public static synchronized void setKeepInventory(String player, boolean enabled) {
        data().keepInventory.put(key(player), enabled);
        save();
    }

    public static synchronized Map<String, StoredLocation> warps() {
        return Map.copyOf(data().warps);
    }

    public static synchronized Optional<StoredLocation> warp(String name) {
        return Optional.ofNullable(data().warps.get(normalize(name)));
    }

    public static synchronized void setWarp(String name, StoredLocation location) {
        final String key = normalize(name);
        if (key.isEmpty()) {
            return;
        }
        data().warps.put(key, location);
        save();
    }

    public static synchronized boolean removeWarp(String name) {
        if (data().warps.remove(normalize(name)) == null) {
            return false;
        }
        save();
        return true;
    }

    public static synchronized void clear() {
        data = null;
    }

    private static int indexOf(List<Home> list, String nameKey) {
        for (int i = 0; i < list.size(); i++) {
            if (nameKey.equals(normalize(list.get(i).name()))) {
                return i;
            }
        }
        return -1;
    }

    private static String key(String player) {
        return player == null ? "" : player;
    }

    private static String normalize(String name) {
        return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
    }

    private static Data data() {
        if (data != null) {
            return data;
        }
        if (!Files.isRegularFile(PATH)) {
            data = new Data();
            return data;
        }
        try {
            final Data loaded = GSON.fromJson(Files.readString(PATH), Data.class);
            data = loaded == null ? new Data() : loaded;
            if (data.homes == null) {
                data.homes = new LinkedHashMap<>();
            }
            if (data.warps == null) {
                data.warps = new LinkedHashMap<>();
            }
            if (data.tptoggle == null) {
                data.tptoggle = new LinkedHashMap<>();
            }
            if (data.entityCollision == null) {
                data.entityCollision = new LinkedHashMap<>();
            }
            if (data.resizeScale == null) {
                data.resizeScale = new LinkedHashMap<>();
            }
            if (data.god == null) {
                data.god = new LinkedHashMap<>();
            }
            if (data.keepInventory == null) {
                data.keepInventory = new LinkedHashMap<>();
            }
        } catch (IOException | RuntimeException error) {
            CrythstCreative.LOGGER.warn("Could not read {}; starting with empty home/warp data",
                    PATH, error);
            data = new Data();
        }
        return data;
    }

    private static void save() {
        try {
            Files.createDirectories(PATH.getParent());
            Files.writeString(PATH, GSON.toJson(data()));
        } catch (IOException error) {
            CrythstCreative.LOGGER.warn("Could not save {}", PATH, error);
        }
    }
}
