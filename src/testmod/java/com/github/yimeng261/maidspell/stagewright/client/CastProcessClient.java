package com.github.yimeng261.maidspell.stagewright.client;

import com.github.yimeng261.maidspell.stagewright.support.CastProcessProbe;
import com.github.yimeng261.maidspell.stagewright.support.SpellEngineProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class CastProcessClient {
    /** 客户端世界里没有被问到的实体 */
    public static final String MISSING = "<missing>";

    private CastProcessClient() { }

    public static void handle(CastProcessProbe.Request request) {
        var level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(request.entityId());
        String spellId = entity == null ? MISSING : SpellEngineProbe.castingSpellId(entity);
        ClientPacketDistributor.sendToServer(new CastProcessProbe.Reply(request.request(), spellId));
    }
}
