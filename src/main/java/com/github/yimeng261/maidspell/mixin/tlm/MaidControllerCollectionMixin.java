package com.github.yimeng261.maidspell.mixin.tlm;

import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.controller.collection.MaidControllerCollection;
import com.github.tartaricacid.touhoulittlemaid.client.entity.GeckoMaidEntity;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.controller.HybridAnimationController;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.controller.IAnimationController;
import com.github.yimeng261.maidspell.client.animation.MaidCastingPoseClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BiFunction;

/**
 * 给 GeckoLib 女仆模型加一个施法动画控制器。车万女仆没有给控制器列表留登记入口，
 * 而施法动画只动上半身，要与主控制器的行走并行，不能登记成主控制器里的一个状态。
 * 只影响观感，对不上时放弃注入。
 */
@Mixin(value = MaidControllerCollection.class, remap = false)
public abstract class MaidControllerCollectionMixin {
    @Shadow
    private static void simple(String name,
                               BiFunction<String, GeckoMaidEntity<?>, IAnimationController<GeckoMaidEntity<?>>> simpleFactory) {
        throw new AssertionError();
    }

    @Inject(method = "init", at = @At("TAIL"), require = 0)
    private static void maidspell$addCastingController(CallbackInfo ci) {
        simple("maidspell_casting", (name, entity) ->
                new HybridAnimationController<>(entity, name, 0.1F, MaidCastingPoseClient::geckoState));
    }
}
