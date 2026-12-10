package com.github.yimeng261.maidspell.client.renderer.layer;

import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.gecko.GeckoMaidRenderData;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.state.EntityMaidRenderState;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.render.built.GeoLocatorType;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.client.model.AscensionHaloModel;
import com.github.yimeng261.maidspell.client.renderer.MaidHaloLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;

public class GeckoLayerDreamCatCrystalHalo implements GeoLayerRenderer<EntityMaidRenderState, GeckoMaidRenderData> {
    private static final int LIGHT_LEVEL = 0xFF00F0;
    private static final float HALO_SCALE = 2.32F;
    private static final float BASE_ROTATION_DEGREES = 180.0F;

    private static final Identifier[] HALO_BASE = {
            texture("dream_halo_1.png"),
            texture("dream_halo_2.png"),
            texture("dream_halo_3.png")
    };
    private static final Identifier[] HALO_PART_1 = {
            texture("dream_halo_1_part_1.png"),
            texture("dream_halo_2_part_1.png"),
            texture("dream_halo_3_part_1.png")
    };
    private static final Identifier[] HALO_PART_2 = {
            texture("dream_halo_1_part_2.png"),
            texture("dream_halo_2_part_2.png"),
            texture("dream_halo_3_part_2.png")
    };

    private final AscensionHaloModel model;

    public GeckoLayerDreamCatCrystalHalo(EntityRendererProvider.Context context) {
        this.model = new AscensionHaloModel(context.bakeLayer(AscensionHaloModel.LAYER_LOCATION));
    }

    @Override
    public void submit(SubmitNodeCollector submitNode, PoseStack poseStack, EntityMaidRenderState state,
                       GeckoMaidRenderData data, CameraRenderState camera) {
        Integer haloIndex = state.getRenderData(MaidHaloLayers.DREAM_HALO);
        if (haloIndex == null || state.isInvisible || state.sleeping) {
            return;
        }

        float clockwiseRotation = state.ageInTicks * 2.4F;
        float counterClockwiseRotation = -state.ageInTicks * 1.9F;

        data.modelState.visitLocatorGroup(GeoLocatorType.HEAD, poseStack, locator -> {
            locator.translate(0, 0.44, 0.6);
            submitLayer(submitNode, locator, HALO_BASE[haloIndex], 0.0F, BASE_ROTATION_DEGREES);
            submitLayer(submitNode, locator, HALO_PART_1[haloIndex], 0.0006F, BASE_ROTATION_DEGREES + clockwiseRotation);
            submitLayer(submitNode, locator, HALO_PART_2[haloIndex], -0.0006F, BASE_ROTATION_DEGREES + counterClockwiseRotation);
        });
    }

    private void submitLayer(SubmitNodeCollector submitNode, PoseStack poseStack, Identifier texture,
                             float zOffset, float rotationDegrees) {
        poseStack.pushPose();
        poseStack.scale(HALO_SCALE, HALO_SCALE, HALO_SCALE);
        poseStack.translate(0.0F, 0.0F, zOffset);
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotationDegrees));
        submitNode.submitModel(model, Unit.INSTANCE, poseStack, RenderTypes.eyes(texture),
                LIGHT_LEVEL, OverlayTexture.NO_OVERLAY, 0, null);
        poseStack.popPose();
    }

    private static Identifier texture(String path) {
        return Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "textures/entity/maid/halo/" + path);
    }
}
