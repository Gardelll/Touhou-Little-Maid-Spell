package com.github.yimeng261.maidspell.client.renderer.layer;

import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.gecko.GeckoMaidRenderData;
import com.github.tartaricacid.touhoulittlemaid.client.renderer.entity.state.EntityMaidRenderState;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.GeoLayerRenderer;
import com.github.tartaricacid.touhoulittlemaid.geckolib3.geo.render.built.GeoLocatorType;
import com.github.yimeng261.maidspell.client.model.AscensionHaloModel;
import com.github.yimeng261.maidspell.client.renderer.MaidHaloLayers;
import com.github.yimeng261.maidspell.item.bauble.transmogNecklace.TransmogHaloStyle;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Unit;

public class GeckoLayerTransmogHalo implements GeoLayerRenderer<EntityMaidRenderState, GeckoMaidRenderData> {
    private static final int LIGHT_LEVEL = 0xFF00F0;
    private static final float HALO_SCALE = 2.24F;

    private final AscensionHaloModel model;

    public GeckoLayerTransmogHalo(EntityRendererProvider.Context context) {
        this.model = new AscensionHaloModel(context.bakeLayer(AscensionHaloModel.LAYER_LOCATION));
    }

    @Override
    public void submit(SubmitNodeCollector submitNode, PoseStack poseStack, EntityMaidRenderState state,
                       GeckoMaidRenderData data, CameraRenderState camera) {
        TransmogHaloStyle style = state.getRenderData(MaidHaloLayers.TRANSMOG_HALO);
        if (style == null || state.isInvisible || state.sleeping) {
            return;
        }

        data.modelState.visitLocatorGroup(GeoLocatorType.HEAD, poseStack, locator -> {
            locator.translate(0, 0.4, 0.6);
            locator.scale(HALO_SCALE, HALO_SCALE, HALO_SCALE);
            submitNode.submitModel(model, Unit.INSTANCE, locator, RenderTypes.eyes(style.texture()),
                    LIGHT_LEVEL, OverlayTexture.NO_OVERLAY, 0, null);
        });
    }
}
