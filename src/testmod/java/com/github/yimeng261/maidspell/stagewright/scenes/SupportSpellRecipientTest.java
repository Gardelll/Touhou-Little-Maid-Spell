package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.spell.SupportSpellRecipients;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

/**
 * 辅助法术的受益对象：女仆自己与她的主人；其他玩家（同队也一样）、别的女仆和怪物都不算。
 */
@DisplayName("辅助法术的受益对象")
@Scene("tlms")
class SupportSpellRecipientTest {
    @DisplayName("女仆自己和主人是辅助法术的受益对象，陌生玩家、同队玩家、别的女仆和怪物不是")
    @Test
    void ownerBenefitsStrangerDoesNot(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.run(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsSupportOwner", 0, 0, 3);
            ServerPlayer stranger = Owners.visitor(ctx, "TlmsSupportStranger", 3, 0, 3);
            ServerPlayer teammate = Owners.visitor(ctx, "TlmsSupportTeammate", -3, 0, 3);
            Owners.team(ctx, "tlms_support_team", false, owner, teammate);
            EntityMaid maid = Owners.maid(ctx, owner, 0, 0, 0);
            EntityMaid sibling = Owners.maid(ctx, owner, 2, 0, 0);
            EntityMaid wild = Actors.stillMaid(ctx, -2, 0, 0);
            Mob zombie = Actors.spawn(ctx, "minecraft:zombie", 0, 0, -3, true);

            ctx.check(SupportSpellRecipients.isRecipient(maid, maid)).as("女仆自己受益").isTrue();
            ctx.check(SupportSpellRecipients.isRecipient(maid, owner)).as("主人受益").isTrue();
            ctx.check(SupportSpellRecipients.isRecipient(maid, stranger)).as("陌生玩家受益").isFalse();
            ctx.check(SupportSpellRecipients.isRecipient(maid, teammate)).as("与主人同队的玩家受益").isFalse();
            ctx.check(SupportSpellRecipients.isRecipient(maid, sibling)).as("同一主人的另一只女仆受益").isFalse();
            ctx.check(SupportSpellRecipients.isRecipient(maid, zombie)).as("怪物受益").isFalse();
            ctx.check(SupportSpellRecipients.isRecipient(maid, null)).as("空对象受益").isFalse();
            ctx.check(SupportSpellRecipients.isRecipient(wild, owner)).as("野生女仆把这名玩家当受益对象").isFalse();

            ctx.check(SupportSpellRecipients.ownerRecipient(maid)).as("主人在场时可施放的主人").isSameAs(owner);
            ctx.check(SupportSpellRecipients.ownerRecipient(wild)).as("野生女仆可施放的主人").isNull();
            owner.setGameMode(GameType.SPECTATOR);
            ctx.check(SupportSpellRecipients.ownerRecipient(maid)).as("主人旁观时可施放的主人").isNull();
            ctx.check(SupportSpellRecipients.isRecipient(maid, owner)).as("主人旁观时仍算受益对象").isTrue();
        });
    }
}
