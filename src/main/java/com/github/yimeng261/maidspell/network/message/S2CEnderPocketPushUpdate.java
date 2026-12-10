package com.github.yimeng261.maidspell.network.message;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * 服务器主动推送数据更新
 *
 * @author Gardel &lt;gardel741@outlook.com&gt;
 * @since 2025-10-25 21:03
 */
public record S2CEnderPocketPushUpdate(List<EnderPocketService.EnderPocketMaidInfo> maidInfos, boolean fromMaidBackpack) implements CustomPacketPayload {
    public S2CEnderPocketPushUpdate {
        maidInfos = EnderPocketService.EnderPocketMaidInfo.copyLimited(maidInfos);
    }

    public static final Type<S2CEnderPocketPushUpdate> TYPE
            = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "ender_pocket_server_push_update"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CEnderPocketPushUpdate> STREAM_CODEC = StreamCodec.composite(
            EnderPocketService.EnderPocketMaidInfo.LIST_STREAM_CODEC,
            S2CEnderPocketPushUpdate::maidInfos,
            ByteBufCodecs.BOOL,
            S2CEnderPocketPushUpdate::fromMaidBackpack,
            S2CEnderPocketPushUpdate::new
    );

    @Override
    public Type<S2CEnderPocketPushUpdate> type() {
        return TYPE;
    }
}
