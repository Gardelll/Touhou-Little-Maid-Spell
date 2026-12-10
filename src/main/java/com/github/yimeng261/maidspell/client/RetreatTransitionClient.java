package com.github.yimeng261.maidspell.client;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.network.message.RetreatTransitionAckMessage;
import com.github.yimeng261.maidspell.network.message.RetreatTransitionMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.UUID;

/** 客户端播放进入归隐之地的转场：先遮满屏幕再让服务端传送，目标地形就绪后揭幕。 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class RetreatTransitionClient {
    private static final int COVER_AFTER_MS = 2200;
    private static final int HOLD_MS = 500;
    private static final int REVEAL_MS = 800;
    private static final int CHUNK_COMPILED_FALLBACK_MS = 2500;
    private static final int MAX_COVER_MS = 35000;
    private static Playback active;
    /** 本帧要画的转场时间点（秒）；NaN 表示本帧不画 */
    private static double frameTime = Double.NaN;

    private RetreatTransitionClient() {
    }

    private static final class Playback {
        private final UUID token;
        private final Identifier target;
        private final long startedAt = Util.getMillis();
        private long coveredAt = -1;
        private long revealedAt = -1;
        private boolean reportedReady;
        private boolean mayReveal;

        private Playback(UUID token, Identifier target) {
            this.token = token;
            this.target = target;
        }
    }

    public static void receive(RetreatTransitionMessage message) {
        if (message.stage() == RetreatTransitionMessage.Stage.BEGIN && message.target() != null) {
            active = new Playback(message.token(), message.target());
        } else if (active != null && active.token.equals(message.token())) {
            if (message.stage() == RetreatTransitionMessage.Stage.REVEAL) {
                active.mayReveal = true;
            } else if (message.stage() == RetreatTransitionMessage.Stage.CANCEL) {
                active = null;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        active = null;
        frameTime = Double.NaN;
    }

    // 界面内容在一帧里先收集、后统一绘制，所以进度在收集之前推进，画面在收集末尾追加
    @SubscribeEvent
    public static void onFrameStart(RenderFrameEvent.Pre event) {
        frameTime = advance();
    }

    // 没有界面时接在 HUD 之后
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderHud(RenderGuiEvent.Post event) {
        if (Minecraft.getInstance().screen == null) {
            draw(event.getGuiGraphics());
        }
    }

    // 有界面时接在最上层界面之后，原版的加载地形界面也会被盖住
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRenderScreen(ScreenEvent.Render.Post event) {
        if (event.getScreen() == Minecraft.getInstance().screen) {
            draw(event.getGuiGraphics());
        }
    }

    /** 推进转场并返回本帧要画的时间点，不画时返回 NaN。 */
    private static double advance() {
        Playback playback = active;
        if (playback == null) {
            return Double.NaN;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return Double.NaN;
        }
        Identifier dimension = minecraft.level.dimension().identifier();
        if (!dimension.equals(Level.OVERWORLD.identifier()) && !dimension.equals(playback.target)) {
            active = null;
            return Double.NaN;
        }

        long now = Util.getMillis();
        if (playback.coveredAt < 0 && now - playback.startedAt < COVER_AFTER_MS && !dimension.equals(playback.target)) {
            return (now - playback.startedAt) / 1000.0;
        }
        if (playback.coveredAt < 0) {
            playback.coveredAt = now;
            acknowledge(playback, RetreatTransitionAckMessage.Stage.COVERED);
            return COVER_AFTER_MS / 1000.0;
        }

        long coveredFor = now - playback.coveredAt;
        if (playback.revealedAt < 0 && coveredFor >= HOLD_MS) {
            if (coveredFor >= MAX_COVER_MS) {
                active = null;
                return Double.NaN;
            }
            if (dimension.equals(playback.target) && terrainReady(minecraft, coveredFor)) {
                if (playback.mayReveal) {
                    playback.revealedAt = now;
                } else if (!playback.reportedReady) {
                    playback.reportedReady = true;
                    acknowledge(playback, RetreatTransitionAckMessage.Stage.TERRAIN_READY);
                }
            }
        }
        if (playback.revealedAt < 0) {
            // 地形还在加载时停在完全遮屏的那一帧
            return (COVER_AFTER_MS + Math.min(coveredFor, HOLD_MS)) / 1000.0;
        }
        long revealedFor = now - playback.revealedAt;
        if (revealedFor >= REVEAL_MS) {
            active = null;
            return Double.NaN;
        }
        return (COVER_AFTER_MS + HOLD_MS + revealedFor) / 1000.0;
    }

    private static void acknowledge(Playback playback, RetreatTransitionAckMessage.Stage stage) {
        ClientPacketDistributor.sendToServer(new RetreatTransitionAckMessage(playback.token, stage));
    }

    private static boolean terrainReady(Minecraft minecraft, long coveredFor) {
        if (minecraft.screen instanceof LevelLoadingScreen) {
            return false;
        }
        BlockPos position = minecraft.player.blockPosition();
        if (minecraft.level.isOutsideBuildHeight(position.getY())) {
            return true;
        }
        if (minecraft.levelRenderer.isSectionCompiledAndVisible(position)) {
            return true;
        }
        // Sodium 等可能绕过原版的区段编译查询；目标区块已到客户端后就不再黑屏等到 MAX_COVER_MS
        return coveredFor >= CHUNK_COMPILED_FALLBACK_MS
                && minecraft.level.getChunkSource().hasChunk(position.getX() >> 4, position.getZ() >> 4);
    }

    private static void draw(GuiGraphicsExtractor graphics) {
        double time = frameTime;
        if (Double.isNaN(time)) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // 任意宽高比都按比例放大后居中裁切，像素画不变形
        float scale = Math.max((float) width / RetreatTransitionArt.WIDTH, (float) height / RetreatTransitionArt.HEIGHT);
        graphics.nextStratum();
        graphics.pose().pushMatrix();
        graphics.pose().translate((width - RetreatTransitionArt.WIDTH * scale) / 2,
                (height - RetreatTransitionArt.HEIGHT * scale) / 2);
        graphics.pose().scale(scale, scale);
        RetreatTransitionArt.draw(graphics, time);
        graphics.pose().popMatrix();
    }
}
