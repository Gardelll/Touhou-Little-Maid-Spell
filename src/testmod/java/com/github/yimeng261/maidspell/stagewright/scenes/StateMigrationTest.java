package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.event.FestivalGreetingData;
import com.github.yimeng261.maidspell.item.MaidSpellDataComponents;
import com.github.yimeng261.maidspell.player.AnchorPendingChangeData;
import com.github.yimeng261.maidspell.player.ChunkLoadingData;
import com.github.yimeng261.maidspell.spell.manager.AllianceManager;
import com.github.yimeng261.maidspell.stagewright.support.BaubleRecords;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Maids;
import com.github.yimeng261.maidspell.stagewright.support.Reflect;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.utils.LegacyNbtSavedData;
import com.github.yimeng261.maidspell.utils.PortableTimerMath;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.github.yimeng261.maidspell.stagewright.support.Checks.NS;

/**
 * 旧状态迁移与配置：旧版结盟队伍的清理、配置项、春归计时改用主世界时间及旧物品计时迁移。
 */
@DisplayName("旧状态迁移与配置")
@Scene("tlms")
class StateMigrationTest {
    private static final String SPRING_BLOOM = NS + "spring_bloom_return";
    private static final int MIGRATION_GRACE = 20;

    private static long now(Stage ctx) {
        return PortableTimerMath.overworldGameTime(ctx.server());
    }

    // ---- 结盟与配置 ----

    /** 以 maidspell_alliance_ 开头的旧队伍都被删掉，玩家自己建的队伍不动。 */
    @DisplayName("清掉 maidspell_alliance_ 开头的旧结盟队伍，玩家自建的队伍不动")
    @Test
    void allianceTeamsRemoved(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> {
            Scoreboard scoreboard = ctx.server().getScoreboard();
            List<String> legacy = List.of("maidspell_alliance_0badf00d", "maidspell_alliance_deadbeef");
            for (String name : legacy) {
                if (scoreboard.getPlayerTeam(name) == null) {
                    scoreboard.addPlayerTeam(name);
                }
            }
            PlayerTeam own = scoreboard.getPlayerTeam("tlms_player_team");
            PlayerTeam kept = own != null ? own : scoreboard.addPlayerTeam("tlms_player_team");
            ctx.cleanup(() -> scoreboard.removePlayerTeam(kept));
            AllianceManager.cleanupLegacyTeams(ctx.server());
            ctx.check(legacy.stream().filter(name -> scoreboard.getPlayerTeam(name) != null).toList()).as("清理后仍在的旧队伍").isEmpty();
            ctx.check(scoreboard.getPlayerTeam("tlms_player_team")).as("玩家自建的队伍").isNotNull();
        });
    }

    /** 新生成的归隐之地配置文件里没有 autoAllianceEnabled。 */
    @DisplayName("新生成的归隐之地配置文件里没有 autoAllianceEnabled 配置项")
    @Test
    void autoAllianceRemoved(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        Path file = ctx.server().getServerDirectory().resolve("config")
                .resolve(MaidSpellMod.MOD_ID).resolve("retreat.toml");
        try {
            String text = Files.readString(file);
            ctx.check(text.contains("autoAllianceEnabled")).as(file + " 里有 autoAllianceEnabled").isFalse();
            ctx.check(text.contains("retreatRecordRetentionDays")).as(file + " 里有 retreatRecordRetentionDays").isTrue();
        } catch (IOException e) {
            throw ctx.fail("读不到归隐之地配置文件 " + file + ": " + e.getMessage());
        }
    }

    /** retreatRecordRetentionDays 默认 0（不清理）。 */
    @DisplayName("归隐记录保留天数默认为 0，即不清理")
    @Test
    void retreatRecordRetentionDaysDefault(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.check(Config.retreatRecordRetentionDays).as("retreatRecordRetentionDays 当前值").isEqualTo(0);
    }

    // ---- 春归 ----

    /** 层数按主世界时间到期消失。 */
    @DisplayName("春花-返的层数按主世界时间到期消失")
    @Test
    void stacksExpire(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        EntityMaid maid = ctx.get(() -> {
            EntityMaid spawned = Actors.sittingMaid(ctx, 0, 0, 0);
            ItemStack stack = Actors.equipBauble(spawned, SPRING_BLOOM);
            stack.set(MaidSpellDataComponents.SPRING_BLOOM_RETURN_CLOCK_VERSION.get(), 1);
            stack.set(MaidSpellDataComponents.SPRING_BLOOM_RETURN_EXPIRIES.get(), List.of(now(ctx) + 5));
            return spawned;
        });
        ctx.ticks(15);
        ctx.run(() -> {
            BaubleRecords.castSpringBloom(maid);
            List<Long> expiries = BaubleRecords.springBloomExpiries(maid);
            ctx.check(expiries.stream().filter(expiry -> expiry <= now(ctx)).toList()).as("到期后仍在的层").isEmpty();
        });
    }

    /** 下界里施法：层数的到期时间是主世界时间 + 持续时间，不会立即过期也不会永不过期。 */
    @DisplayName("下界施法时春花-返层数的到期时间按主世界时间计算")
    @Test
    void timersUseOverworldClockInNether(Game game, @Plot.In("minecraft:the_nether") Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        EntityMaid maid = ctx.get(() -> {
            EntityMaid spawned = Actors.sittingMaid(ctx, 0, 0, 0);
            Actors.equipBauble(spawned, SPRING_BLOOM);
            return spawned;
        });
        ctx.ticks(2);
        ctx.run(() -> {
            long at = now(ctx);
            BaubleRecords.castSpringBloom(maid);
            ctx.check(BaubleRecords.springBloomExpiries(maid)).as("下界施法后的层数到期时间")
                    .isEqualTo(List.of(at + Config.springBloomReturnStackDurationTicks));
        });
    }

    /**
     * 旧物品（没有时钟版本号、按所在维度时间记录）：层数和冷却大致保留（剩余时间最多多出迁移余量），
     * 不会变成永久冷却，也不会一次性清空。
     */
    @DisplayName("旧春花-返物品的层数和冷却迁移后大致保留，不变成永久冷却也不被清空")
    @Test
    void legacyTimersMigrate(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        record Rig(EntityMaid maid, ItemStack worn) { }
        Rig rig = ctx.get(() -> {
            EntityMaid maid = Actors.sittingMaid(ctx, 0, 0, 0);
            long local = maid.level().getGameTime();
            ItemStack stack = Actors.stack(SPRING_BLOOM);
            stack.set(MaidSpellDataComponents.SPRING_BLOOM_RETURN_EXPIRIES.get(), List.of(local + 200, local + 300));
            stack.set(MaidSpellDataComponents.SPRING_BLOOM_RETURN_TRIGGER_COOLDOWN_UNTIL.get(), local + 10_000_000L);
            com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil.setStackInSlot(maid.getMaidBauble(), 0, stack);
            return new Rig(maid, Maids.bauble(maid, 0));
        });
        ctx.ticks(2);
        ctx.run(() -> {
            ItemStack worn = rig.worn();
            long now = now(ctx);
            BaubleRecords.castSpringBloom(rig.maid());
            List<Long> expiries = BaubleRecords.springBloomExpiries(rig.maid());
            ctx.record("expiries", expiries);
            ctx.check(worn.get(MaidSpellDataComponents.SPRING_BLOOM_RETURN_CLOCK_VERSION.get())).as("迁移后的时钟版本").isEqualTo(1);
            ctx.check(expiries.size()).as("迁移后保留的层数（施法冷却内不新增）").isBetween(2, 3);
            ctx.check(expiries.stream().allMatch(expiry -> expiry > now
                    && expiry <= now + Config.springBloomReturnStackDurationTicks + MIGRATION_GRACE)).as("迁移后各层剩余时间合理").isTrue();
            Long trigger = worn.get(MaidSpellDataComponents.SPRING_BLOOM_RETURN_TRIGGER_COOLDOWN_UNTIL.get());
            ctx.check(trigger == null || trigger - now <= Config.springBloomReturnTriggerCooldownTicks + MIGRATION_GRACE)
                    .as("迁移后的触发冷却不超过一次冷却时长（" + trigger + "）").isTrue();
        });
    }

    /** 春归交给另一只在下界的女仆后重新装备：层数与到期时间不变。 */
    @DisplayName("春花-返交给下界的另一只女仆重新装备后，层数与到期时间不变")
    @Test
    void timersFollowItemAcrossMaids(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        EntityMaid first = ctx.get(() -> {
            EntityMaid spawned = Actors.sittingMaid(ctx, 0, 0, 0);
            Actors.equipBauble(spawned, SPRING_BLOOM);
            return spawned;
        });
        ctx.ticks(2);
        record Moved(List<Long> before, EntityMaid inNether) { }
        Moved moved = ctx.get(() -> {
            BaubleRecords.castSpringBloom(first);
            List<Long> before = BaubleRecords.springBloomExpiries(first);
            ItemStack item = Maids.takeOff(first, 0);
            ServerLevel nether = ctx.server().getLevel(Level.NETHER);
            EntityMaid second = Actors.sittingMaid(ctx, 2, 0, 0);
            EntityMaid inNether = (EntityMaid) Maids.copyToDimension(ctx, second, nether, new Vec3(0.5, 64, 0.5));
            ctx.check(inNether).as("传送到下界的女仆").isNotNull();
            if (inNether != null) {
                Maids.putOn(inNether, 0, item);
            }
            return new Moved(before, inNether);
        });
        if (moved.inNether() == null) {
            return;
        }
        ctx.ticks(5);
        ctx.run(() -> ctx.check(BaubleRecords.springBloomExpiries(moved.inNether())).as("换女仆、换维度后的层").isEqualTo(moved.before()));
    }

    // ---- 旧位置的存档数据 ----

    /** 1.21.1 的存档数据版本号，旧文件外层带着它。 */
    private static final int LEGACY_DATA_VERSION = 3955;

    @DisplayName("旧位置的节日祝福记录读入后记录还在，文件搬到新位置")
    @Test
    void festivalGreetingsAdoptedFromLegacyFile(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        UUID player = UUID.nameUUIDFromBytes("TlmsLegacyGreetingPlayer".getBytes());
        CompoundTag playerTag = new CompoundTag();
        // 旧版用四个整数的数组存 UUID
        playerTag.putIntArray("UUID", UUIDUtil.uuidToIntArray(player));
        CompoundTag festivals = new CompoundTag();
        festivals.putIntArray("spring_festival", new int[]{2025, 2026});
        playerTag.put("Festivals", festivals);
        ListTag players = new ListTag();
        players.add(playerTag);
        CompoundTag legacy = new CompoundTag();
        legacy.put("Players", players);
        ctx.run(() -> adoptLegacyFile(ctx, FestivalGreetingData.class, "maidspell_festival_greetings", legacy,
                FestivalGreetingData::get, data -> {
                    ctx.check(data.hasReceivedGreeting(player, "spring_festival", 2025)).as("旧记录里 2025 年的祝福").isTrue();
                    ctx.check(data.hasReceivedGreeting(player, "spring_festival", 2026)).as("旧记录里 2026 年的祝福").isTrue();
                    ctx.check(data.hasReceivedGreeting(player, "spring_festival", 2024)).as("旧记录里没有的年份").isFalse();
                }));
    }

    @DisplayName("旧位置的锚定待变更记录读入后记录还在，文件搬到新位置")
    @Test
    void anchorPendingChangesAdoptedFromLegacyFile(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        UUID owner = UUID.nameUUIDFromBytes("TlmsLegacyAnchorOwner".getBytes());
        UUID removed = UUID.nameUUIDFromBytes("TlmsLegacyAnchorRemovedMaid".getBytes());
        UUID moved = UUID.nameUUIDFromBytes("TlmsLegacyAnchorMovedMaid".getBytes());
        CompoundTag position = new CompoundTag();
        position.putString("levelKey", "minecraft:the_nether");
        position.putInt("chunkX", 3);
        position.putInt("chunkZ", -4);
        CompoundTag maids = new CompoundTag();
        maids.put(removed.toString(), new CompoundTag());
        maids.put(moved.toString(), position);
        CompoundTag changes = new CompoundTag();
        changes.put(owner.toString(), maids);
        CompoundTag legacy = new CompoundTag();
        legacy.put("Changes", changes);
        ctx.run(() -> adoptLegacyFile(ctx, AnchorPendingChangeData.class,
                MaidSpellMod.MOD_ID + "_anchor_pending_removals", legacy, AnchorPendingChangeData::get, data -> {
                    Map<UUID, Map<UUID, Optional<ChunkLoadingData.LevelAndChunkPos>>> read = new HashMap<>();
                    data.forEach((key, value) -> read.put(key, new HashMap<>(value)));
                    ctx.check(read).as("旧文件里的待变更").isEqualTo(Map.of(owner, Map.of(
                            removed, Optional.empty(),
                            moved, Optional.of(new ChunkLoadingData.LevelAndChunkPos(Level.NETHER, 3, -4)))));
                }));
    }

    /**
     * 在主世界的旧数据目录放一份 1.21 写法的文件（外层是 data 与 DataVersion），让这份数据重新从盘上读一次：
     * 内容交给 {@code checks}，旧文件应已搬到新位置。结束时把内存里与盘上原有的数据都放回去。在服务端线程里一口气做完。
     */
    private static <T extends SavedData> void adoptLegacyFile(Stage ctx, Class<T> dataClass, String legacyName,
                                                              CompoundTag legacyData,
                                                              Function<MinecraftServer, T> getter, Consumer<T> checks) {
        MinecraftServer server = ctx.server();
        ServerLevel overworld = server.overworld();
        SavedDataType<T> type = Reflect.field(null, dataClass, "TYPE");
        Map<SavedDataType<?>, Optional<SavedData>> cache =
                Reflect.field(overworld.getDataStorage(), SavedDataStorage.class, "cache");
        Path current = LegacyNbtSavedData.file(overworld, type);
        Path aside = current.resolveSibling(current.getFileName() + ".aside");
        Path legacyFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(legacyName + ".dat");
        boolean hadCached = cache.containsKey(type);
        Optional<SavedData> cached = cache.remove(type);
        try {
            if (Files.exists(current)) {
                Files.move(current, aside);
            }
            CompoundTag root = new CompoundTag();
            root.put("data", legacyData);
            root.putInt("DataVersion", LEGACY_DATA_VERSION);
            Files.createDirectories(legacyFile.getParent());
            NbtIo.writeCompressed(root, legacyFile);

            T loaded = getter.apply(server);
            checks.accept(loaded);
            ctx.check(Files.exists(legacyFile)).as("读入后旧位置 " + legacyFile + " 仍有文件").isFalse();
            ctx.check(Files.exists(current)).as("读入后新位置 " + current + " 有文件").isTrue();
        } catch (IOException e) {
            throw new IllegalStateException("布置旧存档数据文件失败", e);
        } finally {
            if (hadCached) {
                cache.put(type, cached);
            } else {
                cache.remove(type);
            }
            try {
                Files.deleteIfExists(legacyFile);
                Files.deleteIfExists(current);
                if (Files.exists(aside)) {
                    Files.move(aside, current);
                }
            } catch (IOException e) {
                throw new IllegalStateException("还原存档数据文件失败", e);
            }
        }
    }
}
