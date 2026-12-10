package com.github.yimeng261.maidspell.item.bauble.flowCore;

import com.github.yimeng261.maidspell.Config;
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

public class FlowCore extends Item {
    public FlowCore(Identifier id) {
        super(new Properties()
                .setId(ResourceKey.create(Registries.ITEM, id))
                .stacksTo(1)
                .rarity(Rarity.EPIC)
        );
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nonnull TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);

        TooltipHelper.addShiftTooltip(tooltip, flag,
                List.of(
                        Component.translatable("item.maidspell.flow_core.desc1")
                                .withStyle(ChatFormatting.GRAY)
                ),
                List.of(
                        Component.translatable("item.maidspell.flow_core.desc2",
                                        String.format("%.1f", Config.flowCoreTickInterval / 20.0),
                                        String.format("%.1f", Config.flowCoreHealthRegenRate * 100))
                                .withStyle(ChatFormatting.BLUE),
                        Component.translatable("item.maidspell.flow_core.desc3",
                                        String.format("%.0f", Config.flowCoreDamageReduction * 100))
                                .withStyle(ChatFormatting.YELLOW)
                ));
    }
}
