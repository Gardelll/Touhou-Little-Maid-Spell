package com.github.yimeng261.maidspell.client.animation;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;

import java.util.function.Function;

/**
 * 女仆在客户端该摆的施法姿势。姿势由各法术模组的适配器给出，这里只管汇总，
 * 模型动画一侧不接触任何可选模组的类。
 */
public enum MaidCastingPose {
    NONE,
    /** 吟唱读条：举手蓄势 */
    WIND_UP,
    /** 持续施法：双手前推 */
    CHANNEL;

    /** 渲染状态里的姿势，传统模型的动画只拿得到渲染状态 */
    public static final ContextKey<MaidCastingPose> RENDER_KEY =
            new ContextKey<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "maid_casting_pose"));

    private static volatile Function<EntityMaid, MaidCastingPose> source = maid -> NONE;

    /** 接上一个姿势来源；它答不上来（返回 {@link #NONE}）时再问此前接上的那些 */
    public static void addSource(Function<EntityMaid, MaidCastingPose> added) {
        Function<EntityMaid, MaidCastingPose> previous = source;
        source = maid -> {
            MaidCastingPose pose = added.apply(maid);
            return pose == NONE ? previous.apply(maid) : pose;
        };
    }

    public static MaidCastingPose of(EntityMaid maid) {
        return maid.isSleeping() || maid.isDeadOrDying() ? NONE : source.apply(maid);
    }
}
