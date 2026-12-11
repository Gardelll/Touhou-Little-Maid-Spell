package com.github.yimeng261.maidspell.stagewright.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.github.yimeng261.maidspell.stagewright.support.MaidBeamProbe;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class MaidBeamClient {
    /** 客户端世界里没有被问到的女仆 */
    public static final String MISSING = "<missing>";

    private MaidBeamClient() { }

    public static void handle(MaidBeamProbe.Request request) {
        var level = Minecraft.getInstance().level;
        String beam = level != null && level.getEntity(request.entityId()) instanceof EntityMaid maid
                ? MaidBeamProbe.describe(MaidBeamSync.current(maid)) : MISSING;
        ClientPacketDistributor.sendToServer(new MaidBeamProbe.Reply(request.request(), beam));
    }
}
