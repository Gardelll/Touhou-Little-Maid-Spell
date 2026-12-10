package com.github.yimeng261.maidspell.item.bauble.anchorCore;

import com.github.yimeng261.maidspell.utils.TooltipHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import javax.annotation.Nonnull;
import java.util.List;
import java.util.function.Consumer;

/**
 * 锚定核心饰品物品
 * 为女仆提供全面的保护，防止被其他模组的机制影响
 */
public class AnchorCore extends Item {
    public AnchorCore(Identifier id) {
        super(new Properties()
                .setId(ResourceKey.create(Registries.ITEM, id))
                .stacksTo(1)
                .rarity(Rarity.EPIC)
        );
    }

    @Override
    public boolean isFoil(@Nonnull ItemStack stack) {
        return true; // 发光效果
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);

        TooltipHelper.addShiftTooltip(tooltip, flag,
                List.of(
                        Component.translatable("item.maidspell.anchor_core.desc1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.maidspell.anchor_core.desc5")
                                .withStyle(ChatFormatting.RED)
                ),
                List.of(
                        Component.translatable("item.maidspell.anchor_core.desc2")
                                .withStyle(ChatFormatting.GOLD),
                        Component.translatable("item.maidspell.anchor_core.desc3")
                                .withStyle(ChatFormatting.YELLOW),
                        Component.translatable("item.maidspell.anchor_core.desc4")
                                .withStyle(ChatFormatting.YELLOW)
                ));
    }
}
