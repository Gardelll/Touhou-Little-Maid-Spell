package com.github.yimeng261.maidspell.item.bauble.quickChantRing;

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

public class QuickChantRing extends Item {
    public QuickChantRing(Identifier id) {
        super(new Item.Properties()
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
                        Component.translatable("item.maidspell.quick_chant_ring.desc1")
                                .withStyle(ChatFormatting.GRAY)
                ),
                List.of(
                        Component.translatable("item.maidspell.quick_chant_ring.desc2",
                                        String.format("%.0f", Config.quickChantRingCooldownReduction * 100))
                                .withStyle(ChatFormatting.BLUE)
                ));
    }
}
