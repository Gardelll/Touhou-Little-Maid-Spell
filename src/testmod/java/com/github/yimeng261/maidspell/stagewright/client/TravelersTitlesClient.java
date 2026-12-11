package com.github.yimeng261.maidspell.stagewright.client;

import com.github.yimeng261.maidspell.stagewright.support.Reflect;
import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;

/**
 * 读 Traveler's Titles 当前显示的标题。测试不对它做编译依赖，按名字反射它的公开字段。只能在客户端线程上调用。
 */
public final class TravelersTitlesClient {
    private static final String COMMON = "com.yungnickyoung.minecraft.travelerstitles.TravelersTitlesCommon";

    private TravelersTitlesClient() {
    }

    /** Traveler's Titles 的两个标题位：维度标题；生物群系标题（本模组的结构标题也显示在这里）。 */
    public enum Slot {
        DIMENSION("dimensionTitleRenderer"),
        BIOME("biomeTitleRenderer");

        private final String field;

        Slot(String field) {
            this.field = field;
        }
    }

    /**
     * 一个标题位此刻的内容。
     *
     * @param key   标题的翻译键；没有标题或标题不是翻译文本时为 null
     * @param text  标题按客户端当前语言显示出的文字；没有标题时为 null
     * @param color 标题颜色（RGB）
     * @param timer 标题还要显示多少刻，0 表示已不在显示
     */
    public record Title(String key, String text, int color, int timer) {
        public boolean showing(String expectedKey) {
            return timer > 0 && expectedKey.equals(key);
        }
    }

    public static Title read(Slot slot) {
        Object renderer = renderer(slot);
        Component title = Reflect.field(renderer, renderer.getClass(), "displayedTitle");
        int color = Reflect.field(renderer, renderer.getClass(), "titleTextcolor");
        int timer = Reflect.field(renderer, renderer.getClass(), "titleTimer");
        return new Title(title == null ? null : ClientSide.key(title), title == null ? null : title.getString(), color, timer);
    }

    /** 清掉一个标题位正在显示的标题，之后读到的标题一定是新显示的。 */
    public static void clear(Slot slot) {
        Object renderer = renderer(slot);
        Reflect.set(renderer, renderer.getClass(), "displayedTitle", null);
        Reflect.set(renderer, renderer.getClass(), "titleTimer", 0);
    }

    /** 客户端当前语言里 key 的文字；没有这个键时为 null。 */
    public static String translation(String key) {
        Language language = Language.getInstance();
        return language.has(key) ? language.getOrDefault(key) : null;
    }

    /** 客户端当前所在维度的编号。 */
    public static String dimension() {
        return Minecraft.getInstance().level.dimension().identifier().toString();
    }

    private static Object renderer(Slot slot) {
        try {
            Class<?> common = Class.forName(COMMON);
            Object manager = Reflect.field(null, common, "titleManager");
            return Reflect.field(manager, manager.getClass(), slot.field);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("本场景没有装 Traveler's Titles", e);
        }
    }
}
