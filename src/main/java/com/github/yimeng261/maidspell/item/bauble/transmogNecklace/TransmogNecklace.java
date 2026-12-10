package com.github.yimeng261.maidspell.item.bauble.transmogNecklace;

import net.minecraft.world.InteractionResult;
import com.github.yimeng261.maidspell.item.MaidSpellDataComponents;
import com.github.yimeng261.maidspell.utils.TooltipHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

public class TransmogNecklace extends Item {
    public TransmogNecklace(Identifier id) {
        super(new Properties()
                .setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1).rarity(Rarity.RARE));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int inventorySlot = hand == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : 40;
        if (level.isClientSide()) {
            ClientOnly.openScreen(inventorySlot, getSelectedStyle(stack));
        }
        return InteractionResult.SUCCESS;
    }

    /** 只在客户端一侧被调用，专用服因此不会加载界面类 */
    private static final class ClientOnly {
        private static void openScreen(int inventorySlot, TransmogHaloStyle currentStyle) {
            net.minecraft.client.Minecraft.getInstance().setScreen(
                    new com.github.yimeng261.maidspell.client.gui.TransmogNecklaceScreen(inventorySlot, currentStyle));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        TransmogHaloStyle style = getSelectedStyle(stack);
        tooltip.accept(Component.translatable("item.touhou_little_maid_spell.transmog_necklace.current_style", style.getDisplayName())
                .withStyle(ChatFormatting.AQUA));
        TooltipHelper.addShiftTooltip(tooltip, flag,
                List.of(Component.translatable("item.touhou_little_maid_spell.transmog_necklace.desc1").withStyle(ChatFormatting.LIGHT_PURPLE)),
                List.of(
                        Component.translatable("item.touhou_little_maid_spell.transmog_necklace.desc2").withStyle(ChatFormatting.GRAY),
                        Component.translatable("item.touhou_little_maid_spell.transmog_necklace.desc3").withStyle(ChatFormatting.BLUE),
                        Component.translatable("item.touhou_little_maid_spell.transmog_necklace.desc4").withStyle(ChatFormatting.YELLOW)
                ));
    }

    public static TransmogHaloStyle getSelectedStyle(ItemStack stack) {
        return TransmogHaloStyle.byId(stack.getOrDefault(MaidSpellDataComponents.TRANSMOG_HALO_STYLE_TAG, TransmogHaloStyle.DEFAULT.id()));
    }

    public static void setSelectedStyle(ItemStack stack, TransmogHaloStyle style) {
        stack.set(MaidSpellDataComponents.TRANSMOG_HALO_STYLE_TAG, style.id());
    }

    public static void setSelectedStyle(ItemStack stack, int styleIndex) {
        setSelectedStyle(stack, TransmogHaloStyle.byIndex(styleIndex));
    }
}
