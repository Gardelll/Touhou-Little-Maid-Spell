package com.github.yimeng261.maidspell.mixin.arsmagicalegacy;

import at.minecraftschurli.mods.arsmagicalegacy.entity.FireRain;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 女仆一方的火雨跳过友军：它的灼烧不带施法者，友伤事件认不出来，点燃也不经伤害事件。
 */
@Mixin(FireRain.class)
public abstract class FireRainMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;fireImmune()Z"))
    private boolean maidspell$spareAllies(Entity entity, Operation<Boolean> original) {
        return original.call(entity) || ArsMagicaLegacyBridge.sparesAlly(((FireRain) (Object) this).getOwner(), entity);
    }
}
