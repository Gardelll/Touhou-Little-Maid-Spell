package com.github.yimeng261.maidspell.item.bauble.rockCrystal;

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
 * 磐石魔晶
 * 大幅提高女仆的抗击退能力
 */
public class RockCrystal extends Item {

    public RockCrystal(Identifier id) {
        super(new Properties()
                .setId(ResourceKey.create(Registries.ITEM, id))
            .stacksTo(1)
            .rarity(Rarity.RARE)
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
                        Component.translatable("item.maidspell.rock_crystal.desc1")
                                .withStyle(ChatFormatting.GRAY)
                ),
                List.of(
                        Component.translatable("item.maidspell.rock_crystal.desc2",
                                        String.format("%d", Config.rockCrystalKnockbackResistance))
                                .withStyle(ChatFormatting.BLUE)
                ));
    }
}