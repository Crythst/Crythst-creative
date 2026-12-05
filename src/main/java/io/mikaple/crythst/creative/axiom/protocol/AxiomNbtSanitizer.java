package io.mikaple.crythst.creative.axiom.protocol;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

/** Conservative entity NBT sanitizer for client-supplied Axiom payloads. */
public final class AxiomNbtSanitizer {
    private AxiomNbtSanitizer() {
    }

    public static void sanitizeEntity(CompoundTag tag) {
        if (tag == null) {
            return;
        }
        // Command-block minecarts and similar entities can execute commands.
        tag.remove("Command");
        tag.remove("LastOutput");
        tag.remove("TrackOutput");
        tag.remove("SuccessCount");
        tag.remove("UpdateLastExecution");
        tag.remove("LastExecution");
        tag.remove("powered");
        final ListTag passengers = tag.getListOrEmpty("Passengers");
        for (int i = 0; i < passengers.size(); i++) {
            sanitizeEntity(passengers.getCompoundOrEmpty(i));
        }
    }
}
