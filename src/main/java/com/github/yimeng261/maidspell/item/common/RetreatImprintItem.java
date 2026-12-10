package com.github.yimeng261.maidspell.item.common;

import com.github.yimeng261.maidspell.dimension.RetreatImprint;
import com.github.yimeng261.maidspell.dimension.RetreatImprintComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

public final class RetreatImprintItem extends Item {
    public RetreatImprintItem(Identifier id) {
        super(new Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            if (player.isShiftKeyDown()) {
                RetreatImprint.confirm(player, context.getItemInHand());
            } else if (level.dimension().equals(Level.OVERWORLD)) {
                RetreatImprint.preview(player, context.getItemInHand(), context.getClickedPos());
            } else {
                RetreatImprint.bind(player, context.getItemInHand(), context.getClickedPos());
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (player.isShiftKeyDown()) {
                RetreatImprint.confirm(serverPlayer, stack);
            } else if (!level.dimension().equals(Level.OVERWORLD)) {
                RetreatImprint.bind(serverPlayer, stack, player.blockPosition());
            } else {
                RetreatImprint.tell(serverPlayer, "select");
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(RetreatImprint.text("tooltip").withStyle(ChatFormatting.GRAY));
        if (stack.has(RetreatImprintComponents.RETREAT_IMPRINT_SOURCE)) {
            tooltip.accept(RetreatImprint.text("tooltip_bound").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }
}
