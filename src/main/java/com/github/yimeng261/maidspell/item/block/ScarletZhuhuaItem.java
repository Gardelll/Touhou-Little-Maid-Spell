package com.github.yimeng261.maidspell.item.block;

import com.github.yimeng261.maidspell.utils.TooltipHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Consumer;

public class ScarletZhuhuaItem extends BlockItem {
    public ScarletZhuhuaItem(Block block, Identifier id) {
        super(block, new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM, id))
            .useBlockDescriptionPrefix());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        TooltipHelper.addShiftTooltip(tooltip, flag,
            List.of(
                Component.translatable("item.maidspell.scarlet_zhuhua.desc1")
                    .withStyle(ChatFormatting.DARK_RED)
            ),
            List.of(
                Component.translatable("item.maidspell.scarlet_zhuhua.desc2")
                    .withStyle(ChatFormatting.BLUE),
                Component.translatable("item.maidspell.scarlet_zhuhua.desc3")
                    .withStyle(ChatFormatting.RED)
            ));
    }
}
