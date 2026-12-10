package com.github.yimeng261.maidspell.item.bauble.doubleHeartChain;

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

/**
 * 双心之链
 * 平摊女仆和主人的伤害或转移一方的伤害给另一方
 */
public class DoubleHeartChain extends Item {

    public DoubleHeartChain(Identifier id) {
        super(new Properties()
                .setId(ResourceKey.create(Registries.ITEM, id))
            .stacksTo(1)
            .rarity(Rarity.EPIC)
        );
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true; // 发光效果
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nonnull TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);

        TooltipHelper.addShiftTooltip(tooltip, flag,
                List.of(
                        Component.translatable("item.maidspell.double_heart_chain.desc1")
                                .withStyle(ChatFormatting.GRAY)
                ),
                List.of(
                        Component.translatable("item.maidspell.double_heart_chain.desc2")
                                .withStyle(ChatFormatting.BLUE),
                        Component.translatable("item.maidspell.double_heart_chain.desc3",
                                        String.format("%.0f", Config.doubleHeartChainShareRatio * 100))
                                .withStyle(ChatFormatting.YELLOW)
                ));
    }
}