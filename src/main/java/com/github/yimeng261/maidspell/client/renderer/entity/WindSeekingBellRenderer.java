package com.github.yimeng261.maidspell.client.renderer.entity;

import com.github.yimeng261.maidspell.entity.WindSeekingBellEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;

/**
 * 寻风之铃实体渲染器
 */
public class WindSeekingBellRenderer extends EntityRenderer<WindSeekingBellEntity, WindSeekingBellRenderer.State> {
    /** 刚掷出的头两刻离摄像机不到 3.5 格时不画，避免挡在眼前 */
    private static final double HIDE_NEAR_DISTANCE_SQR = 12.25D;

    private final ItemModelResolver itemModelResolver;

    public WindSeekingBellRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemModelResolver = context.getItemModelResolver();
    }

    public static class State extends ThrownItemRenderState {
        public boolean hiddenNearCamera;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WindSeekingBellEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        this.itemModelResolver.updateForNonLiving(state.item, entity.getItem(), ItemDisplayContext.GROUND, entity);
        state.hiddenNearCamera = entity.tickCount < 2 && state.distanceToCameraSq < HIDE_NEAR_DISTANCE_SQR;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (state.hiddenNearCamera) {
            return;
        }
        if (!state.item.isEmpty()) {
            poseStack.pushPose();
            // 先面向摄像机（公告板），再绕 Z 轴自旋，使铃铛始终正面朝向玩家
            poseStack.mulPose(camera.orientation);
            poseStack.mulPose(Axis.ZP.rotationDegrees(state.ageInTicks * 4.0F));
            state.item.submit(poseStack, submitNodeCollector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
        super.submit(state, poseStack, submitNodeCollector, camera);
    }
}
