package com.github.yimeng261.maidspell.client.network;

import com.github.tartaricacid.touhoulittlemaid.client.gui.entity.maid.backpack.IBackpackContainerScreen;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.client.ClientMaidRemovalGuard;
import com.github.yimeng261.maidspell.client.RetreatTransitionClient;
import com.github.yimeng261.maidspell.client.event.MaidBackpackEnderPocketIntegration;
import com.github.yimeng261.maidspell.client.gui.EnderPocketScreen;
import com.github.yimeng261.maidspell.client.overlay.EnderPocketHudOverlay;
import com.github.yimeng261.maidspell.compat.travelerstitles.client.TravelerTitlesStructureClient;
import com.github.yimeng261.maidspell.network.message.MaidClientRemovalGuardMessage;
import com.github.yimeng261.maidspell.network.message.MaidEntityRestoreMessage;
import com.github.yimeng261.maidspell.network.message.RetreatTransitionMessage;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketHudUpdate;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidData;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidList;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidSnapshot;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketPushUpdate;
import com.github.yimeng261.maidspell.network.message.TravelerTitlesStructureMessage;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;

/** 发往客户端的包的处理函数；类型与编解码在 {@code NetworkHandler} 登记。 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {
    }

    @SubscribeEvent
    public static void register(RegisterClientPayloadHandlersEvent event) {
        event.register(S2CEnderPocketMaidList.TYPE, (packet, context) -> onMaidList(packet));
        event.register(S2CEnderPocketPushUpdate.TYPE, (packet, context) -> onPushUpdate(packet));
        event.register(S2CEnderPocketHudUpdate.TYPE, (packet, context) -> onHudUpdate(packet));
        event.register(S2CEnderPocketMaidSnapshot.TYPE, (packet, context) -> EnderPocketMaidSnapshotClientHandler.handle(packet));
        event.register(S2CEnderPocketMaidData.TYPE, (packet, context) -> EnderPocketMaidSnapshotClientHandler.handleData(packet));
        event.register(MaidClientRemovalGuardMessage.TYPE, (packet, context) -> onRemovalGuard(packet));
        event.register(MaidEntityRestoreMessage.TYPE, (packet, context) -> MaidEntityRestoreClientHandler.handle(packet));
        event.register(TravelerTitlesStructureMessage.TYPE, (packet, context) -> TravelerTitlesStructureClient.setStructure(packet.structureId()));
        event.register(RetreatTransitionMessage.TYPE, (packet, context) -> RetreatTransitionClient.receive(packet));
    }

    private static void onMaidList(S2CEnderPocketMaidList packet) {
        Minecraft mc = Minecraft.getInstance();
        MaidBackpackEnderPocketIntegration.updateEnderPocketData(packet.maidInfos());
        EnderPocketHudOverlay.update(packet.maidInfos());

        if (!packet.fromMaidBackpack()) {
            mc.setScreen(new EnderPocketScreen(packet.maidInfos()));
        } else if (mc.screen instanceof IBackpackContainerScreen) {
            // 重新初始化界面以更新按钮
            mc.screen.init(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        }
    }

    private static void onPushUpdate(S2CEnderPocketPushUpdate packet) {
        Minecraft mc = Minecraft.getInstance();
        MaidBackpackEnderPocketIntegration.updateEnderPocketData(packet.maidInfos());
        EnderPocketHudOverlay.update(packet.maidInfos());

        if (mc.screen instanceof IBackpackContainerScreen) {
            mc.screen.init(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        } else if (mc.screen instanceof EnderPocketScreen screen) {
            screen.updateMaidInfos(packet.maidInfos());
        }
    }

    private static void onHudUpdate(S2CEnderPocketHudUpdate packet) {
        EnderPocketHudOverlay.update(packet.maidInfos());
        if (Minecraft.getInstance().screen instanceof EnderPocketScreen screen) {
            screen.updateMaidInfos(packet.maidInfos());
        }
    }

    private static void onRemovalGuard(MaidClientRemovalGuardMessage packet) {
        switch (packet.action()) {
            case PROTECT -> ClientMaidRemovalGuard.markProtected(packet.entityId(), packet.uuid());
            case UNPROTECT -> ClientMaidRemovalGuard.unmark(packet.entityId(), packet.uuid());
            case STOP_TRACKING -> ClientMaidRemovalGuard.allowRemovalNow(packet.entityId(), packet.uuid());
        }
    }
}
