package com.github.yimeng261.maidspell.item.bauble.enderPocket;

import com.github.yimeng261.maidspell.network.message.S2CEnderPocketPushUpdate;
import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Global;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 末影腰包饰品实现
 * 不需要特殊的事件处理，主要功能通过按键和GUI实现
 */
public class EnderPocketBauble implements IMaidBauble {
    @Override
    public void onPutOn(EntityMaid maid, ItemStack baubleItem) {
        try {
            // 在客户端更新本地数据
            if (maid.level().isClientSide()) {
                ClientHandler.handleBaubleChange();
            }

            // 在服务器端主动推送更新到所有相关客户端
            if (!maid.level().isClientSide() && maid.getOwner() instanceof ServerPlayer player) {
                pushEnderPocketDataToClient(player);
            }
        } catch (Exception e) {
            Global.LOGGER.error("Failed to handle ender pocket bauble add for maid: {}", maid.getName().getString(), e);
        }
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        try {
            // 在客户端更新本地数据
            if (maid.level().isClientSide()) {
                ClientHandler.handleBaubleChange();
            }

            // 在服务器端主动推送更新到所有相关客户端
            if (!maid.level().isClientSide() && maid.getOwner() instanceof ServerPlayer player) {
                pushEnderPocketDataToClient(player);
            }
        } catch (Exception e) {
            Global.LOGGER.error("Failed to handle ender pocket bauble remove for maid: {}", maid.getName().getString(), e);
        }
    }

    /**
     * 在服务器端主动推送末影腰包数据到客户端
     */
    public static void pushEnderPocketDataToClient(ServerPlayer player) {
        try {
            List<EnderPocketService.EnderPocketMaidInfo> maidInfos =
                    EnderPocketService.getPlayerEnderPocketMaids(player);

            player.connection.send(new S2CEnderPocketPushUpdate(maidInfos, true));
        } catch (Exception e) {
            Global.LOGGER.error("Failed to push ender pocket data to client for player: {}", player.getName().getString(), e);
        }
    }

    /** 只在客户端一侧被调用，专用服因此不会加载客户端类 */
    private static class ClientHandler {
        public static void handleBaubleChange() {
            try {
                if (net.minecraft.client.Minecraft.getInstance().getConnection() != null) {
                    com.github.yimeng261.maidspell.client.event.MaidBackpackEnderPocketIntegration.forceRefreshData();
                }
            } catch (Exception e) {
                Global.LOGGER.error("Failed to handle bauble change on client side: {}", e.getMessage(), e);
            }
        }
    }
}
