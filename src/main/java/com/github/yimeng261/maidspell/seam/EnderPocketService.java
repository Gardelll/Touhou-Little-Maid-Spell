package com.github.yimeng261.maidspell.seam;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.api.EnderPocketBars;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketBarRegistry;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 顶替 {@code item.bauble.enderPocket.EnderPocketService}：只带网络包要用的数据类型，服务端逻辑为空。 */
public final class EnderPocketService {
    public static final int MAX_MAID_INFOS = 64;

    private EnderPocketService() {
    }

    public static class EnderPocketMaidInfo {
        public final UUID maidUUID;
        public final Component maidName;
        public final ResourceKey<Level> levelKey;
        public final int maidEntityId;
        public final float health;
        public final float maxHealth;
        public final int armor;
        public final double x;
        public final double y;
        public final double z;
        public final boolean hasAnchorCore;
        public final String modelId;
        public final List<EnderPocketBars.Bar> extraBars;

        public static final int MAX_RESOURCE_ID_LENGTH = 256;

        private static final StreamCodec<ByteBuf, String> RESOURCE_ID_CODEC = ByteBufCodecs.stringUtf8(MAX_RESOURCE_ID_LENGTH);
        private static final StreamCodec<ByteBuf, ResourceKey<Level>> LEVEL_KEY_CODEC = ResourceKey.streamCodec(Registries.DIMENSION);

        public static final StreamCodec<RegistryFriendlyByteBuf, EnderPocketMaidInfo> STREAM_CODEC = StreamCodec.of(
                (buf, info) -> {
                    UUIDUtil.STREAM_CODEC.encode(buf, info.maidUUID);
                    ComponentSerialization.STREAM_CODEC.encode(buf, info.maidName);
                    LEVEL_KEY_CODEC.encode(buf, info.levelKey);
                    buf.writeInt(info.maidEntityId);
                    buf.writeFloat(info.health);
                    buf.writeFloat(info.maxHealth);
                    ByteBufCodecs.VAR_INT.encode(buf, info.armor);
                    buf.writeDouble(info.x);
                    buf.writeDouble(info.y);
                    buf.writeDouble(info.z);
                    buf.writeBoolean(info.hasAnchorCore);
                    RESOURCE_ID_CODEC.encode(buf, info.modelId);
                    EnderPocketBarRegistry.BAR_LIST_STREAM_CODEC.encode(buf, info.extraBars);
                },
                buf -> new EnderPocketMaidInfo(
                        UUIDUtil.STREAM_CODEC.decode(buf),
                        ComponentSerialization.STREAM_CODEC.decode(buf),
                        LEVEL_KEY_CODEC.decode(buf),
                        buf.readInt(),
                        buf.readFloat(),
                        buf.readFloat(),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readBoolean(),
                        RESOURCE_ID_CODEC.decode(buf),
                        EnderPocketBarRegistry.BAR_LIST_STREAM_CODEC.decode(buf)
                )
        );

        public static final StreamCodec<RegistryFriendlyByteBuf, List<EnderPocketMaidInfo>> LIST_STREAM_CODEC =
                ByteBufCodecs.collection(ArrayList::new, STREAM_CODEC, MAX_MAID_INFOS);

        public static List<EnderPocketMaidInfo> copyLimited(List<EnderPocketMaidInfo> infos) {
            return List.copyOf(infos.subList(0, Math.min(infos.size(), MAX_MAID_INFOS)));
        }

        public EnderPocketMaidInfo(UUID maidUUID, Component maidName, ResourceKey<Level> levelKey, int maidEntityId,
                                   float health, float maxHealth, int armor, double x, double y, double z,
                                   boolean hasAnchorCore, String modelId, List<EnderPocketBars.Bar> extraBars) {
            this.maidUUID = maidUUID;
            this.maidName = maidName;
            this.levelKey = levelKey;
            this.maidEntityId = maidEntityId;
            this.health = health;
            this.maxHealth = maxHealth;
            this.armor = armor;
            this.x = x;
            this.y = y;
            this.z = z;
            this.hasAnchorCore = hasAnchorCore;
            this.modelId = modelId == null ? "" : modelId.substring(0, Math.min(modelId.length(), MAX_RESOURCE_ID_LENGTH));
            this.extraBars = List.copyOf(extraBars.subList(0, Math.min(extraBars.size(), EnderPocketBars.MAX_BARS)));
        }

        public UUID getMaidUUID() {
            return maidUUID;
        }
    }

    public static List<EnderPocketMaidInfo> getPlayerEnderPocketMaids(ServerPlayer player) {
        return List.of();
    }

    public static boolean openMaidInventory(ServerPlayer player, UUID maidUuid) {
        return false;
    }

    public static boolean completeRemoteOpen(ServerPlayer player, UUID sessionId) {
        return false;
    }

    public static boolean isRemoteSessionActive(ServerPlayer player, EntityMaid maid) {
        return false;
    }

    public static boolean teleportToMaid(ServerPlayer player, UUID maidUuid) {
        return false;
    }
}
