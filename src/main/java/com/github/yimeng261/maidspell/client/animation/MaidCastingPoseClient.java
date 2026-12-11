package com.github.yimeng261.maidspell.client.animation;

import com.github.tartaricacid.touhoulittlemaid.api.event.client.MaidPackLoaderEvent;
import com.github.tartaricacid.touhoulittlemaid.client.animation.gecko.controller.IAnimationPredicate;
import com.github.tartaricacid.touhoulittlemaid.client.entity.GeckoMaidEntity;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.EntityMaidRenderer;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.state.EntityMaidRenderState;
import com.github.tartaricacid.touhoulittlemaid.client.resource.loader.CustomPackLoader;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.PlayState;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.core.event.AnimationEvent;
import com.github.yimeng261.maidspell.MaidSpellMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * 把施法姿势接到车万女仆的两种模型上：传统模型走它给全部模型包追加动画的事件，
 * GeckoLib 模型走单独的动画控制器，播放车万女仆自带的默认施法动画。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class MaidCastingPoseClient {
    /** 车万女仆并入每个 GeckoLib 女仆模型的默认动画，只动上半身，可与行走叠加 */
    private static final String WIND_UP_ANIMATION = "iss:long_cast";
    private static final String CHANNEL_ANIMATION = "iss:continuous_thrust";

    private static final MaidCastingPoseAnimation LEGACY_ANIMATION = new MaidCastingPoseAnimation();

    private MaidCastingPoseClient() {
    }

    @SubscribeEvent
    public static void onRegisterRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(EntityMaidRenderer.class, (EntityMaid maid, EntityMaidRenderState state) ->
                state.setRenderData(MaidCastingPose.RENDER_KEY, MaidCastingPose.of(maid)));
    }

    @SubscribeEvent
    public static void onLegacyModelLoaded(MaidPackLoaderEvent.Legacy event) {
        String modelId = event.getInfo().getModelId().toString();
        CustomPackLoader.MAID_MODELS.getAnimation(modelId).ifPresent(animations -> animations.add(LEGACY_ANIMATION));
    }

    /** GeckoLib 模型的施法动画控制器用的判定 */
    public static PlayState geckoState(AnimationEvent<GeckoMaidEntity<?>> event) {
        return switch (MaidCastingPose.of(event.getAnimatableEntity().getMaid())) {
            case WIND_UP -> IAnimationPredicate.playLoopAnimation(event, WIND_UP_ANIMATION);
            case CHANNEL -> IAnimationPredicate.playLoopAnimation(event, CHANNEL_ANIMATION);
            case NONE -> PlayState.STOP;
        };
    }
}
