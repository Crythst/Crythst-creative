package io.mikaple.crythst.creative.plot.flag;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * One plot flag definition.
 *
 * <p>Canonical ids are deliberately descriptive and dot-namespaced; the old
 * PlotSquared names are kept as aliases so existing server configs and muscle
 * memory still work. See {@link PlotFlagRegistry} for the mapping.</p>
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

    /** All accepted names: canonical id first, then aliases. */
    public Set<String> names() {
        final LinkedHashSet<String> names = new LinkedHashSet<>();
        names.add(id);
        names.addAll(aliases);
        return names;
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
                case "false", "no", "off", "deny", "denied", "0" -> "false";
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
            case ENUM -> {
                if (!allowedValues.contains(value)) {
                    throw new IllegalArgumentException(
                            "Expected one of " + String.join(", ", allowedValues)
                                    + " for " + id + ": " + raw);
                }
                yield value;
            }
            case STRING -> raw.trim();
        };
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
