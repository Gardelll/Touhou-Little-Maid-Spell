package com.github.yimeng261.maidspell.compat.arsmagicalegacy.client;

import at.minecraftschurli.mods.arsmagicalegacy.client.renderer.BeamRenderer;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import org.slf4j.Logger;

/**
 * 给持续施放光束或锁链的女仆补画光束：Ars Magica: Legacy 自己只画"正在使用法术物品的玩家"，女仆不使用物品。
 * 画法与贴图直接用它的光束渲染，只有装了它时才登记到事件总线。
 */
public final class MaidBeamRenderer {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** 它的光束渲染对不上（改版）后不再尝试，免得每帧抛错 */
    private static boolean unavailable;

    private MaidBeamRenderer() {
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (unavailable || level == null || minecraft.player == null) {
            return;
        }
        // 与玩家的光束同样的可见距离
        int visibleDistance = minecraft.options.getEffectiveRenderDistance() * 8;
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        PoseStack poseStack = event.getPoseStack();
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof EntityMaid maid) || minecraft.player.distanceTo(maid) > visibleDistance) {
                continue;
            }
            MaidBeamSync.Beam beam = MaidBeamSync.current(maid);
            if (beam == null) {
                continue;
            }
            poseStack.pushPose();
            poseStack.translate(event.getLevelRenderState().cameraRenderState.pos.scale(-1));
            try {
                submit(poseStack, event.getSubmitNodeCollector(), level, maid, beam, partialTick);
            } catch (LinkageError e) {
                unavailable = true;
                LOGGER.warn("[MaidSpell] Ars Magica beam renderer is not usable, maid beams will not be drawn", e);
            } finally {
                poseStack.popPose();
            }
        }
    }

    /** 第一段从女仆眼部连到目标身体中心，其后每一段从上一个实体的眼部连到下一个实体的眼部，与玩家的锁链相同 */
    private static void submit(PoseStack poseStack, SubmitNodeCollector collector, ClientLevel level, EntityMaid maid,
                               MaidBeamSync.Beam beam, float partialTick) {
        Entity previous = null;
        for (int targetId : beam.targetIds()) {
            Entity target = level.getEntity(targetId);
            if (target == null) {
                return;
            }
            if (previous == null) {
                BeamRenderer.submit(poseStack, collector, true, maid,
                        target.getPosition(partialTick).add(0, target.getBbHeight() / 2, 0), beam.color(), partialTick);
            } else {
                BeamRenderer.submit(poseStack, collector, false, previous, target.getEyePosition(partialTick), beam.color(), partialTick);
            }
            previous = target;
        }
    }
}
