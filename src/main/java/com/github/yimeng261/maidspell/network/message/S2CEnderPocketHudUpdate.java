package com.github.yimeng261.maidspell.network.message;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * 末影腰包女仆状态栏数据
 */
public record S2CEnderPocketHudUpdate(List<EnderPocketService.EnderPocketMaidInfo> maidInfos) implements CustomPacketPayload {
    public S2CEnderPocketHudUpdate {
        maidInfos = EnderPocketService.EnderPocketMaidInfo.copyLimited(maidInfos);
    }

    public static final Type<S2CEnderPocketHudUpdate> TYPE
            = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "ender_pocket_hud_update"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2CEnderPocketHudUpdate> STREAM_CODEC = StreamCodec.composite(
            EnderPocketService.EnderPocketMaidInfo.LIST_STREAM_CODEC,
            S2CEnderPocketHudUpdate::maidInfos,
            S2CEnderPocketHudUpdate::new
    );

    @Override
    public Type<S2CEnderPocketHudUpdate> type() {
        return TYPE;
    }
}
