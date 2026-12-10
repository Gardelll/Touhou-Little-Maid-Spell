package com.github.yimeng261.maidspell.item.common;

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

import java.util.function.Consumer;

/**
 * 星云核心：隐世樱花树战利品箱里的稀有材料，用于梦云水晶合成。
 */
public class NebulaCoreItem extends Item {

    public NebulaCoreItem(Identifier id) {
        super(new Properties()
            .setId(ResourceKey.create(Registries.ITEM, id))
            .stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.touhou_little_maid_spell.nebula_core.desc1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("item.touhou_little_maid_spell.nebula_core.desc2")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
