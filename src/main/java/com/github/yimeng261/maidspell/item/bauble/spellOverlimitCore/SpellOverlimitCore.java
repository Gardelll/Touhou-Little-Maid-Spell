package com.github.yimeng261.maidspell.item.bauble.spellOverlimitCore;

import com.github.yimeng261.maidspell.utils.TooltipHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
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
 * 法术超限核心饰品物品
 * 突破法术限制，提供超限能力
 */
public class SpellOverlimitCore extends Item {
    public SpellOverlimitCore(Identifier id) {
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
                        Component.translatable("item.maidspell.spell_overlimit_core.desc4")
                                .withStyle(ChatFormatting.LIGHT_PURPLE)
                ),
                List.of(
                        Component.translatable("item.maidspell.spell_overlimit_core.desc1")
                                .withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.maidspell.spell_overlimit_core.desc2")
                                .withStyle(ChatFormatting.GOLD),
                        Component.translatable("item.maidspell.spell_overlimit_core.desc3")
                                .withStyle(ChatFormatting.AQUA)
                ));
    }
}

