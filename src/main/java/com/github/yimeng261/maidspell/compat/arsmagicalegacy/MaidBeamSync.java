package com.github.yimeng261.maidspell.compat.arsmagicalegacy;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 女仆持续施放 Ars Magica: Legacy 光束或锁链时的同步通道：服务端把光束的颜色与指向的实体写进数据附件，
 * 由 NeoForge 发给追踪女仆的客户端，客户端据此补画光束。
 * <p>
 * 本类不引用 Ars Magica，附件类型无论是否安装它都注册，两端的注册表才一致。
 */
public final class MaidBeamSync {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MaidSpellMod.MOD_ID);

    /** 不落盘：光束只在施法期间有意义，重新加载的女仆从空闲开始 */
    private static final DeferredHolder<AttachmentType<?>, AttachmentType<Beam>> BEAM =
            ATTACHMENT_TYPES.register("ars_magica_beam",
                    () -> AttachmentType.builder(() -> Beam.NONE).sync(Beam.STREAM_CODEC).build());

    private MaidBeamSync() {
    }

    /**
     * 一道正在施放的光束。
     *
     * @param color     不透明的颜色，取自法术当前形状组的颜色设置
     * @param targetIds 光束依次连到的实体的网络编号：第一个是女仆瞄准的目标，其后是锁链顺次跳到的实体
     */
    public record Beam(int color, List<Integer> targetIds) {
        static final Beam NONE = new Beam(0, List.of());
        static final StreamCodec<ByteBuf, Beam> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, Beam::color,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), Beam::targetIds,
                Beam::new);

        public Beam {
            targetIds = List.copyOf(targetIds);
        }
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }

    /** 服务端声明女仆当前的光束，内容没变时不重发；传 null 表示没有光束 */
    public static void declare(EntityMaid maid, @Nullable Beam beam) {
        if (beam == null || beam.targetIds().isEmpty()) {
            if (maid.hasData(BEAM)) {
                maid.removeData(BEAM);
            }
        } else if (!beam.equals(maid.getExistingDataOrNull(BEAM))) {
            maid.setData(BEAM, beam);
        }
    }

    /** 当前同步到的光束，没有时为 null；不会为女仆创建附件 */
    @Nullable
    public static Beam current(EntityMaid maid) {
        Beam beam = maid.getExistingDataOrNull(BEAM);
        return beam == null || beam.targetIds().isEmpty() ? null : beam;
    }
}
