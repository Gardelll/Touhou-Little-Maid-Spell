package com.github.yimeng261.maidspell.stagewright.client;

import com.github.yimeng261.maidspell.client.RetreatFogRenderer;
import com.github.yimeng261.maidspell.stagewright.support.Reflect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.network.chat.Component;

import java.io.File;
import java.util.List;

/**
 * 记下客户端每一帧收集到的界面内容，判断归隐之地转场与右上角提示框的叠放次序。只能在客户端线程上调用。
 * <p>界面内容按层（stratum）先后绘制，靠后的层盖住靠前的层。原版画完一帧就清空收集到的内容，
 * 所以把游戏渲染器持有的界面状态换成一个在清空前先记一笔的子类。
 */
public final class GuiLayerProbe {
    private static final SystemToast.SystemToastId TOAST = SystemToast.SystemToastId.PERIODIC_NOTIFICATION;

    private static GuiRenderState original;
    private static Layers latest;

    private GuiLayerProbe() {
    }

    /**
     * 上一帧里各项内容所在的层号，没有时为 -1。
     *
     * @param toast      标题为 title 的提示框所在的层
     * @param transition 转场雾气所在的层
     * @param last       这一帧最后一个非空的层
     * @param fog        转场雾气的不透明度，没有转场时为 0
     */
    public record Layers(int toast, int transition, int last, float fog) {
        public boolean hasToast() {
            return toast >= 0;
        }

        public boolean hasTransition() {
            return transition >= 0;
        }
    }

    /** 显示（或续期）一个标题为 title 的提示框。 */
    public static void keepToast(String title) {
        SystemToast.addOrUpdate(Minecraft.getInstance().getToastManager(), TOAST, Component.literal(title), null);
    }

    public static void hideToast() {
        SystemToast.forceHide(Minecraft.getInstance().getToastManager(), TOAST);
    }

    /** 开始记录：之后每一帧画完时记下标题为 title 的提示框与转场所在的层。结束时须调用 {@link #uninstall}。 */
    public static void install(String title) {
        if (original != null) {
            return;
        }
        GameRenderer gameRenderer = Minecraft.getInstance().gameRenderer;
        original = gameRenderer.getGameRenderState().guiRenderState;
        latest = null;
        swap(gameRenderer, new Recording(title));
    }

    public static void uninstall() {
        if (original == null) {
            return;
        }
        swap(Minecraft.getInstance().gameRenderer, original);
        original = null;
    }

    /** 最近画完的一帧的分层；开始记录后还没有画完过一帧时为 null。 */
    public static Layers latest() {
        return latest;
    }

    // 界面状态由游戏渲染器的状态对象与界面渲染器各持一份引用，两处要一起换
    private static void swap(GameRenderer gameRenderer, GuiRenderState state) {
        Reflect.set(gameRenderer.getGameRenderState(), GameRenderState.class, "guiRenderState", state);
        Object guiRenderer = Reflect.field(gameRenderer, GameRenderer.class, "guiRenderer");
        Reflect.set(guiRenderer, GuiRenderer.class, "renderState", state);
    }

    private static final class Recording extends GuiRenderState {
        private final String title;

        private Recording(String title) {
            this.title = title;
        }

        @Override
        public void reset() {
            // 父类构造时 title 还没有赋值；一帧里收集前也会清空一次，那时没有内容
            if (title != null) {
                Layers layers = layers(this, title);
                if (layers.last() >= 0) {
                    latest = layers;
                }
            }
            super.reset();
        }
    }

    private static Layers layers(GuiRenderState state, String title) {
        List<Object> strata = Reflect.field(state, GuiRenderState.class, "strata");
        int toast = -1;
        int transition = -1;
        int last = -1;
        float fog = 0;
        for (int index = 0; index < strata.size(); index++) {
            for (Object node = strata.get(index); node != null; node = nodeField(node, "up")) {
                List<GuiTextRenderState> texts = nodeField(node, "textStates");
                List<PictureInPictureRenderState> pictures = nodeField(node, "picturesInPictureStates");
                if (texts != null || pictures != null || nodeField(node, "elementStates") != null
                        || nodeField(node, "glyphStates") != null || nodeField(node, "itemStates") != null) {
                    last = index;
                }
                if (texts != null && texts.stream().anyMatch(text -> title.equals(plain(text)))) {
                    toast = index;
                }
                if (pictures != null) {
                    for (PictureInPictureRenderState picture : pictures) {
                        if (picture instanceof RetreatFogRenderer.State fogState) {
                            transition = index;
                            fog = fogState.fog();
                        }
                    }
                }
            }
        }
        return new Layers(toast, transition, last, fog);
    }

    /** 把最近画完的一帧存成游戏目录下 stagewright/screenshots/ 里的 name；场景通过后这个目录仍保留。 */
    public static void screenshot(String name) {
        Minecraft minecraft = Minecraft.getInstance();
        Screenshot.grab(new File(minecraft.gameDirectory, "stagewright"), name, minecraft.getMainRenderTarget(), 1, message -> {
        });
    }

    private static <T> T nodeField(Object node, String name) {
        return Reflect.field(node, node.getClass(), name);
    }

    private static String plain(GuiTextRenderState text) {
        StringBuilder builder = new StringBuilder();
        text.text.accept((index, style, codePoint) -> {
            builder.appendCodePoint(codePoint);
            return true;
        });
        return builder.toString();
    }
}
