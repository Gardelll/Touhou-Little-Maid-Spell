package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.api.ISpellBookProvider;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import com.github.yimeng261.maidspell.spell.providers.ArsMagicaLegacyProvider;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.MaidBeamProbe;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.SpellFixtures;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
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

/** 女仆持续施放 Ars Magica: Legacy 光束时的状态经真实网络（专用服 + 加入的客户端）同步到客户端一侧的女仆。 */
@DisplayName("Ars Magica: Legacy 适配器：光束状态同步到客户端")
@Scene("tlms.withClient")
class ArsMagicaClientTest {
    private static final String MOD = ArsMagicaLegacyProvider.MOD_ID;

    @DisplayName("女仆施放光束时客户端一侧读到同样的颜色与目标，光束结束后客户端一侧清空")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void beamStateReachesClient(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player host, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer owner = Players.host(ctx, host);
        ISpellBookProvider<?, ?> provider = ctx.get(() -> SpellFixtures.provider(ctx, MOD));
        Mob golem = ctx.get(() -> Actors.spawn(ctx, "minecraft:iron_golem", 3, 0, 6, true));
        EntityMaid maid = ctx.get(() -> {
            EntityMaid placed = Owners.maid(ctx, owner, 3, 0, 1);
            SpellFixtures.equip(ctx, provider, placed, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.beam()));
            return placed;
        });
        // 女仆进世界后的法术物品初始化排在下一个服务端任务里，会重置施法状态，等它跑完再施法
        ctx.ticks(3);
        MaidBeamProbe.await(ctx, owner, maid.getId(), MaidBeamProbe.NONE, 100);
        ctx.run(() -> {
            provider.setTarget(maid, golem);
            SpellBookManager.getOrCreateManager(maid).castSpell(maid);
            ctx.check(provider.isCasting(maid)).as("施放光束后女仆在施法").isTrue();
        });
        ctx.await(20, "服务端一侧的女仆带着光束状态", () -> MaidBeamSync.current(maid) != null);
        String expected = ctx.get(() -> MaidBeamProbe.describe(MaidBeamSync.current(maid)));
        ctx.check(expected).as("服务端一侧的光束状态（不透明白色，指向铁傀儡）").isEqualTo("ffffffff:[" + golem.getId() + "]");
        MaidBeamProbe.await(ctx, owner, maid.getId(), expected, 40);
        ctx.await(ArsMagicaLegacyProvider.MAX_CONTINUOUS_TICKS + 20, "光束结束", () -> !provider.isCasting(maid));
        MaidBeamProbe.await(ctx, owner, maid.getId(), MaidBeamProbe.NONE, 60);
        ctx.run(() -> ctx.check(golem.getHealth() < golem.getMaxHealth()).as("光束期间铁傀儡掉血").isTrue());
    }
}
