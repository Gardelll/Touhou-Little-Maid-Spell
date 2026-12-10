package com.github.yimeng261.maidspell.mixin;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.api.entity.AnchoredEntityMaid;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Set;

/**
 * 装备锚定核心的女仆传送跳过平滑动画
 *
 * @author Gardel &lt;gardel741@outlook.com&gt;
 * @since 2026-02-23 20:03
 */
@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
    // 方法里第一处调用是把传送转给玩家自己，第二处才是实体的传送
    @ModifyArg(
            method = "handleTeleportEntity",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;setValuesFromPositionPacket(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;Lnet/minecraft/world/entity/Entity;Z)Z",
                    ordinal = 1
            ),
            index = 3
    )
    private boolean maidspell$snapAnchoredMaidOutsideLoadedChunks(PositionMoveRotation change, Set<Relative> relatives,
                                                                 Entity entity, boolean interpolate) {
        if (!interpolate || !(entity instanceof EntityMaid maid)) {
            return interpolate;
        }
        ChunkPos chunkPos = maid.chunkPosition();
        ClientLevel clientLevel = (ClientLevel) maid.level();
        return clientLevel.getChunkSource().storage.inRange(chunkPos.x(), chunkPos.z())
                || !(maid instanceof AnchoredEntityMaid anchored && anchored.maidSpell$isAnchored());
    }
}
