package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.yimeng261.maidspell.stagewright.data.LootSnapshots;
import com.github.yimeng261.maidspell.stagewright.support.Checks;
import com.github.yimeng261.maidspell.stagewright.support.LootReach;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 战利品表测试：每个结构一组表的可达集合与快照一致。
 */
@DisplayName("战利品表：可达物品")
@Scene("tlms")
class LootTest {
    /**
     * 快照里已不存在的分组：妖精女仆咖啡厅、阴阳祭坛与魔女足迹-墓园取消了登记，结构生物不再注册，
     * 它们的战利品表都不加载。快照是基准数据不改动，这里按分组名跳过。
     */
    private static final Set<String> WITHDRAWN_GROUPS = Set.of("fairy_maid_cafe", "yin_yang_altar",
            "enchantress_footsteps_graveyard", "entities");

    /** Spell Engine 会往这张原版表里加法术卷轴，它的可达物品放到不装 Spell Engine 的场景里比对。 */
    static final String JUNGLE_TEMPLE = "minecraft:chests/jungle_temple";

    /** 逐组检查：表已加载，可达物品与快照里仍然注册的物品一致；每项断言的说明里带表名。 */
    @DisplayName("每个结构的战利品表都已加载，可达物品与快照一致")
    @Test
    void tables(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> LootSnapshots.GROUPS.forEach((group, tables) -> {
            if (!WITHDRAWN_GROUPS.contains(group)) {
                checkTables(ctx, group, tables);
            }
        }));
    }

    private static void checkTables(Stage ctx, String group, List<String> tables) {
        for (String table : tables) {
            if (!table.equals(JUNGLE_TEMPLE)) {
                checkTable(ctx, group, table);
            }
        }
    }

    static void checkTable(Stage ctx, String group, String table) {
        MinecraftServer server = ctx.server();
        boolean exists = LootReach.lootExists(server, table);
        ctx.check(exists).as(group + " 的战利品表 " + table + " 已加载").isTrue();
        if (exists) {
            Checks.sameSet(ctx, table + " 可达物品", registered(LootSnapshots.REACHABLE.get(table)),
                    LootReach.reachable(server, table));
        }
    }

    /**
     * 快照里物品仍在注册表里的那部分：旧联动模组与已删除的物品连同它们的条目一起从表里拿掉了，
     * 不该再出现在可达集合里。键可能带 [spell=…]、[potion=…] 限定，判断时只看物品 ID。
     */
    private static Set<String> registered(Set<String> snapshot) {
        Set<String> out = new TreeSet<>();
        for (String key : snapshot) {
            int qualifier = key.indexOf('[');
            Identifier item = Identifier.tryParse(qualifier < 0 ? key : key.substring(0, qualifier));
            if (item != null && BuiltInRegistries.ITEM.containsKey(item)) {
                out.add(key);
            }
        }
        return out;
    }
}
