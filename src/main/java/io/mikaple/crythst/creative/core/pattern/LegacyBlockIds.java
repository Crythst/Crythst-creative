package io.mikaple.crythst.creative.core.pattern;

import io.mikaple.crythst.creative.core.compat.QuasarSupport;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Legacy numeric block-id syntax used by old WorldEdit/FAWE command lines:
 * {@code 1}, {@code 1:0}, {@code 35:14}. Modern state syntax still wins for
 * anything containing a namespace or bracket.
 */
public final class LegacyBlockIds {
    private static final Pattern NUMERIC = Pattern.compile("^(\\d{1,4})(?::(\\d{1,2}))?$");

    private LegacyBlockIds() {
    }

    /** Returns the mapped state, or {@code null} when this is not a numeric id or it is unmapped. */
    public static BlockState parse(String token, HolderLookup<Block> blocks) {
        if (token == null) {
            return null;
        }
        final Matcher matcher = NUMERIC.matcher(token.trim());
        if (!matcher.matches()) {
            return null;
        }
        try {
            final int id = Integer.parseInt(matcher.group(1));
            final int data = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
            if (data > 15) {
                return null;
            }
            if (!QuasarSupport.available()) {
                return null;
            }
            return LegacyBlockSupport.parse(blocks, id, data);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static boolean looksNumeric(String token) {
        return token != null && NUMERIC.matcher(token.trim()).matches();
    }
}
