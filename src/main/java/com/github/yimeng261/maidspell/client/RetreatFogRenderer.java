package com.github.yimeng261.maidspell.client;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector2f;

import javax.annotation.Nullable;

/**
 * 把转场的雾气层先合成到一张离屏贴图，再作为一个界面元素贴上屏幕。
 * <p>
 * 雾气着色器要同时采样四张贴图，界面元素最多只能带三张，所以走画中画；
 * 界面管线也没有自定义参数的位置，各层不透明度与揭幕进度借顶点颜色的四个通道传给着色器。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class RetreatFogRenderer extends PictureInPictureRenderer<RetreatFogRenderer.State> {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "pipeline/retreat_fog"))
            .withVertexShader("core/position_tex_color")
            .withFragmentShader(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "core/retreat_fog"))
            .withSampler("Sampler0")
            .withSampler("Sampler1")
            .withSampler("Sampler2")
            .withSampler("Sampler3")
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withCull(false)
            .build();
    private static final RenderType RENDER_TYPE = RenderType.create("maidspell_retreat_fog",
            RenderSetup.builder(PIPELINE)
                    .withTexture("Sampler0", RetreatTransitionArt.FOG)
                    .withTexture("Sampler1", RetreatTransitionArt.LIGHT_RAYS)
                    .withTexture("Sampler2", RetreatTransitionArt.MIST_SPECKS)
                    .withTexture("Sampler3", RetreatTransitionArt.REVEAL_MASK)
                    .createRenderSetup());

    /**
     * 铺满整个界面的一帧雾气。
     *
     * @param u0 界面左缘落在画布上的横向纹理坐标，其余三项同理；画布按比例放大后居中裁切，所以不一定是 0 和 1
     */
    public record State(int x0, int y0, int x1, int y1, float u0, float v0, float u1, float v1,
                        float fog, float light, float specks, float reveal,
                        @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds)
            implements PictureInPictureRenderState {
        @Override
        public float scale() {
            return 1.0F;
        }
    }

    private RetreatFogRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @SubscribeEvent
    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    @SubscribeEvent
    public static void onRegisterPictureInPictureRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(State.class, RetreatFogRenderer::new);
    }

    /** 着色器没能编译（例如被资源包换成了坏的）时返回否，调用方改画纯色。 */
    static boolean isAvailable() {
        return RenderSystem.getDevice().precompilePipeline(PIPELINE).isValid();
    }

    /**
     * 在当前变换下把 {@code canvasWidth × canvasHeight} 的画布铺到界面上，超出界面的部分裁掉。
     */
    static void submit(GuiGraphicsExtractor graphics, int canvasWidth, int canvasHeight,
                       float fog, float light, float specks, float reveal) {
        Matrix3x2f pose = graphics.pose();
        Vector2f origin = pose.transformPosition(new Vector2f(0, 0));
        Vector2f extent = pose.transformPosition(new Vector2f(canvasWidth, canvasHeight));
        float width = extent.x - origin.x;
        float height = extent.y - origin.y;
        int guiWidth = graphics.guiWidth();
        int guiHeight = graphics.guiHeight();
        ScreenRectangle scissor = graphics.peekScissorStack();
        graphics.submitPictureInPictureRenderState(new State(0, 0, guiWidth, guiHeight,
                -origin.x / width, -origin.y / height, (guiWidth - origin.x) / width, (guiHeight - origin.y) / height,
                fog, light, specks, reveal, scissor,
                PictureInPictureRenderState.getBounds(0, 0, guiWidth, guiHeight, scissor)));
    }

    @Override
    public Class<State> getRenderStateClass() {
        return State.class;
    }

    @Override
    protected void renderToTexture(State state, PoseStack poseStack) {
        // 画中画的原点在贴图底边中点、纵轴向下，贴图范围是横向 ±宽/2、纵向 -高 到 0
        float halfWidth = (state.x1() - state.x0()) / 2.0F;
        float height = state.y1() - state.y0();
        Matrix4f matrix = poseStack.last().pose();
        VertexConsumer buffer = this.bufferSource.getBuffer(RENDER_TYPE);
        vertex(buffer, matrix, -halfWidth, -height, state.u0(), state.v0(), state);
        vertex(buffer, matrix, -halfWidth, 0, state.u0(), state.v1(), state);
        vertex(buffer, matrix, halfWidth, 0, state.u1(), state.v1(), state);
        vertex(buffer, matrix, halfWidth, -height, state.u1(), state.v0(), state);
    }

    private static void vertex(VertexConsumer buffer, Matrix4f matrix, float x, float y, float u, float v, State state) {
        buffer.addVertex(matrix, x, y, 0).setUv(u, v)
                .setColor(state.fog(), state.light(), state.specks(), state.reveal());
    }

    @Override
    protected String getTextureLabel() {
        return "retreat fog";
    }
}
