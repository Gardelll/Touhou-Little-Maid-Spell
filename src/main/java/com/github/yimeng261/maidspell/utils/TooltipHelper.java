package com.github.yimeng261.maidspell.utils;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.function.Consumer;

public final class TooltipHelper {
    private TooltipHelper() {
    }

    public static void addShiftTooltip(Consumer<Component> tooltip, TooltipFlag flag, List<Component> flavorLines, List<Component> detailLines) {
        flavorLines.forEach(tooltip);
        if (detailLines.isEmpty()) {
            return;
        }

        if (flag.hasShiftDown()) {
            detailLines.forEach(tooltip);
            return;
        }

        tooltip.accept(Component.translatable(
                "tooltip.touhou_little_maid_spell.hold_shift",
                Component.keybind("key.keyboard.left.shift").withStyle(ChatFormatting.YELLOW)
        ).withStyle(ChatFormatting.DARK_GRAY));
    }
}
