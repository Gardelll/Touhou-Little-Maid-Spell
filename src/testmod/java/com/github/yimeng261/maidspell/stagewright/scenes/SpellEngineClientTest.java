package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.api.ISpellBookProvider;
import com.github.yimeng261.maidspell.stagewright.support.CastProcessProbe;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.SpellEngineProbe;
import com.github.yimeng261.maidspell.stagewright.support.SpellFixtures;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.task.SpellCombatFarTask;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import static com.github.yimeng261.maidspell.stagewright.scenes.SpellEngineFixtures.ARCANE_STAFF;
import static com.github.yimeng261.maidspell.stagewright.scenes.SpellEngineFixtures.MOD_ID;

/** Spell Engine 施法进程经真实网络（专用服 + 加入的客户端）同步到客户端一侧的女仆。 */
@DisplayName("Spell Engine 适配器：施法进程同步到客户端")
@Scene("tlms.spellEngineClient")
class SpellEngineClientTest {
    private static final String ARCANE_BEAM = "wizards:arcane_beam";

    @DisplayName("女仆引导奥术光束时客户端一侧读到同一个法术的施法进程，引导结束后客户端一侧清空")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void channelProcessReachesClient(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player host, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer owner = Players.host(ctx, host);
        Mob[] enemy = new Mob[1];
        EntityMaid maid = ctx.get(() -> {
            enemy[0] = SpellEngineFixtures.dummy(ctx, 8, 4);
            return SpellEngineFixtures.caster(ctx, owner, 0, 4,
                    SpellEngineFixtures.staff(ctx, ARCANE_STAFF, ARCANE_BEAM), SpellCombatFarTask.UID);
        });
        ISpellBookProvider<?, ?> provider = ctx.get(() -> SpellFixtures.provider(ctx, MOD_ID));
        CastProcessProbe.awaitSpell(ctx, owner, maid.getId(), "", 100);
        ctx.await(300, "女仆开始引导奥术光束",
                () -> provider.isCasting(maid) && SpellEngineProbe.castingSpellId(maid).equals(ARCANE_BEAM));
        CastProcessProbe.awaitSpell(ctx, owner, maid.getId(), ARCANE_BEAM, 60);
        ctx.await(140, "引导结束", () -> !provider.isCasting(maid));
        CastProcessProbe.awaitSpell(ctx, owner, maid.getId(), "", 60);
        ctx.run(() -> ctx.check(enemy[0].getHealth() < enemy[0].getMaxHealth()).as("引导期间敌人掉血").isTrue());
    }
}
