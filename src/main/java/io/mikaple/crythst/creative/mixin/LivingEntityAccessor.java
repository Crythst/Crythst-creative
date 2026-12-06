package io.mikaple.crythst.creative.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Access to the protected living-entity flag setter used by the spin pose. */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {
    @Invoker("setLivingEntityFlag")
    void crythstCreative$setLivingEntityFlag(int flag, boolean value);
}
