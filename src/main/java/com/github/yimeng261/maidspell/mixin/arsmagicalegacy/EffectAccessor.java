package com.github.yimeng261.maidspell.mixin.arsmagicalegacy;

import at.minecraftschurli.mods.arsmagicalegacy.spell.component.Effect;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读效果部件施加的是哪种状态效果，用来区分增益与减益 */
@Mixin(Effect.class)
public interface EffectAccessor {
    @Accessor("effect")
    Holder<MobEffect> maidspell$effect();
}
