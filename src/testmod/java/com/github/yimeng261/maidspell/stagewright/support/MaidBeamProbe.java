package com.github.yimeng261.maidspell.stagewright.support;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.github.yimeng261.maidspell.stagewright.client.MaidBeamClient;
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

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 让真实客户端回报它那一侧某只女仆同步到的 Ars Magica 光束状态，场景按玩家和请求编号匹配应答。 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public final class MaidBeamProbe {
    /** 客户端认为女仆没有光束 */
    public static final String NONE = "";

    private record Pending(UUID player, @Nullable String beam) { }
    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static int nextRequest;

    private MaidBeamProbe() { }

    public record Request(int request, int entityId) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "test_maid_beam_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::request, ByteBufCodecs.VAR_INT, Request::entityId, Request::new);
        @Override public Type<Request> type() { return TYPE; }
    }

    /** beam 是 {@link #describe} 的文本；{@link MaidBeamClient#MISSING} 表示客户端没有这只女仆 */
    public record Reply(int request, String beam) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "test_maid_beam_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reply::request, ByteBufCodecs.STRING_UTF8, Reply::beam, Reply::new);
        @Override public Type<Reply> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Request.TYPE, Request.CODEC,
                (request, context) -> context.enqueueWork(() -> MaidBeamClient.handle(request)));
        registrar.playToServer(Reply.TYPE, Reply.CODEC, (reply, context) -> context.enqueueWork(() -> {
            Pending pending = PENDING.get(reply.request());
            if (pending != null && pending.player().equals(context.player().getUUID())) {
                PENDING.put(reply.request(), new Pending(pending.player(), reply.beam()));
            }
        }));
    }

    /** 两端用同一种文本比对光束状态：十六进制颜色加依次连到的实体编号，没有光束时为空串。 */
    public static String describe(@Nullable MaidBeamSync.Beam beam) {
        return beam == null ? NONE : Integer.toHexString(beam.color()) + ":" + beam.targetIds();
    }

    /** 反复询问客户端，直到它回报 entityId 这只女仆的光束状态等于 expected（测试线程）。 */
    public static void await(Stage ctx, ServerPlayer player, int entityId, String expected, int ticks) {
        int request = ctx.get(() -> {
            int id = ++nextRequest;
            PENDING.put(id, new Pending(player.getUUID(), null));
            PacketDistributor.sendToPlayer(player, new Request(id, entityId));
            return id;
        });
        ctx.cleanup(() -> PENDING.remove(request));
        String label = expected.isEmpty() ? "客户端一侧的女仆没有光束" : "客户端一侧的女仆带着光束 " + expected;
        ctx.await(ticks, label, () -> {
            Pending pending = PENDING.get(request);
            if (pending.beam() == null) return false;
            ctx.record("clientMaidBeam", pending.beam());
            if (pending.beam().equals(expected)) return true;
            PENDING.put(request, new Pending(player.getUUID(), null));
            PacketDistributor.sendToPlayer(player, new Request(request, entityId));
            return false;
        });
    }
}
