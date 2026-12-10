package com.github.yimeng261.maidspell.client;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * 按键绑定定义
 */
public class KeyBinds {

    /** 分类的显示名按 {@code key.category.<命名空间>.<路径>} 取翻译 */
    public static final KeyMapping.Category CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "main"));

    public static final KeyMapping OPEN_ENDER_POCKET_GUI = new KeyMapping(
            "key.touhou_little_maid_spell.open_ender_pocket",
            GLFW.GLFW_KEY_U,
            CATEGORY
    );
}
