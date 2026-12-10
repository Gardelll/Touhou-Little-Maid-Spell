package com.github.yimeng261.maidspell.dimension;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 在服务端主线程上分帧执行的任务队列：每个 tick 结束时用这一 tick 剩下的时间轮流推进各任务，
 * tick 已经超时也至少给 {@value #MIN_BUDGET_MS} 毫秒，任务才不会在卡顿时饿死。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public final class FramedWorkQueue {
    private static final long TICK_BUDGET_MS = 50L;
    private static final long MIN_BUDGET_MS = 10L;

    private static final List<Worker> WORKERS = new ArrayList<>();
    private static long tickStartMs;

    private FramedWorkQueue() {
    }

    public interface Worker {
        boolean hasWork();

        /**
         * 执行一小步。
         *
         * @return 这一步很便宜、可以紧接着再执行本任务的下一步时为 true；否则轮到下一个任务
         */
        boolean doWork();
    }

    /** 只在服务端主线程调用。 */
    public static void add(Worker worker) {
        WORKERS.add(worker);
    }

    @SubscribeEvent
    public static void onServerTickStart(ServerTickEvent.Pre event) {
        tickStartMs = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void onServerTickEnd(ServerTickEvent.Post event) {
        if (WORKERS.isEmpty()) {
            return;
        }
        long budget = Math.max(MIN_BUDGET_MS, TICK_BUDGET_MS - (System.currentTimeMillis() - tickStartMs));
        long deadline = System.currentTimeMillis() + budget;
        int index = 0;
        while (index < WORKERS.size() && System.currentTimeMillis() < deadline) {
            Worker worker = WORKERS.get(index);
            boolean again = worker.doWork();
            if (!worker.hasWork()) {
                WORKERS.remove(index);
            } else if (!again) {
                index++;
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        WORKERS.clear();
    }
}
