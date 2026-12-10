package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.yimeng261.maidspell.stagewright.support.LootReach;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.stagewright.support.Logs;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static com.github.yimeng261.maidspell.stagewright.support.Checks.NS;

/**
 * 只装车万女仆的拓扑与默认模组组合共用的检查。
 * <p>这个类在缺模组的拓扑里加载，只能引用原版、NeoForge、车万女仆与本模组的通用类。
 */
final class MissingModFixtures {
    /** 原先带联动模组物品条目的箱子：联动条目已从表里拿掉，剩下的条目要保证整张表仍然可用。 */
    private static final List<String> OPTIONAL_ITEM_TABLES = List.of("chests/cherry_cabin_food_1",
            "chests/cherry_cabin_food_2", "chests/cherry_cabin_food_3", "chests/cherry_cabin_asset_without_iss",
            "chests/enchantress_footsteps_nether_1", "chests/enchantress_footsteps_nether_2",
            "chests/enchantress_footsteps_nether_3", "chests/enchantress_footsteps_nether_4");

    /** 魔女足迹-墓园、阴阳祭坛、妖精女仆咖啡厅。 */
    private static final List<String> WITHDRAWN_STRUCTURES = List.of("enchantress_footsteps_graveyard",
            "yin_yang_altar", "fairy_maid_cafe");
    private static final List<String> WITHDRAWN_STRUCTURE_SETS = List.of("enchantress_footsteps_graveyard",
            "yin_yang_altar_set", "fairy_maid_cafe_set");
    private static final List<String> WITHDRAWN_LOOT_TABLES = List.of("chests/fairy_maid_cafe_asset",
            "chests/fairy_maid_cafe_dessert", "chests/fairy_maid_cafe_drink", "chests/fairy_maid_cafe_ingredient",
            "chests/goety_maid_altar_chest");

    private MissingModFixtures() {
    }

    /** 本次启动的日志里没有本模组数据包条目（战利品表、标签、配方、结构）的解析报错。 */
    static void noDataLoadErrors(Stage ctx, String namespace) {
        List<String> problems = Logs.problems(namespace, Logs.DATA_LOAD_ERRORS);
        if (problems == null) {
            throw ctx.fail("读不到 " + Logs.path());
        }
        ctx.check(problems).as(Logs.path() + " 里本模组数据的解析报错").isEmpty();
    }

    static <T> boolean has(Stage ctx, ResourceKey<Registry<T>> registry, String id) {
        return ctx.server().registryAccess().lookupOrThrow(registry).containsKey(Identifier.parse(NS + id));
    }


    /** 这些战利品表都已加载并能抽出物品，且抽不出给定命名空间（不存在的联动模组）的物品。 */
    static void optionalItemTables(Stage ctx, Set<String> absentNamespaces) {
        for (String table : OPTIONAL_ITEM_TABLES) {
            String id = NS + table;
            if (!LootReach.lootExists(ctx.server(), id)) {
                throw ctx.fail("战利品表 " + id + " 未加载");
            }
            Set<String> rolled = rollChest(ctx, id, 200);
            ctx.record(table, rolled);
            ctx.check(rolled).as(table + " 开 200 次的物品").isNotEmpty();
            ctx.check(rolled.stream().filter(item -> absentNamespaces.contains(item.substring(0, item.indexOf(':')))).toList())
                    .as(table + " 里缺席模组的物品").isEmpty();
        }
    }

    /** 主体由旧联动模组方块搭成、已取消登记的结构：结构、结构集与专属箱子战利品表都不加载。 */
    static void withdrawnStructuresAbsent(Stage ctx) {
        List<String> present = new java.util.ArrayList<>();
        WITHDRAWN_STRUCTURES.stream().filter(id -> has(ctx, Registries.STRUCTURE, id)).forEach(id -> present.add("结构 " + id));
        WITHDRAWN_STRUCTURE_SETS.stream().filter(id -> has(ctx, Registries.STRUCTURE_SET, id)).forEach(id -> present.add("结构集 " + id));
        WITHDRAWN_LOOT_TABLES.stream().filter(id -> LootReach.lootExists(ctx.server(), NS + id)).forEach(id -> present.add("战利品表 " + id));
        ctx.check(present).as("已取消登记却仍然加载的内容").isEmpty();
    }

    static Set<String> rollChest(Stage ctx, String id, int rolls) {
        var pos = ctx.rel(0, 0, 0);
        var previous = ctx.level().getBlockState(pos);
        ctx.level().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        ctx.cleanup(() -> ctx.level().setBlockAndUpdate(pos, previous));
        var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity) ctx.level().getBlockEntity(pos);
        var table = ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(id));
        Set<String> items = new TreeSet<>();
        for (int roll = 1; roll <= rolls; roll++) {
            chest.clearContent();
            chest.setLootTable(table, roll);
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                if (!stack.isEmpty()) items.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
        return items;
    }
}
