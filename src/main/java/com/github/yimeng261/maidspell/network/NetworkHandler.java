package com.github.yimeng261.maidspell.network;

import java.util.UUID;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.resources.Identifier;
import com.github.yimeng261.maidspell.dimension.RetreatTransition;
import com.github.yimeng261.maidspell.network.message.C2SEnderPocketHudRequest;
import com.github.yimeng261.maidspell.network.message.C2SEnderPocketMaidList;
import com.github.yimeng261.maidspell.network.message.C2SEnderPocketMaidReady;
import com.github.yimeng261.maidspell.network.message.C2SEnderPocketOpenInventory;
import com.github.yimeng261.maidspell.network.message.C2SEnderPocketTeleport;
import com.github.yimeng261.maidspell.network.message.MaidClientRemovalGuardMessage;
import com.github.yimeng261.maidspell.network.message.MaidEntityRestoreMessage;
import com.github.yimeng261.maidspell.network.message.RetreatTransitionAckMessage;
import com.github.yimeng261.maidspell.network.message.RetreatTransitionMessage;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketHudUpdate;
import com.github.yimeng261.maidspell.network.message.TransmogNecklaceMessage;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidList;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidData;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketMaidSnapshot;
import com.github.yimeng261.maidspell.network.message.S2CEnderPocketPushUpdate;
import com.github.yimeng261.maidspell.network.message.TravelerTitlesStructureMessage;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadHandler;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.function.BiConsumer;

/**
 * 网络消息处理器
 * <p>
 * 发往客户端的包在这里只登记类型与编解码，处理函数由客户端入口另行登记（见 {@code client.network.ClientPayloadHandlers}），
 * 专用服因此不会加载任何客户端类。
 */
public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "11";

    public static void registerMessages(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToServer(C2SEnderPocketMaidList.TYPE, C2SEnderPocketMaidList.STREAM_CODEC, toServer(C2SEnderPocketMaidList::handle));
        registrar.playToServer(C2SEnderPocketOpenInventory.TYPE, C2SEnderPocketOpenInventory.STREAM_CODEC, toServer(C2SEnderPocketOpenInventory::handle));
        registrar.playToServer(C2SEnderPocketHudRequest.TYPE, C2SEnderPocketHudRequest.STREAM_CODEC, toServer(C2SEnderPocketHudRequest::handle));
        registrar.playToServer(C2SEnderPocketMaidReady.TYPE, C2SEnderPocketMaidReady.STREAM_CODEC, toServer(C2SEnderPocketMaidReady::handle));
        registrar.playToServer(C2SEnderPocketTeleport.TYPE, C2SEnderPocketTeleport.STREAM_CODEC, toServer(C2SEnderPocketTeleport::handle));
        registrar.playToServer(TransmogNecklaceMessage.TYPE, TransmogNecklaceMessage.STREAM_CODEC, toServer(TransmogNecklaceMessage::handle));
        registrar.playToServer(RetreatTransitionAckMessage.TYPE, RetreatTransitionAckMessage.STREAM_CODEC, toServer(RetreatTransitionAckMessage::handle));
        registrar.playToClient(S2CEnderPocketMaidList.TYPE, S2CEnderPocketMaidList.STREAM_CODEC);
        registrar.playToClient(S2CEnderPocketPushUpdate.TYPE, S2CEnderPocketPushUpdate.STREAM_CODEC);
        registrar.playToClient(S2CEnderPocketHudUpdate.TYPE, S2CEnderPocketHudUpdate.STREAM_CODEC);
        registrar.playToClient(S2CEnderPocketMaidSnapshot.TYPE, S2CEnderPocketMaidSnapshot.STREAM_CODEC);
        registrar.playToClient(S2CEnderPocketMaidData.TYPE, S2CEnderPocketMaidData.STREAM_CODEC);
        registrar.playToClient(MaidClientRemovalGuardMessage.TYPE, MaidClientRemovalGuardMessage.STREAM_CODEC);
        registrar.playToClient(MaidEntityRestoreMessage.TYPE, MaidEntityRestoreMessage.STREAM_CODEC);
        registrar.playToClient(TravelerTitlesStructureMessage.TYPE, TravelerTitlesStructureMessage.STREAM_CODEC);
        registrar.playToClient(RetreatTransitionMessage.TYPE, RetreatTransitionMessage.STREAM_CODEC);
        RetreatTransition.connectClientScreen(new RetreatTransition.ClientScreen() {
            @Override
            public void begin(ServerPlayer player, UUID token, Identifier targetDimension) {
                PacketDistributor.sendToPlayer(player,
                        new RetreatTransitionMessage(token, RetreatTransitionMessage.Stage.BEGIN, targetDimension));
            }

            @Override
            public void reveal(ServerPlayer player, UUID token) {
                PacketDistributor.sendToPlayer(player,
                        new RetreatTransitionMessage(token, RetreatTransitionMessage.Stage.REVEAL, null));
            }

            @Override
            public void cancel(ServerPlayer player, UUID token) {
                PacketDistributor.sendToPlayer(player,
                        new RetreatTransitionMessage(token, RetreatTransitionMessage.Stage.CANCEL, null));
            }
        });
    }

    /** 只处理服务端玩家发来的包。 */
    private static <T extends CustomPacketPayload> IPayloadHandler<T> toServer(BiConsumer<T, ServerPlayer> handler) {
        return (packet, context) -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                handler.accept(packet, serverPlayer);
            }
        };
    }
}
