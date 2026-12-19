package io.mikaple.crythst.creative.blueprint;

import io.mikaple.crythst.api.blueprint.Blueprint;
import io.mikaple.crythst.api.blueprint.BlueprintBlock;
import io.mikaple.crythst.api.blueprint.BlueprintReader;
import io.mikaple.crythst.api.world.BlockChange;
import io.mikaple.crythst.creative.core.edit.EditEngine;
import io.mikaple.crythst.creative.core.selection.Selection;
import io.mikaple.crythst.creative.core.session.CreativeSession;
import io.mikaple.crythst.integration.minecraft.world.RegionSnapshot;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** File storage, format selection and paste/undo integration for blueprints. */
public final class BlueprintService {
    public enum Format {
        SPONGE(".schem"),
        VANILLA(".nbt"),
        AXIOM(".bp");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }

        public static Format parse(String value) {
            if (value == null || value.isBlank()) {
                return SPONGE;
            }
            return switch (value.trim().toLowerCase(Locale.ROOT)) {
                case "sponge", "schem", "schematic", "v3" -> SPONGE;
                case "vanilla", "nbt", "structure" -> VANILLA;
                case "axiom", "bp" -> AXIOM;
                default -> throw new IllegalArgumentException("Unknown blueprint format: " + value);
            };
        }
    }

    private BlueprintService() {
    }

    public static List<Path> roots(MinecraftServer server) {
        return List.of(
                server.getFile("schematics"),
                server.getFile("blueprints"),
                FabricLoader.getInstance().getConfigDir()
                        .resolve("crythst").resolve("creative").resolve("blueprints"));
    }

    public static Path resolve(MinecraftServer server, String raw) {
        final Path requested = Path.of(raw);
        if (requested.isAbsolute() && Files.isRegularFile(requested)) {
            return requested.normalize();
        }
        for (Path root : roots(server)) {
            final Path candidate = root.resolve(requested).normalize();
            if (candidate.startsWith(root.normalize()) && Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        // Return a safe target for a future save in the first writable root.
        final Path root = roots(server).getFirst().normalize();
        final Path candidate = root.resolve(requested).normalize();
        if (!candidate.startsWith(root)) {
            throw new IllegalArgumentException("Blueprint path escapes the schematic directory");
        }
        return candidate;
    }

    public static Blueprint load(MinecraftServer server, String raw) throws IOException {
        final Path path = resolve(server, raw);
        if (!Files.isRegularFile(path)) {
            throw new IOException("Blueprint not found: " + raw);
        }
        return BlueprintReader.read(path, server.registryAccess());
    }

    /** Object-typed loader for callers that must not reference Quasar types. */
    public static Object loadObject(MinecraftServer server, String raw) throws IOException {
        return load(server, raw);
    }

    /** Object-typed name lookup for callers that must not reference Quasar types. */
    public static String name(Object blueprint) {
        return blueprint instanceof Blueprint value ? value.name() : "";
    }

    public static EditEngine.Result paste(CreativeSession session, ServerLevel level,
                                          Object blueprintObject, BlockPos targetMin) {
        final Blueprint blueprint = (Blueprint) blueprintObject;
        final List<BlockChange> changes = new ArrayList<>(blueprint.blockCount());
        final int dx = targetMin.getX() - blueprint.minX();
        final int dy = targetMin.getY() - blueprint.minY();
        final int dz = targetMin.getZ() - blueprint.minZ();
        for (BlueprintBlock block : blueprint.blockChanges()) {
            final BlockPos pos = new BlockPos(block.x() + dx, block.y() + dy, block.z() + dz);
            if (level.isOutsideBuildHeight(pos)) {
                continue;
            }
            changes.add(new BlockChange(pos, block.state(), block.blockEntity(), null));
            if (changes.size() >= 1_000_000) {
                break;
            }
        }
        return EditEngine.applyChanges(session, level, changes, blueprint.blockCount(),
                blueprint.skippedBlockCount(), changes.size() >= 1_000_000,
                "blueprint paste " + blueprint.name());
    }

    public static Path save(ServerLevel level, Selection selection, String name, Format format,
                            String author) throws IOException {
        if (name == null || !name.matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid blueprint name: " + name);
        }
        final String cleaned = name.toLowerCase(Locale.ROOT);
        final String fileName = cleaned.endsWith(format.extension())
                ? cleaned : cleaned + format.extension();
        final Path root = level.getServer().getFile("schematics").normalize();
        Files.createDirectories(root);
        final Path target = root.resolve(fileName).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Blueprint path escapes the schematic directory");
        }
        final RegionSnapshot snapshot = RegionSnapshot.capture(level, selection.bounds(), true);
        switch (format) {
            case SPONGE -> BlueprintWriters.writeSponge(snapshot, target, cleaned, author);
            case VANILLA -> BlueprintWriters.writeVanilla(snapshot, target);
            case AXIOM -> BlueprintWriters.writeAxiom(snapshot, target, cleaned, author);
        }
        return target;
    }

    public static List<String> list(MinecraftServer server) {
        final List<String> names = new ArrayList<>();
        for (Path root : roots(server)) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> stream = Files.list(root)) {
                stream.filter(Files::isRegularFile)
                        .filter(BlueprintService::looksLikeBlueprint)
                        .sorted()
                        .limit(200)
                        .forEach(path -> names.add(root.relativize(path).toString()));
            } catch (IOException ignored) {
            }
        }
        return names;
    }

    public static boolean looksLikeBlueprint(Path path) {
        final String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".schem") || name.endsWith(".schematic")
                || name.endsWith(".litematic") || name.endsWith(".bp")
                || name.endsWith(".nbt");
    }
}
