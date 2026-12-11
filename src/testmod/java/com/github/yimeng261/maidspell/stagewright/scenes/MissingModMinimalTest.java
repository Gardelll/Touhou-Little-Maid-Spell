package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.yimeng261.maidspell.stagewright.support.LootReach;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import net.minecraft.core.registries.Registries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.github.yimeng261.maidspell.stagewright.support.Checks.NS;

/**
 * 只装车万女仆（其余联动都不装）时的资源与内容：结构不再以联动模组为条件，已取消登记的结构不加载，女仆照常生成与驯服。
 * <p>这个类在缺模组的拓扑里加载，只能引用原版、NeoForge、车万女仆与本模组的通用类。
 */
@DisplayName("只装车万女仆时的资源与内容")
@Scene("tlms.minimal")
class MissingModMinimalTest {
    /** 数据里不带模组加载条件的结构与结构集，只装车万女仆时也要注册。 */
    private static final List<String> UNCONDITIONAL_STRUCTURES = List.of("elven_realm", "enchantress_footsteps_igloo",
            "enchantress_footsteps_mushroom_fields", "enchantress_footsteps_outpost", "fallen_sanctum", "relic_sanctum",
            "starwatch_tower", "stellar_endshore", "woods_perch", "enchantress_footsteps_oasis");
    private static final List<String> UNCONDITIONAL_STRUCTURE_SETS = List.of("elven_realm_set", "enchantress_footsteps_igloo",
            "enchantress_footsteps_mushroom_fields", "enchantress_footsteps_outpost", "fallen_sanctum_set",
            "relic_sanctum_set", "starwatch_tower_set", "stellar_endshore_set", "woods_perch", "enchantress_footsteps_oasis");
    /** 一向不依赖可选模组的结构。 */
    private static final List<String> BASE_STRUCTURES = List.of("hidden_retreat", "hidden_cherry_tree", "starfall_garden",
            "cherry_cabin", "enchantress_footsteps_basalt_forge", "enchantress_footsteps_crimson_cabin",
            "enchantress_footsteps_soulvalley_nook", "enchantress_footsteps_warped_perch");

    /** 隐世之境三类箱子能开出的物品（表里的条目，附魔之书由普通书经随机附魔得到）。 */
    private static final Map<String, Set<String>> RETREAT_CHEST_ITEMS = Map.of(
            "chests/hidden_hetreat_accessories", Set.of("touhou_little_maid:ultramarine_orb_elixir",
                    "touhou_little_maid:explosion_protect_bauble", "touhou_little_maid:fire_protect_bauble",
                    "touhou_little_maid:projectile_protect_bauble", "touhou_little_maid:magic_protect_bauble",
                    "touhou_little_maid:fall_protect_bauble", "touhou_little_maid:drown_protect_bauble",
                    "touhou_little_maid:nimble_fabric", "touhou_little_maid:item_magnet_bauble",
                    "touhou_little_maid:substitute_jizo", "minecraft:totem_of_undying"),
            "chests/hidden_hetreat_spell", Set.of("minecraft:paper", "minecraft:book", "minecraft:enchanted_book",
                    "minecraft:lapis_lazuli", "minecraft:experience_bottle"),
            "chests/hidden_hetreat_stuff", Set.of("minecraft:amethyst_shard", "minecraft:ender_pearl",
                    "minecraft:glowstone_dust", "minecraft:blaze_powder", "touhou_little_maid:power_point"));


    @DisplayName("精灵秘境用到的丛林神庙战利品表在不装 Spell Engine 时可达物品与快照一致")
    @Test
    void jungleTempleLootMatchesSnapshot(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> LootTest.checkTable(ctx, "elven_realm", LootTest.JUNGLE_TEMPLE));
    }

    @DisplayName("只装车万女仆时本模组的数据加载没有错误")
    @Test
    void noDataLoadErrors(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> MissingModFixtures.noDataLoadErrors(ctx, NS));
    }

    /** 没有 Curios 时梦云水晶仍是女仆饰品：戴上后第一次致死被救下。 */
    @DisplayName("没有 Curios 时梦云水晶仍是女仆饰品，戴上后第一次致死被救下")
    @Test
    void dreamCrystalWithoutCurios(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        DreamCrystalFixtures.reviveFirstDeath(Stage.flat(game, plot, reporter));
    }

    @DisplayName("只装车万女仆时，不带模组加载条件的结构与结构集都注册")
    @Test
    void unconditionalStructuresRegistered(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> structuresPresent(ctx, UNCONDITIONAL_STRUCTURES, UNCONDITIONAL_STRUCTURE_SETS));
    }

    @DisplayName("魔女足迹-墓园、阴阳祭坛、妖精女仆咖啡厅的结构、结构集与箱子战利品表都不加载")
    @Test
    void withdrawnStructuresNotRegistered(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> MissingModFixtures.withdrawnStructuresAbsent(ctx));
    }

    @DisplayName("不依赖可选模组的结构在只装车万女仆时仍然注册")
    @Test
    void baseStructuresRegistered(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> baseStructuresPresent(ctx));
    }

    @DisplayName("隐世之境三类箱子能开出物品，开出的都在清单内，不含旧联动模组的物品")
    @Test
    void retreatChestsRollListedItems(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> retreatChestsRollListedItems(ctx));
    }

    @DisplayName("原先带联动物品条目的战利品表照常加载，抽不出旧联动模组的物品")
    @Test
    void optionalItemTablesSkipAbsentItems(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> MissingModFixtures.optionalItemTables(ctx, Set.of("irons_spellbooks", "farmersdelight", "goety")));
    }

    @DisplayName("只装车万女仆时女仆照常生成并能被驯服")
    @Test
    void maidSpawnsAndTames(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.run(() -> maidTames(ctx));
    }

    private static void structuresPresent(Stage ctx, List<String> structures, List<String> sets) {
        List<String> absent = new ArrayList<>();
        structures.stream().filter(id -> !MissingModFixtures.has(ctx, Registries.STRUCTURE, id)).forEach(id -> absent.add("结构 " + id));
        sets.stream().filter(id -> !MissingModFixtures.has(ctx, Registries.STRUCTURE_SET, id)).forEach(id -> absent.add("结构集 " + id));
        ctx.check(absent).as("只装车万女仆时没有注册的结构").isEmpty();
    }

    private static void baseStructuresPresent(Stage ctx) {
        BASE_STRUCTURES.forEach(id -> ctx.check(MissingModFixtures.has(ctx, Registries.STRUCTURE, id)).as("结构 " + id + " 已注册").isTrue());
    }

    /** 隐世之境的饰品、墨水、法术材料三类箱子不是空的，开出的都在清单内。 */
    private static void retreatChestsRollListedItems(Stage ctx) {
        RETREAT_CHEST_ITEMS.forEach((table, allowed) -> {
            String id = NS + table;
            if (!LootReach.lootExists(ctx.server(), id)) {
                throw ctx.fail("战利品表 " + id + " 未加载");
            }
            Set<String> rolled = MissingModFixtures.rollChest(ctx, id, 200);
            Set<String> foreign = new TreeSet<>(rolled);
            foreign.removeAll(allowed);
            ctx.record(table, rolled);
            ctx.check(rolled).as(table + " 开 200 次的物品").isNotEmpty();
            ctx.check(foreign).as(table + " 里不在清单内的物品").isEmpty();
        });
    }

    private static void maidTames(Stage ctx) {
        EntityMaid maid = Actors.stillMaid(ctx, 0, 0, 0);
        ctx.check(maid.isAlive()).as("女仆已生成").isTrue();
        ctx.check(Players.tame(Owners.visitor(ctx, "TlmsMinimalOwner", 2, 0, 0), maid)).as("驯服女仆").isTrue();
    }
}
