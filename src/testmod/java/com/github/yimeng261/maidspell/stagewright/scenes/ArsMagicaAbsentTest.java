package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.compat.MaidSpellAllyResolver;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/** 不装 Ars Magica: Legacy 时本模组照常工作：适配器不登记，友方判定不去碰它的类。 */
@DisplayName("不装 Ars Magica: Legacy 时本模组照常加载")
@Scene("tlms.minimal")
class ArsMagicaAbsentTest {
    private static final String ARS_MAGICA = "arsmagicalegacy";

    @DisplayName("本模组已加载，没有 Ars Magica: Legacy 的法术提供者")
    @Test
    void providerNotRegistered(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> {
            ctx.check(ModList.get().isLoaded(ARS_MAGICA)).as("本场景装了 Ars Magica: Legacy").isFalse();
            ctx.check(ModList.get().isLoaded(MaidSpellMod.MOD_ID)).as("本模组已加载").isTrue();
            ctx.check(SpellBookManager.getProvider(ARS_MAGICA)).as("Ars Magica: Legacy 的法术提供者").isNull();
            ctx.check(SpellBookManager.getLoadedMods()).as("已登记的法术提供者").doesNotContain(ARS_MAGICA);
        });
    }

    /** 召唤物的主人桥接表对任何生物都会被问到，模组不在时必须整张表停用。 */
    @DisplayName("友方判定照常：女仆与主人是友方，与野生僵尸不是")
    @Test
    void allyResolutionWorks(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.run(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsArsAbsentOwner", 0, 0, 4);
            EntityMaid maid = Owners.maid(ctx, owner, 0, 0, 0);
            Mob zombie = Actors.spawn(ctx, "minecraft:zombie", 4, 0, 0, true);
            ctx.check(MaidSpellAllyResolver.areFriendly(maid, owner)).as("女仆与主人是友方").isTrue();
            ctx.check(MaidSpellAllyResolver.areFriendly(maid, zombie)).as("女仆与野生僵尸是友方").isFalse();
            ctx.check(MaidSpellAllyResolver.areFriendly(zombie, owner)).as("野生僵尸与玩家是友方").isFalse();
        });
    }
}
