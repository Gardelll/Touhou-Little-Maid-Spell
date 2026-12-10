package com.github.yimeng261.maidspell.mixin.arsmagicalegacy;

import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellCastContext;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellComponent;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellComponentCastResult;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellModifier;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * 女仆一方的法术部件不作用于友军，也不改动方块：Ars Magica 的范围、弹体与光束对命中的对象不分敌我，
 * 减益、击退、点燃等又不经伤害事件，只能在部件生效前拦下。治疗与有益效果照常作用于友军。
 */
@Mixin(targets = "at.minecraftschurli.mods.arsmagicalegacy.apiimpl.SpellHelperImpl")
public abstract class SpellHelperImplMixin {
    @WrapOperation(method = "castGrammar", at = @At(value = "INVOKE",
            target = "Lat/minecraftschurli/mods/arsmagicalegacy/api/spell/SpellComponent;cast(Ljava/util/List;Lat/minecraftschurli/mods/arsmagicalegacy/api/spell/SpellCastContext;)Lat/minecraftschurli/mods/arsmagicalegacy/api/spell/SpellComponentCastResult;"))
    private SpellComponentCastResult maidspell$skipForMaidCasters(SpellComponent component, List<SpellModifier> modifiers,
                                                           SpellCastContext context,
                                                           Operation<SpellComponentCastResult> original) {
        if (ArsMagicaLegacyBridge.skipsComponent(component, context)) {
            return SpellComponentCastResult.pass(context.spell());
        }
        return original.call(component, modifiers, context);
    }
}
