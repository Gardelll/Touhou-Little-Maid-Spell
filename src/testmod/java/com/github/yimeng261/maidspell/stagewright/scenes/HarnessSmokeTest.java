package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.compat.MaidSpellAllyResolver;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.SpellFixtures;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.task.SpellCombatFarTask;
import com.github.yimeng261.maidspell.task.SpellCombatMeleeTask;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.parallel.ResourceLock;

/**
 * 每个场景各跑一遍的最小检查：模组加载、法术战斗任务注册、测试辅助类能生成女仆和玩家并归到主人名下。
 * 它失败时，问题在运行环境、场景配置或辅助类，不在被测功能。
 */
@DisplayName("测试底座：每个场景下模组加载、任务注册与辅助类可用")
@Scene({"tlms", "tlms.minimal", "tlms.integrated", "tlms.integratedShared", "tlms.withClient",
        "tlms.arsmagica", "tlms.spellEngine", "tlms.spellEngineClient", "tlms.travelersTitles", "tlms.minimalClient"})
@ResourceLock(Players.HOST_PLAYER)
class HarnessSmokeTest {
    @DisplayName("本模组已加载，近战与远程两个法术战斗任务都注册到了车万女仆")
    @Test
    void modLoadedAndTasksRegistered(Game game, Plot plot, TestReporter reporter) {
        Stage ctx = Stage.sky(game, plot, reporter);
        ctx.run(() -> {
            ctx.check(ModList.get().isLoaded(MaidSpellMod.MOD_ID)).as("本模组已加载").isTrue();
            ctx.check(TaskManager.findTask(SpellCombatMeleeTask.UID).isPresent()).as("近战法术战斗任务已注册").isTrue();
            ctx.check(TaskManager.findTask(SpellCombatFarTask.UID).isPresent()).as("远程法术战斗任务已注册").isTrue();
        });
    }

    @DisplayName("无客户端的测试玩家名下的女仆认主、与主人互为友方、能切到法术战斗任务，野生僵尸不是友方")
    @Test
    void visitorOwnsMaid(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.run(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsSmokeOwner", 0, 0, 4);
            EntityMaid maid = Owners.maid(ctx, owner, 0, 0, 0);
            Mob zombie = Actors.spawn(ctx, "minecraft:zombie", 4, 0, 0, true);
            ctx.check(maid.isOwnedBy(owner)).as("女仆归测试玩家所有").isTrue();
            ctx.check(MaidSpellAllyResolver.areFriendly(maid, owner)).as("女仆与主人是友方").isTrue();
            ctx.check(MaidSpellAllyResolver.areFriendly(maid, zombie)).as("女仆与野生僵尸是友方").isFalse();
            SpellFixtures.assign(ctx, maid, SpellCombatFarTask.UID);
            ctx.check(maid.getTask().getUid()).as("女仆当前任务").isEqualTo(SpellCombatFarTask.UID);
        });
    }

    @DisplayName("真实客户端的玩家能被带到场地，并经真实交互驯服女仆")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void hostPlayerTamesMaid(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        EntityMaid maid = ctx.get(() -> Actors.stillMaid(ctx, 2, 0, 0));
        ctx.run(() -> {
            ctx.check(host.blockPosition()).as("宿主玩家的位置").isEqualTo(ctx.origin());
            ctx.check(Players.tame(host, maid)).as("驯服女仆").isTrue();
            ctx.check(MaidSpellAllyResolver.areFriendly(maid, host)).as("女仆与主人是友方").isTrue();
        });
    }
}
