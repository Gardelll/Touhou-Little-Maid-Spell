package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.yimeng261.maidspell.dimension.TheRetreatDimension;
import com.github.yimeng261.maidspell.stagewright.client.ClientSide;
import com.github.yimeng261.maidspell.stagewright.client.TravelersTitlesClient;
import com.github.yimeng261.maidspell.stagewright.client.TravelersTitlesClient.Slot;
import com.github.yimeng261.maidspell.stagewright.client.TravelersTitlesClient.Title;
import com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.Found;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.stagewright.support.Worldgen;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.BELLS;
import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.HIDDEN_RETREAT;
import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.enterFromOverworld;
import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.enterRetreat;
import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.holdBells;
import static com.github.yimeng261.maidspell.stagewright.scenes.RetreatFixtures.locate;

/**
 * 装着 Traveler's Titles 时（集成服，私人维度模式）：进入按玩家 UUID 命名的私人归隐之地显示的是归隐之地的维度标题，
 * 进入隐世之境显示结构标题，离开后再进入会再显示一次。
 * <p>测试按 {@link Order} 顺序运行并共享宿主玩家的私人维度。
 */
@Scene("tlms.travelersTitles")
@ResourceLock(Players.HOST_PLAYER)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Traveler's Titles 联动")
class TravelersTitlesTest {
    private static final String RETREAT_TITLE = "travelerstitles.touhou_little_maid_spell.the_retreat";
    private static final String HIDDEN_RETREAT_TITLE = "travelerstitles.structure.touhou_little_maid_spell.hidden_retreat";
    /** 等标题出现的上限：服务端在玩家换区块时立即查结构，停在原区块时每 20 刻查一次。 */
    private static final int TITLE_TICKS = 200;
    /** 离开结构后等服务端查到"不在结构里"并通知客户端。 */
    private static final int LEAVE_TICKS = 40;
    /** 结构外的观察点比结构包围盒顶面高出的格数。 */
    private static final int ABOVE_STRUCTURE = 8;

    /** 私人归隐之地的维度编号带玩家 UUID，标题仍按共享归隐之地的键显示，不是 Traveler's Titles 找不到键时的 "???"。 */
    @DisplayName("进入私人归隐之地时 Traveler's Titles 显示归隐之地的维度标题")
    @Test
    @Order(1)
    @Requires(Requires.Capability.CLIENT)
    void retreatDimensionTitle(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.check(ModList.get().isLoaded("travelerstitles")).as("本场景装着 Traveler's Titles").isTrue();
        ServerPlayer host = Players.host(ctx, player);
        holdBells(ctx, host, BELLS);
        RetreatFixtures.toOverworldNearOrigin(ctx, host);
        ClientSide.run(ctx, () -> TravelersTitlesClient.clear(Slot.DIMENSION));
        enterFromOverworld(ctx, host);
        List<String> seen = new ArrayList<>();
        Title title = awaitTitle(ctx, Slot.DIMENSION, RETREAT_TITLE, seen);
        String dimension = ClientSide.call(ctx, TravelersTitlesClient::dimension);
        ctx.record("dimension", dimension);
        ctx.record("dimensionTitlesSeen", seen.toString());
        ctx.check(ctx.get(() -> TheRetreatDimension.isPrivateRetreatDimension(host.level().dimension().identifier())))
                .as("进入的是按玩家 UUID 命名的私人归隐之地（" + dimension + "）").isTrue();
        ctx.check(title != null).as("维度标题按归隐之地的键显示（见到的标题：" + seen + "）").isTrue();
        if (title != null) {
            ctx.check(title.text()).as("维度标题的文字")
                    .isEqualTo(ClientSide.call(ctx, () -> TravelersTitlesClient.translation(RETREAT_TITLE)));
        }
    }

    /** 结构标题显示在 Traveler's Titles 的生物群系标题位上，颜色取语言文件里该结构的颜色。 */
    @DisplayName("进入隐世之境时显示结构标题，离开后再进入会再显示一次")
    @Test
    @Order(2)
    @Requires(Requires.Capability.CLIENT)
    void hiddenRetreatStructureTitle(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        holdBells(ctx, host, BELLS);
        enterRetreat(ctx, host);
        Found found = locate(ctx, host);
        if (found == null) {
            return;
        }
        ServerLevel level = ctx.get(host::level);
        ChunkPos chunk = new ChunkPos(found.x() >> 4, found.z() >> 4);
        CompletableFuture<StructureStart> pending = ctx.get(() -> {
            Structure structure = Worldgen.structure(level, HIDDEN_RETREAT).value();
            return Worldgen.startAt(level, structure, chunk);
        });
        ctx.await(600, "隐世之境起点生成", pending::isDone);
        StructureStart start = pending.exceptionally(error -> null).join();
        ctx.check(start != null).as("找到的坐标所在区块 " + chunk + " 有隐世之境起点").isTrue();
        if (start == null) {
            return;
        }
        BlockPos inside = start.getPieces().getFirst().getBoundingBox().getCenter();
        BoundingBox whole = start.getBoundingBox();
        BlockPos outside = new BlockPos(inside.getX(), whole.maxY() + ABOVE_STRUCTURE, inside.getZ());
        // 观察点可能在墙体里或半空，旁观模式下不窒息也不下落
        ctx.run(() -> host.setGameMode(GameType.SPECTATOR));

        String expectedText = ClientSide.call(ctx, () -> TravelersTitlesClient.translation(HIDDEN_RETREAT_TITLE));
        String expectedColor = ClientSide.call(ctx, () -> TravelersTitlesClient.translation(HIDDEN_RETREAT_TITLE + ".color"));
        ctx.check(expectedText != null && expectedColor != null).as("客户端语言里有隐世之境的标题与颜色").isTrue();
        for (String visit : List.of("第一次进入", "离开后再次进入")) {
            moveTo(ctx, host, level, outside);
            ctx.ticks(LEAVE_TICKS);
            ClientSide.run(ctx, () -> TravelersTitlesClient.clear(Slot.BIOME));
            moveTo(ctx, host, level, inside);
            List<String> seen = new ArrayList<>();
            Title title = awaitTitle(ctx, Slot.BIOME, HIDDEN_RETREAT_TITLE, seen);
            ctx.record(visit + "见到的标题", seen.toString());
            ctx.check(title != null).as(visit + "隐世之境时显示结构标题（见到的标题：" + seen + "）").isTrue();
            if (title != null && expectedColor != null) {
                ctx.check(title.text()).as(visit + "时结构标题的文字").isEqualTo(expectedText);
                ctx.check(Integer.toHexString(title.color())).as(visit + "时结构标题的颜色").isEqualTo(expectedColor);
            }
        }
    }

    // ---- 工具 ----

    private static void moveTo(Stage ctx, ServerPlayer player, ServerLevel level, BlockPos pos) {
        ctx.run(() -> player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, Set.of(), 0, 0, false));
        Players.settled(ctx, player);
    }

    /**
     * 每刻读一次标题位，直到它正在显示 key 的标题并返回；{@link #TITLE_TICKS} 刻内没有等到时返回 null。
     * 期间见到的其它标题记进 seen（测试线程）。
     */
    private static Title awaitTitle(Stage ctx, Slot slot, String key, List<String> seen) {
        int deadline = ctx.tick() + TITLE_TICKS;
        while (true) {
            Title title = ClientSide.call(ctx, () -> TravelersTitlesClient.read(slot));
            String shown = title.key() != null ? title.key() : title.text();
            if (title.timer() > 0 && shown != null && !seen.contains(shown)) {
                seen.add(shown);
            }
            if (title.showing(key)) {
                return title;
            }
            if (ctx.tick() >= deadline) {
                return null;
            }
            ctx.ticks(1);
        }
    }
}
