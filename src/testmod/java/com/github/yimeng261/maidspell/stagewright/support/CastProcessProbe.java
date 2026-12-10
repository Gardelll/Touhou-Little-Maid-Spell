package com.github.yimeng261.maidspell.stagewright.support;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.stagewright.client.CastProcessClient;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 让真实客户端回报它那一侧某个实体正在施放的 Spell Engine 法术，场景按玩家和请求编号匹配应答。 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public final class CastProcessProbe {
    private record Pending(UUID player, String spellId) { }
    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static int nextRequest;

    private CastProcessProbe() { }

    public record Request(int request, int entityId) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "test_cast_process_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::request, ByteBufCodecs.VAR_INT, Request::entityId, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    /** spellId 为空串表示客户端认为实体没在施法；{@link CastProcessClient#MISSING} 表示客户端没有这个实体 */
    public record Reply(int request, String spellId) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "test_cast_process_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reply::request, ByteBufCodecs.STRING_UTF8, Reply::spellId, Reply::new);
        @Override public Type<Reply> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Request.TYPE, Request.CODEC,
                (request, context) -> context.enqueueWork(() -> CastProcessClient.handle(request)));
        registrar.playToServer(Reply.TYPE, Reply.CODEC, (reply, context) -> context.enqueueWork(() -> {
            Pending pending = PENDING.get(reply.request());
            if (pending != null && pending.player().equals(context.player().getUUID())) {
                PENDING.put(reply.request(), new Pending(pending.player(), reply.spellId()));
            }
        }));
    }

    /** 反复询问客户端，直到它回报 entityId 这个实体正在施放的法术等于 expected（测试线程）。 */
    public static void awaitSpell(Stage ctx, ServerPlayer player, int entityId, String expected, int ticks) {
        int request = ctx.get(() -> {
            int id = ++nextRequest;
            PENDING.put(id, new Pending(player.getUUID(), null));
            PacketDistributor.sendToPlayer(player, new Request(id, entityId));
            return id;
        });
        ctx.cleanup(() -> PENDING.remove(request));
        String label = expected.isEmpty() ? "客户端一侧的女仆不在施法" : "客户端一侧的女仆在施放 " + expected;
        ctx.await(ticks, label, () -> {
            Pending pending = PENDING.get(request);
            if (pending.spellId() == null) return false;
            ctx.record("clientCastProcess", pending.spellId());
            if (pending.spellId().equals(expected)) return true;
            PENDING.put(request, new Pending(player.getUUID(), null));
            PacketDistributor.sendToPlayer(player, new Request(request, entityId));
            return false;
        });
    }
}
