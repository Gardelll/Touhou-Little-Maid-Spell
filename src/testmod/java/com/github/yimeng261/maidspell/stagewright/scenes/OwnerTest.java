package com.github.yimeng261.maidspell.stagewright.scenes;

import com.github.tartaricacid.touhoulittlemaid.entity.ai.brain.MaidSchedule;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskFeedOwner;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import com.github.tartaricacid.touhoulittlemaid.inventory.container.AbstractMaidContainer;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.item.bauble.enderPocket.EnderPocketService;
import com.github.yimeng261.maidspell.stagewright.support.BaubleRecords;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.List;
import java.util.UUID;

import static com.github.yimeng261.maidspell.stagewright.support.Checks.NS;

/**
 * 需要宿主玩家的女仆功能（集成服）：末影腰包远程打开女仆背包、
 * 喋血之心治疗主人、熔岩狐叶共享保护与主人踏熔岩、馥郁巧思经真实喂食任务给主人加效果、春花-返保护主人。
 * <p>女仆都经真实交互入口驯服（手持驯服物品右键），与游戏里一样登记到主人名下。
 */
@DisplayName("需要宿主玩家的女仆功能")
@Scene("tlms.integrated")
@ResourceLock(Players.HOST_PLAYER)
class OwnerTest {
    /** 远程女仆与玩家的距离：超出集成服默认视距，玩家不在追踪她。 */
    private static final int REMOTE = 320;

    /**
     * 末影腰包：装备它的自有女仆出现在主人的末影腰包列表里（没装备的不在），
     * 远在视距外也能打开她的背包界面（客户端确认代理就绪后才打开）；别人的女仆打不开。
     */
    @DisplayName("末影腰包：列出装备它的自有女仆，视距外也能远程打开其背包，别人的女仆打不开")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void enderPocketOpensRemoteMaid(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        ServerLevel level = ctx.level();
        BlockPos far = ctx.rel(0, 0, REMOTE);
        ctx.run(() -> {
            level.getChunk(far);
            level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, true);
            ctx.cleanup(() -> level.setChunkForced(far.getX() >> 4, far.getZ() >> 4, false));
        });
        EntityMaid remote = ctx.get(() -> Actors.stillMaid(ctx, 0, 0, REMOTE));
        EntityMaid plain = ctx.get(() -> Actors.stillMaid(ctx, 2, 0, 0));
        EntityMaid stranger = ctx.get(() -> Actors.stillMaid(ctx, -2, 0, 0));
        ctx.run(() -> {
            ctx.check(Players.tame(host, remote)).as("驯服远程女仆").isTrue();
            ctx.check(Players.tame(host, plain)).as("驯服无腰包女仆").isTrue();
            Actors.equipBauble(remote, NS + "ender_pocket");
            Actors.equipBauble(stranger, NS + "ender_pocket");
        });
        // 远程区块刚强制加载，女仆要等区块进入实体追踪后才会登记到 ChunkMap（游戏里远处被加载的女仆都已如此）
        ctx.await(60, "远程女仆进入末影腰包列表并被追踪", () -> listed(host).contains(remote.getUUID()) && tracked(level, remote));
        ctx.run(() -> {
            ctx.record("remote", "owned=" + remote.isOwnedBy(host) + " sleeping=" + remote.isSleeping() + " alive=" + remote.isAlive());
            ctx.check(listed(host).contains(plain.getUUID())).as("没装备末影腰包的女仆在列表里").isFalse();
            ctx.check(listed(host).contains(stranger.getUUID())).as("别人的女仆在列表里").isFalse();
            ctx.record("watchingRemote", level.getChunkSource().chunkMap.getPlayers(ChunkPos.containing(far), false).contains(host));
            ctx.check(EnderPocketService.openMaidInventory(host, stranger.getUUID()))
                    .as("用末影腰包打开别人女仆的背包").isFalse();
            ctx.check(EnderPocketService.openMaidInventory(host, plain.getUUID()))
                    .as("用末影腰包打开没装备末影腰包的自有女仆背包").isFalse();
            ctx.check(EnderPocketService.openMaidInventory(host, remote.getUUID()))
                    .as("用末影腰包打开远程女仆的背包").isTrue();
        });
        // 服务端先同步女仆代理，客户端确认后才打开界面
        ctx.await(40, "打开远程女仆的背包界面", () -> host.containerMenu instanceof AbstractMaidContainer);
        ctx.run(() -> {
            AbstractContainerMenu menu = host.containerMenu;
            ctx.check(menu instanceof AbstractMaidContainer container && container.getMaid() == remote)
                    .as("打开的界面是远程女仆的背包（实际 " + menu.getClass().getSimpleName() + "）").isTrue();
        });
    }

    private static boolean tracked(ServerLevel level, EntityMaid maid) {
        return level.getChunkSource().chunkMap.entityMap.containsKey(maid.getId());
    }

    private static List<UUID> listed(ServerPlayer player) {
        return EnderPocketService.getPlayerEnderPocketMaids(player).stream().map(EnderPocketService.EnderPocketMaidInfo::getMaidUUID).toList();
    }

    /** 喋血之心：自有女仆打出伤害时主人按目标实际扣血量的比例回血；别人的女仆打出伤害不给这个玩家回血。 */
    @DisplayName("喋血之心：自有女仆打出伤害时主人按实际扣血比例回血，别人的女仆不给回血")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void bleedingHeartHealsOwner(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        EntityMaid own = ctx.get(() -> Players.ownedMaid(ctx, host, 2, 0, 0, NS + "bleeding_heart"));
        EntityMaid stranger = ctx.get(() -> {
            EntityMaid maid = Actors.stillMaid(ctx, -2, 0, 0);
            Actors.equipBauble(maid, NS + "bleeding_heart");
            return maid;
        });
        Mob target = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 3, true));
        Mob otherTarget = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, -3, true));
        ctx.ticks(2);
        ctx.run(() -> {
            host.setHealth(10);
            otherTarget.hurtServer((net.minecraft.server.level.ServerLevel) otherTarget.level(), stranger.damageSources().mobAttack(stranger), 8);
            ctx.check(host.getHealth()).as("别人的喋血之心女仆打出 8 点后玩家生命").isCloseTo(10, 1e-4);
            float before = target.getHealth();
            target.hurtServer((net.minecraft.server.level.ServerLevel) target.level(), own.damageSources().mobAttack(own), 8);
            // 僵尸自带护甲，实际扣血少于 8
            float dealt = before - target.getHealth();
            ctx.check(host.getHealth()).as("自有喋血之心女仆打出 8 点（实际扣血 " + dealt + "）后主人生命")
                    .isCloseTo(10 + dealt * Config.bleedingHeartHealRatio, 1e-4);
        });
    }

    /** 熔岩狐叶：范围内自有女仆装备时主人免疫火焰/熔岩伤害并熄火；女仆离开范围、或只有别人的女仆时不保护。 */
    @DisplayName("熔岩狐叶：范围内有自有女仆时主人免疫火焰与熔岩伤害，范围外或只有别人的女仆时不保护")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void moltenFoxLeafSharedProtection(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        ctx.run(() -> {
            EntityMaid own = Players.ownedMaid(ctx, host, 3, 0, 0, NS + "molten_fox_leaf");
            ctx.record("damageState", Players.damageState(host));
            host.setHealth(20);
            host.invulnerableTime = 0;
            ctx.check(host.hurtServer((net.minecraft.server.level.ServerLevel) host.level(), host.damageSources().lava(), 2)).as("范围内有自有女仆时主人受到熔岩伤害").isFalse();
            host.igniteForSeconds(5);
            host.invulnerableTime = 0;
            ctx.check(host.hurtServer((net.minecraft.server.level.ServerLevel) host.level(), host.damageSources().onFire(), 1)).as("范围内有自有女仆时主人受到燃烧伤害").isFalse();
            ctx.check(host.isOnFire()).as("受保护后主人仍着火").isFalse();
            BlockPos beyond = ctx.rel((int) Config.moltenFoxLeafOwnerRange + 4, 0, 0);
            own.teleportTo(beyond.getX() + 0.5, beyond.getY(), beyond.getZ() + 0.5);
            EntityMaid stranger = Actors.stillMaid(ctx, -3, 0, 0);
            Actors.equipBauble(stranger, NS + "molten_fox_leaf");
            host.invulnerableTime = 0;
            ctx.check(host.hurtServer((net.minecraft.server.level.ServerLevel) host.level(), host.damageSources().lava(), 2))
                    .as("自有女仆在范围外、只有别人的女仆在旁时主人受到熔岩伤害").isTrue();
        });
    }

    /** 熔岩狐叶：自有女仆在旁时，主人（真实客户端物理）站在熔岩池上不下沉、不掉血、不着火。 */
    @DisplayName("熔岩狐叶：自有女仆在旁时主人站在熔岩池上不下沉、不掉血、不着火")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void moltenFoxLeafOwnerWalksOnLava(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        ctx.run(() -> {
            Actors.lavaPool(ctx, 3);
            Players.ownedMaid(ctx, host, 5, 0, 0, NS + "molten_fox_leaf");
            host.setHealth(20);
        });
        int lavaTop = ctx.originY();
        ctx.ticks(100);
        ctx.run(() -> {
            ctx.record("playerY", host.getY());
            ctx.check(host.getY()).as("主人脚底高度（熔岩面 y=" + lavaTop + "）").isAtLeast(lavaTop - 0.25);
            ctx.check(host.isInLava()).as("主人在熔岩里").isFalse();
            ctx.check(host.getHealth()).as("100 tick 后主人生命").isAtLeast(20F);
            ctx.check(host.isOnFire()).as("100 tick 后主人着火").isFalse();
        });
    }

    /**
     * 馥郁巧思：女仆经 TLM 真实的"喂食主人"任务把食物喂给饥饿的主人后，主人获得一个 1 级（放大 0）的正面效果，
     * 持续时间为配置值。
     */
    @DisplayName("馥郁巧思：女仆经喂食主人任务喂饥饿的主人后，主人获得一个 1 级正面效果")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void fragrantIngenuityFeedOwnerBuff(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        EntityMaid maid = ctx.get(() -> {
            EntityMaid spawned = Actors.spawn(ctx, Actors.MAID, 1, 0, 0, false);
            spawned.setPersistenceRequired();
            ctx.check(Players.tame(host, spawned)).as("驯服女仆").isTrue();
            spawned.setOrderedToSit(false);
            spawned.setInSittingPose(false);
            spawned.setSchedule(MaidSchedule.ALL);
            spawned.setTask(TaskManager.findTask(TaskFeedOwner.UID).orElseThrow());
            Actors.equipBauble(spawned, NS + "fragrant_ingenuity");
            com.github.tartaricacid.touhoulittlemaid.util.ItemsUtil.setStackInSlot(spawned.getMaidInv(), 0, new ItemStack(Items.BREAD, 4));
            host.removeAllEffects();
            host.getFoodData().setFoodLevel(6);
            return spawned;
        });
        ctx.await(280, "主人获得效果", () -> !host.getActiveEffects().isEmpty());
        ctx.run(() -> {
            List<MobEffectInstance> effects = List.copyOf(host.getActiveEffects());
            ctx.record("effects", effects.stream().map(MobEffectInstance::toString).toList());
            ctx.check(net.neoforged.neoforge.transfer.item.ItemUtil.getStack(maid.getMaidInv(), 0).getCount()).as("女仆背包剩余面包").isAtMost(3);
            ctx.check(effects.size()).as("主人获得的效果数").isEqualTo(1);
            MobEffectInstance effect = effects.getFirst();
            ctx.check(effect.getEffect().value().isBeneficial()).as(effect + " 是正面效果").isTrue();
            ctx.check(effect.getAmplifier()).as("效果放大等级").isEqualTo(0);
            ctx.check(effect.getDuration()).as("效果剩余时长").isAtLeast(Config.fragrantIngenuityBuffDuration - 40);
        });
    }

    /** 春花-返：主人受到较大伤害时，同维度内有层数的自有女仆消耗一层给主人回复最大生命的 5%；小伤害不触发。 */
    @DisplayName("春花-返：主人受较大伤害时消耗一层并回复最大生命的 5%，小伤害不触发")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void springBloomReturnProtectsOwner(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player player, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer host = Players.host(ctx, player);
        ctx.run(() -> {
            EntityMaid own = Players.ownedMaid(ctx, host, 2, 0, 0, NS + "spring_bloom_return");
            ctx.record("damageState", Players.damageState(host));
            BaubleRecords.castSpringBloom(own);
            ctx.check(BaubleRecords.springBloomExpiries(own).size()).as("施法后的层数").isEqualTo(1);
            host.setHealth(10);
            host.invulnerableTime = 0;
            host.hurtServer((net.minecraft.server.level.ServerLevel) host.level(), host.damageSources().generic(), 1.5F);
            ctx.check(BaubleRecords.springBloomExpiries(own).size()).as("主人受到 1.5 点伤害后的层数").isEqualTo(1);
            ctx.check(host.getHealth()).as("主人受到 1.5 点伤害后的生命").isCloseTo(8.5, 1e-4);
            host.invulnerableTime = 0;
            host.hurtServer((net.minecraft.server.level.ServerLevel) host.level(), host.damageSources().generic(), 6);
            ctx.check(BaubleRecords.springBloomExpiries(own).size()).as("主人受到 6 点伤害后的层数").isEqualTo(0);
            ctx.check(host.getHealth()).as("主人受到 6 点伤害并回复 5% 最大生命后的生命")
                    .isCloseTo(8.5 - 6 + host.getMaxHealth() * Config.springBloomReturnHealRatio, 1e-4);
        });
    }
}
