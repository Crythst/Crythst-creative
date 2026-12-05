package io.mikaple.crythst.creative.plot.flag;

import net.minecraft.resources.Identifier;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * One plot flag definition.
 *
 * <p>Canonical ids are descriptive and dot-namespaced; old PlotSquared names
 * are aliases. {@code break}, {@code place} and {@code use} are block
 * allowlists, not booleans, which is exactly why the canonical names end in
 * {@code .allowlist}.</p>
 */
public record PlotFlag(
        String id,
        String description,
        PlotFlagType type,
        String defaultValue,
        Set<String> allowedValues,
        Set<String> aliases,
        String category
) {
    public PlotFlag {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(defaultValue, "defaultValue");
        allowedValues = allowedValues == null ? Set.of() : Set.copyOf(allowedValues);
        aliases = aliases == null ? Set.of() : Set.copyOf(aliases);
        category = category == null ? "general" : category;
    }

    public static PlotFlag bool(String id, String description, boolean defaultValue,
                                String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.BOOLEAN,
                Boolean.toString(defaultValue), Set.of(), setOf(aliases), category);
    }

    public static PlotFlag integer(String id, String description, int defaultValue,
                                   String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.INTEGER,
                Integer.toString(defaultValue), Set.of(), setOf(aliases), category);
    }

    public static PlotFlag longValue(String id, String description, long defaultValue,
                                     String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.LONG,
                Long.toString(defaultValue), Set.of(), setOf(aliases), category);
    }

    public static PlotFlag doubleValue(String id, String description, double defaultValue,
                                       String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.DOUBLE,
                Double.toString(defaultValue), Set.of(), setOf(aliases), category);
    }

    public static PlotFlag string(String id, String description, String defaultValue,
                                  String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.STRING,
                defaultValue, Set.of(), setOf(aliases), category);
    }

    public static PlotFlag enumeration(String id, String description, String defaultValue,
                                       List<String> values, String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.ENUM, defaultValue,
                new LinkedHashSet<>(values), setOf(aliases), category);
    }

    public static PlotFlag blockList(String id, String description, String category,
                                     String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.BLOCK_LIST, "",
                Set.of(), setOf(aliases), category);
    }

    public static PlotFlag stringList(String id, String description, String category,
                                      String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.STRING_LIST, "",
                Set.of(), setOf(aliases), category);
    }

    public static PlotFlag timed(String id, String description, String defaultValue,
                                 String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.TIMED, defaultValue,
                Set.of(), setOf(aliases), category);
    }

    public static PlotFlag mixed(String id, String description, String defaultValue,
                                 String category, String... aliases) {
        return new PlotFlag(id, description, PlotFlagType.MIXED, defaultValue,
                Set.of(), setOf(aliases), category);
    }

    public static PlotFlag internal(String id, String description, PlotFlagType type,
                                    String defaultValue, String category) {
        // The declared type is documentation only; internal flags cannot be set
        // through the normal flag command.
        return new PlotFlag(id, description, PlotFlagType.INTERNAL, defaultValue,
                Set.of(), Set.of(), category);
    }

    /** Translation key for the human-readable flag name. */
    public String nameKey() {
        return "crythst_creative.plot.flag." + id;
    }

    /** Translation key for the flag description. */
    public String descriptionKey() {
        return nameKey() + ".desc";
    }

    /** Translation key for a flag category. */
    public static String categoryKey(String category) {
        return "crythst_creative.plot.flag.category." + category;
    }

    /** All accepted names: canonical id first, then aliases. */
    public Set<String> names() {
        final LinkedHashSet<String> names = new LinkedHashSet<>();
        names.add(id);
        names.addAll(aliases);
        return names;
    }

    public boolean isInternal() {
        return type == PlotFlagType.INTERNAL;
    }

    public boolean matches(String name) {
        if (name == null) {
            return false;
        }
        final String normalized = name.trim().toLowerCase(Locale.ROOT);
        return id.equals(normalized) || aliases.contains(normalized);
    }

    /**
     * Validates and canonicalises a raw value for this flag.
     *
     * @throws IllegalArgumentException with a user-facing message
     */
    public String coerce(String raw) {
        Objects.requireNonNull(raw, "raw");
        final String value = raw.trim().toLowerCase(Locale.ROOT);
        return switch (type) {
            case BOOLEAN -> switch (value) {
                case "true", "yes", "on", "allow", "allowed", "1" -> "true";
                case "false", "no", "off", "deny", "denied", "disallow", "0" -> "false";
                default -> throw new IllegalArgumentException(
                        "Expected true/false for " + id + ": " + raw);
            };
            case INTEGER -> {
                try {
                    Integer.parseInt(value);
                } catch (NumberFormatException error) {
                    throw new IllegalArgumentException(
                            "Expected an integer for " + id + ": " + raw);
                }
                yield value;
            }
            case LONG -> {
                try {
                    Long.parseLong(value);
                } catch (NumberFormatException error) {
                    throw new IllegalArgumentException(
                            "Expected a long integer for " + id + ": " + raw);
                }
                yield value;
            }
            case DOUBLE -> {
                try {
                    final double parsed = Double.parseDouble(value);
                    if (!Double.isFinite(parsed) || parsed < 0.0) {
                        throw new IllegalArgumentException(
                                "Expected a non-negative number for " + id + ": " + raw);
                    }
                } catch (NumberFormatException error) {
                    throw new IllegalArgumentException(
                            "Expected a number for " + id + ": " + raw);
                }
                yield value;
            }
            case ENUM -> {
                if (!allowedValues.contains(value)) {
                    throw new IllegalArgumentException(
                            "Expected one of " + String.join(", ", allowedValues)
                                    + " for " + id + ": " + raw);
                }
                yield value;
            }
            case BLOCK_LIST -> canonicalBlockList(raw);
            case STRING_LIST -> canonicalStringList(raw);
            case TIMED -> canonicalTimed(raw);
            case MIXED -> canonicalMixed(raw);
            case STRING -> raw.trim();
            case INTERNAL -> throw new IllegalArgumentException(
                    id + " is an internal flag and cannot be set");
        };
    }

    private static String canonicalBlockList(String raw) {
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        final LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String token : trimmed.split(",")) {
            final String entry = token.trim();
            if (entry.isEmpty()) {
                continue;
            }
            final String idText = entry.startsWith("#") ? entry.substring(1) : entry;
            if (Identifier.tryParse(idText) == null) {
                throw new IllegalArgumentException("Invalid block id: " + entry);
            }
            values.add(entry);
        }
        return String.join(",", values);
    }

    private static String canonicalStringList(String raw) {
        final String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        final LinkedHashSet<String> values = new LinkedHashSet<>();
        for (String token : trimmed.split(",")) {
            final String entry = token.trim();
            if (!entry.isEmpty()) {
                values.add(entry);
            }
        }
        return String.join(",", values);
    }

    private static String canonicalTimed(String raw) {
        final String trimmed = raw.trim();
        if (trimmed.equalsIgnoreCase("false") || trimmed.equals("0")) {
            return "0 0";
        }
        if (trimmed.equalsIgnoreCase("true")) {
            return "0 0";
        }
        if (!trimmed.matches("(?i)^(?:\\d+(?:\\.\\d+)?[smhdw]\\s*)+$")
                && !trimmed.matches("^\\d+\\s+\\d+$")) {
            throw new IllegalArgumentException(
                    "Expected '<seconds> [amount]' or a duration like '3w 2d 5h': " + raw);
        }
        return trimmed;
    }

    private static String canonicalMixed(String raw) {
        final String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.equals("true") || trimmed.equals("false")) {
            return trimmed;
        }
        try {
            Long.parseLong(trimmed);
            return trimmed;
        } catch (NumberFormatException ignored) {
        }
        return canonicalTimed(trimmed);
    }

    private static Set<String> setOf(String... values) {
        final LinkedHashSet<String> set = new LinkedHashSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                set.add(value.trim().toLowerCase(Locale.ROOT));
            }
        }
        return set;
    }
}
