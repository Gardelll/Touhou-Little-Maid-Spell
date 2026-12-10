package com.github.yimeng261.maidspell.dimension;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.TicketType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 归隐之地用到的区块票据类型；都只在内存里，不随存档保存，崩溃或被强杀也不会残留。 */
public final class RetreatTickets {
    public static final DeferredRegister<TicketType> TICKET_TYPES =
            DeferredRegister.create(Registries.TICKET_TYPE, MaidSpellMod.MOD_ID);

    private static final int LOAD_AND_SIMULATE = TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION;

    /** 搜到结构后加载结构起点周围区块，60 秒到期自动释放。 */
    public static final DeferredHolder<TicketType, TicketType> STRUCTURE =
            TICKET_TYPES.register("retreat_structure", () -> new TicketType(60 * 20L, LOAD_AND_SIMULATE));

    /** 拓境任务期间保持源结构与落点区块加载，任务结束时由任务自己释放。 */
    public static final DeferredHolder<TicketType, TicketType> IMPRINT =
            TICKET_TYPES.register("retreat_imprint", () -> new TicketType(TicketType.NO_TIMEOUT, LOAD_AND_SIMULATE));

    private RetreatTickets() {
    }
}
