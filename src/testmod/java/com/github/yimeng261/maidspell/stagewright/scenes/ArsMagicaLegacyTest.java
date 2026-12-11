package com.github.yimeng261.maidspell.stagewright.scenes;

import at.minecraftschurli.mods.arsmagicalegacy.AMServerConfig;
import at.minecraftschurli.mods.arsmagicalegacy.api.ArsMagicaApi;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.Spell;
import at.minecraftschurli.mods.arsmagicalegacy.entity.Projectile;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMAttachments;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMItems;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.api.IMaidSpellData;
import com.github.yimeng261.maidspell.api.ISpellBookProvider;
import com.github.yimeng261.maidspell.api.MaidSpellHooks;
import com.github.yimeng261.maidspell.compat.MaidSpellAllyResolver;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge.MaidSpell;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import com.github.yimeng261.maidspell.spell.providers.ArsMagicaLegacyProvider;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Maids;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Reflect;
import com.github.yimeng261.maidspell.stagewright.support.SpellFixtures;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import com.github.yimeng261.maidspell.task.SpellCombatFarTask;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.yimeng261.maidspell.stagewright.support.Checks.NS;

/**
 * Ars Magica: Legacy 适配器：识别法术物品与互斥组、对敌施法、冷却与黑名单、不伤主人一方、不改方块、
 * 持续型法术的开始与结束及其同步给客户端的光束状态。
 * 法术用代码拼出来，最简单的三种：法术弹加魔法伤害、光束加魔法伤害、带范围与点燃的法术弹。
 */
@DisplayName("Ars Magica: Legacy 适配器")
@Scene("tlms.arsmagica")
class ArsMagicaLegacyTest {
    private static final String MOD = ArsMagicaLegacyProvider.MOD_ID;
    /** 魔法伤害部件一次的伤害（Ars Magica 配置的默认值）。 */
    private static final float HIT = 4;
    /** 查找与清理火焰的范围：范围形状以命中处为中心波及一格，多留两格余量。 */
    private static final int FIRE_RADIUS = 3;

    @DisplayName("识别单个法术物品与两种法术书，法术书只取快捷栏里的法术；普通书与法术配方不算")
    @Test
    void recognisesSpellItems(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        EntityMaid maid = ctx.get(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsArsOwner", 0, 0, -3);
            EntityMaid placed = Owners.maid(ctx, owner, 0, 0, 0);
            ItemStack single = ArsMagicaFixtures.spellItem(ArsMagicaFixtures.bolt());
            List<Spell> hotbar = List.of(ArsMagicaFixtures.bolt(), ArsMagicaFixtures.beam());
            ItemStack book = ArsMagicaFixtures.spellBook(AMItems.SPELL_BOOK.get(), hotbar, ArsMagicaFixtures.blast());
            ItemStack arcane = ArsMagicaFixtures.spellBook(AMItems.ARCANE_SPELL_BOOK.get(), hotbar, ArsMagicaFixtures.blast());

            ctx.check(provider.isSpellBook(single)).as("认得单个法术物品").isTrue();
            ctx.check(provider.isSpellBook(book)).as("认得法术书").isTrue();
            ctx.check(provider.isSpellBook(arcane)).as("认得奥术法术书").isTrue();
            ctx.check(provider.isSpellBook(new ItemStack(Items.BOOK))).as("认得普通的书").isFalse();
            ctx.check(provider.isSpellBook(new ItemStack(AMItems.SPELL_RECIPE.get()))).as("认得法术配方").isFalse();
            ctx.check(provider.isSpellBook(ItemStack.EMPTY)).as("认得空物品").isFalse();

            List<MaidSpell> fromSingle = ArsMagicaLegacyBridge.collectSpells(single, placed);
            ctx.check(ids(fromSingle)).as("单个法术物品里的法术").isEqualTo(List.of(ArsMagicaFixtures.BOLT_ID));
            ctx.check(fromSingle.getFirst().partIds()).as("法术弹的部件")
                    .isEqualTo(List.of(ArsMagicaFixtures.PROJECTILE, ArsMagicaFixtures.MAGIC_DAMAGE));
            ctx.check(fromSingle.getFirst().continuous()).as("法术弹是持续型").isFalse();
            ctx.check(fromSingle.getFirst().manaCost()).as("法术弹的法力消耗").isCloseTo(25.0, 1e-6);

            List<MaidSpell> fromBook = ArsMagicaLegacyBridge.collectSpells(book, placed);
            ctx.check(ids(fromBook)).as("法术书里女仆能用的法术（只有快捷栏的两个）")
                    .isEqualTo(List.of(ArsMagicaFixtures.BOLT_ID, ArsMagicaFixtures.BEAM_ID));
            ctx.check(fromBook.get(1).continuous()).as("光束是持续型").isTrue();

            List<MaidSpell> fromArcane = ArsMagicaLegacyBridge.collectSpells(arcane, placed);
            ctx.check(ids(fromArcane)).as("奥术法术书里女仆能用的法术")
                    .isEqualTo(List.of(ArsMagicaFixtures.BOLT_ID, ArsMagicaFixtures.BEAM_ID));
            ctx.check(fromArcane.getFirst().manaCost()).as("奥术法术书里法术弹的法力消耗")
                    .isCloseTo(25.0 * AMServerConfig.ARCANE_SPELL_BOOK_MANA_MULTIPLIER.get(), 1e-6);
            ctx.check(fromArcane.getFirst().statMultiplier()).as("奥术法术书的属性倍率")
                    .isCloseTo(AMServerConfig.ARCANE_SPELL_BOOK_STAT_MULTIPLIER.get(), 1e-6);

            ctx.check(ArsMagicaLegacyBridge.collectSpells(new ItemStack(AMItems.SPELL.get()), placed))
                    .as("没装法术的法术物品里的法术").isEmpty();

            ctx.check(fromSingle.getFirst().reach()).as("法术弹的射程（速度 0.5 × 存活 30 刻 × 余量 0.9）").isCloseTo(13.5, 1e-6);
            ctx.check(fromBook.get(1).reach()).as("光束的射程不设上限").isEqualTo(Double.POSITIVE_INFINITY);
            ctx.check(placed.getAttributes().hasAttribute(Attributes.BLOCK_INTERACTION_RANGE)).as("女仆有方块交互距离属性（触碰形状要读）").isTrue();
            MaidSpell touch = ArsMagicaLegacyBridge.collectSpells(ArsMagicaFixtures.spellItem(ArsMagicaFixtures.touch()), placed).getFirst();
            ctx.check(touch.reach()).as("触碰的射程是女仆的实体交互距离")
                    .isCloseTo(placed.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE), 1e-6);
            SpellFixtures.equip(ctx, provider, placed, book);
            return placed;
        });
        ctx.await(20, "法术书登记进女仆的法术数据", () -> {
            IMaidSpellData data = data(provider, maid.getUUID());
            return data != null && data.getSpellBooks().size() == 1;
        });
    }

    @DisplayName("远程法术任务下的女仆自己找到僵尸并用法术弹打伤它，冷却随之写入")
    @Test
    void castsAtEnemyInFarTask(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        record Cast(EntityMaid maid, Mob zombie) { }
        Cast cast = ctx.get(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsArsOwner", 0, 0, -3);
            EntityMaid maid = Actors.spawn(ctx, Actors.MAID, 0, 0, 0, false, (EntityMaid placed) -> Owners.own(placed, owner));
            maid.setPersistenceRequired();
            Mob zombie = Actors.spawn(ctx, "minecraft:zombie", 0, 0, 6, true);
            SpellFixtures.equip(ctx, provider, maid, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.bolt()));
            SpellFixtures.assign(ctx, maid, SpellCombatFarTask.UID);
            return new Cast(maid, zombie);
        });
        ctx.await(300, "僵尸被女仆的法术弹打伤", () -> cast.zombie().getHealth() < cast.zombie().getMaxHealth());
        ctx.record("zombieHealth", ctx.get(() -> cast.zombie().getHealth()));
        SpellFixtures.awaitCooldown(ctx, cast.maid(), MOD, ArsMagicaFixtures.BOLT_ID, 100);
    }

    @DisplayName("施放法术弹后按法力消耗写入冷却，冷却期间不再施放，冷却结束后又能施放")
    @Test
    void cooldownFollowsManaCost(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        ctx.check(Config.coolDownMultiplier).as("全局冷却倍率（本测试按默认值 1 计算）").isCloseTo(1.0, 1e-9);
        ctx.check(Config.arsMagicaCooldownTicksPerMana).as("每点法力折算的冷却（本测试按默认值 1 计算）").isCloseTo(1.0, 1e-9);
        Mob zombie = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 5, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.bolt()));
        int expected = ArsMagicaLegacyProvider.cooldownTicks(25, 0);
        ctx.check(expected).as("法力消耗 25 的瞬发法术的冷却").isEqualTo(25);
        ctx.run(() -> {
            castAt(provider, maid, zombie);
            ctx.check(MaidSpellHooks.getCooldownRemaining(maid, MOD, ArsMagicaFixtures.BOLT_ID)).as("施放当刻的冷却").isEqualTo(expected);
            castAt(provider, maid, zombie);
            ctx.check(projectiles(maid)).as("冷却期间再次施放后女仆的法术弹数").isEqualTo(1);
        });
        SpellFixtures.awaitCooldown(ctx, maid, MOD, ArsMagicaFixtures.BOLT_ID, 1);
        ctx.await(40, "法术弹打伤僵尸", () -> zombie.getHealth() < zombie.getMaxHealth());
        ctx.check(ctx.get(() -> zombie.getMaxHealth() - zombie.getHealth())).as("一发法术弹的伤害").isCloseTo(HIT, 1e-3);
        ctx.await(expected + 5, "冷却结束", () -> !MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BOLT_ID));
        ctx.run(() -> {
            castAt(provider, maid, zombie);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BOLT_ID)).as("冷却结束后再次施放，重新进入冷却").isTrue();
        });
    }

    @DisplayName("法术黑名单按部件注册名匹配：含被列部件的法术不施放，移出黑名单后照常施放")
    @Test
    void blacklistMatchesParts(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        Mob zombie = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 5, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.bolt()));
        List<String> original = Config.spellBlacklist;
        ctx.cleanup(() -> Config.spellBlacklist = original);
        Map<String, List<String>> blocking = new LinkedHashMap<>();
        blocking.put("部件注册名", List.of(ArsMagicaFixtures.MAGIC_DAMAGE));
        blocking.put("部件正则", List.of("regex:arsmagicalegacy:.*_damage"));
        blocking.put("完整法术标识", List.of(ArsMagicaFixtures.BOLT_ID));
        ctx.run(() -> {
            blocking.forEach((label, entries) -> {
                Config.spellBlacklist = entries;
                castAt(provider, maid, zombie);
                ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BOLT_ID)).as("黑名单按" + label + "列出时施放了法术").isFalse();
            });
            ctx.check(projectiles(maid)).as("黑名单生效期间女仆的法术弹数").isEqualTo(0);
            Config.spellBlacklist = List.of(ArsMagicaFixtures.IGNITION, "regex:arsmagicalegacy:beam\\|.*");
            castAt(provider, maid, zombie);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BOLT_ID)).as("黑名单只列了别的部件时施放了法术").isTrue();
        });
    }

    @DisplayName("默认法术黑名单预置了传送类、风暴与纯功能部件：女仆不施放自身闪现，清空黑名单后才会施放")
    @Test
    void defaultBlacklistBlocksSelfTeleport(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        CommentedConfig defaults = TomlFormat.instance().createConfig();
        Config.COMBAT_SPEC.correct(defaults);
        List<String> preset = List.copyOf(defaults.<List<String>>get("combat.spellBlacklist"));
        ctx.check(preset).as("配置文件里法术黑名单的默认值").isEqualTo(List.of(
                "arsmagicalegacy:blink", "arsmagicalegacy:recall", "arsmagicalegacy:random_teleport",
                "arsmagicalegacy:transplace", "arsmagicalegacy:divine_intervention", "arsmagicalegacy:ender_intervention",
                "arsmagicalegacy:storm",
                "arsmagicalegacy:light", "arsmagicalegacy:daylight", "arsmagicalegacy:moonrise", "arsmagicalegacy:banish_rain"));
        ctx.run(() -> preset.forEach(entry -> ctx.check(ArsMagicaFixtures.isSpellPart(entry))
                .as("预置条目 " + entry + " 是已注册的法术部件").isTrue()));

        String blinkId = "arsmagicalegacy:self|arsmagicalegacy:blink";
        Mob zombie = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 5, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.selfBlink()));
        List<String> original = Config.spellBlacklist;
        ctx.cleanup(() -> Config.spellBlacklist = original);
        ctx.run(() -> {
            double startZ = maid.getZ();
            Config.spellBlacklist = preset;
            castAt(provider, maid, zombie);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, blinkId)).as("默认黑名单下施放了自身闪现").isFalse();
            ctx.check(maid.getZ()).as("默认黑名单下女仆的位置").isCloseTo(startZ, 1e-6);
            Config.spellBlacklist = List.of();
            castAt(provider, maid, zombie);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, blinkId)).as("清空黑名单后施放了自身闪现").isTrue();
            ctx.check(Math.abs(maid.getZ() - startZ)).as("清空黑名单后女仆被自己的闪现带走的距离").isGreaterThan(1.0);
        });
    }

    @DisplayName("同时带单个法术物品与法术书时只认先拿到的一件；戴上法术超限核心后重新拿起第二件，两件都生效")
    @Test
    void exclusiveGroupKeepsOneUntilOverlimit(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.bolt()));
        ItemStack book = ArsMagicaFixtures.spellBook(AMItems.SPELL_BOOK.get(), List.of(ArsMagicaFixtures.beam()), ArsMagicaFixtures.blast());
        ctx.run(() -> {
            ctx.check(provider.getExclusiveGroup(maid.getMainHandItem())).as("单个法术物品的互斥组").isEqualTo(MOD);
            ctx.check(provider.getExclusiveGroup(book)).as("法术书的互斥组").isEqualTo(MOD);
            maid.setItemSlot(EquipmentSlot.OFFHAND, book);
        });
        ctx.ticks(5);
        ctx.run(() -> {
            List<ItemStack> books = data(provider, maid.getUUID()).getSpellBooks();
            ctx.check(books.size()).as("没戴法术超限核心时登记的法术物品数").isEqualTo(1);
            ctx.check(books.getFirst().is(AMItems.SPELL.get())).as("登记的是先拿到的单个法术物品").isTrue();
            ctx.check(maid.getOffhandItem().isEmpty()).as("法术书不在副手").isFalse();
            Maids.equip(maid, NS + "spell_overlimit_core");
            maid.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        });
        ctx.ticks(3);
        ctx.run(() -> maid.setItemSlot(EquipmentSlot.OFFHAND, book));
        ctx.await(20, "戴上法术超限核心后两件法术物品都登记", () -> data(provider, maid.getUUID()).getSpellBooks().size() == 2);
        ctx.run(() -> {
            List<ItemStack> books = data(provider, maid.getUUID()).getSpellBooks();
            ctx.check(books.stream().map(ItemStack::getItem).toList()).as("登记的法术物品")
                    .isEqualTo(List.of(AMItems.SPELL.get(), AMItems.SPELL_BOOK.get()));
        });
    }

    /** 范围点燃法术命中僵尸时，范围形状也会落到周围的地面上；点燃部件对方块的那一半只在配置放行时生效。 */
    @DisplayName("女仆的法术默认不改动方块；打开配置后，范围点燃法术会点着目标周围的地面")
    @Test
    void blockChangesFollowConfig(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        ctx.check(Config.arsMagicaAllowBlockChanges).as("改动方块的配置默认值").isFalse();
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.blast()));
        ctx.cleanup(() -> {
            Config.arsMagicaAllowBlockChanges = false;
            clearFire(ctx);
        });
        for (boolean allowed : new boolean[]{false, true}) {
            Mob zombie = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 5, true));
            ctx.run(() -> {
                Config.arsMagicaAllowBlockChanges = allowed;
                maid.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
                ctx.check(ArsMagicaApi.spellHelper().cast(ArsMagicaFixtures.blast(), ctx.level(), maid, false, false, 1, 1).isSuccess())
                        .as("女仆朝僵尸施放范围点燃法术（配置" + (allowed ? "打开" : "关闭") + "）").isTrue();
            });
            ctx.await(40, "女仆的法术弹打伤僵尸", () -> zombie.getHealth() < zombie.getMaxHealth());
            ctx.ticks(5);
            ctx.run(() -> {
                ctx.check(zombie.getRemainingFireTicks()).as("僵尸着火的剩余刻数").isGreaterThan(0);
                if (allowed) {
                    ctx.check(fireBlocks(ctx)).as("配置打开时点燃的地面格数").isGreaterThan(0);
                } else {
                    ctx.check(fireBlocks(ctx)).as("配置关闭时点燃的地面格数").isEqualTo(0);
                }
                zombie.discard();
            });
        }
    }

    /**
     * 僵尸身边一格内站着主人、主人的狼、主人的另一只女仆和一头野猪。女仆的范围法术弹只波及僵尸与野猪，也不点燃地面；
     * 同一个法术换成野生骷髅来放，主人一方照样被波及，说明站位确实在范围内。
     */
    @DisplayName("女仆的范围法术弹打伤并点燃敌人，不伤也不点燃主人、主人的狼与另一只女仆")
    @Test
    void sparesOwnerSide(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        ServerPlayer owner = ctx.get(() -> Owners.visitor(ctx, "TlmsArsOwner", 1, 0, 5));
        EntityMaid maid = caster(ctx, provider, owner, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.blast()));
        Map<String, LivingEntity> allies = new LinkedHashMap<>();
        Map<String, LivingEntity> enemies = new LinkedHashMap<>();
        ctx.run(() -> {
            allies.put("主人", owner);
            TamableAnimal wolf = Owners.pet(ctx, "minecraft:wolf", owner, -1, 0, 5);
            allies.put("主人的狼", wolf);
            allies.put("主人的另一只女仆", Owners.maid(ctx, owner, 1, 0, 6));
            enemies.put("僵尸", Actors.<Mob>spawn(ctx, "minecraft:zombie", 0, 0, 5, true));
            enemies.put("野猪", Actors.<Mob>spawn(ctx, "minecraft:pig", 0, 0, 6, true));
            allies.values().forEach(ally -> ally.setHealth(ally.getMaxHealth()));
        });
        LivingEntity zombie = enemies.get("僵尸");
        ctx.cleanup(() -> clearFire(ctx));
        ctx.run(() -> castAt(provider, maid, zombie));
        ctx.await(40, "女仆的法术弹打伤僵尸", () -> zombie.getHealth() < zombie.getMaxHealth());
        ctx.ticks(5);
        ctx.run(() -> {
            enemies.forEach((name, enemy) -> {
                ctx.check(enemy.getMaxHealth() - enemy.getHealth()).as(name + "受到的伤害").isAtLeast(HIT);
                ctx.check(enemy.getRemainingFireTicks()).as(name + "着火的剩余刻数").isGreaterThan(0);
            });
            allies.forEach((name, ally) -> {
                ctx.check(ally.getHealth()).as(name + "的生命").isCloseTo(ally.getMaxHealth(), 1e-3);
                ctx.check(ally.getRemainingFireTicks()).as(name + "着火的剩余刻数").isAtMost(0);
            });
            ctx.check(fireBlocks(ctx)).as("女仆的法术点燃的地面格数").isEqualTo(0);
        });

        Mob skeleton = ctx.get(() -> Actors.<Mob>spawn(ctx, "minecraft:skeleton", 0, 0, 2, true));
        ctx.run(() -> ctx.check(ArsMagicaApi.spellHelper().cast(ArsMagicaFixtures.blast(), ctx.level(), skeleton, false, false, 1, 1).isSuccess())
                .as("野生骷髅朝僵尸施放同一个法术").isTrue());
        ctx.await(40, "野生骷髅的法术波及主人的狼", () -> allies.get("主人的狼").getRemainingFireTicks() > 0);
        ctx.run(() -> allies.forEach((name, ally) -> ctx.check(ally.getRemainingFireTicks() > 0 || ally.getHealth() < ally.getMaxHealth())
                .as(name + "被野生骷髅的同一法术波及").isTrue()));
    }

    @DisplayName("触碰法术只在够得着时施放：远处的目标不施放也不进冷却，贴身的目标受到伤害")
    @Test
    void touchNeedsReach(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        String touchId = "arsmagicalegacy:touch|" + ArsMagicaFixtures.MAGIC_DAMAGE;
        Mob far = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 0, 0, 6, true));
        Mob near = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 1, 0, 0, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.touch()));
        ctx.run(() -> {
            castAt(provider, maid, far);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, touchId)).as("目标在 6 格外时施放了触碰").isFalse();
            castAt(provider, maid, near);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, touchId)).as("目标贴身时施放了触碰").isTrue();
            ctx.check(near.getMaxHealth() - near.getHealth()).as("贴身的僵尸受到的伤害").isCloseTo(HIT, 1e-3);
            ctx.check(far.getHealth()).as("远处僵尸的生命").isCloseTo(far.getMaxHealth(), 1e-3);
        });
    }

    @DisplayName("女仆的法术命中主人的狼时，治疗与有益效果照常生效，减益不生效")
    @Test
    void beneficialPartsReachAllies(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        ServerPlayer owner = ctx.get(() -> Owners.visitor(ctx, "TlmsArsOwner", 0, 0, -3));
        EntityMaid maid = caster(ctx, provider, owner, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.mixedBlessing()));
        TamableAnimal wolf = ctx.get(() -> {
            TamableAnimal pet = Owners.pet(ctx, "minecraft:wolf", owner, 0, 0, 4);
            pet.setHealth(pet.getMaxHealth() - 6);
            return pet;
        });
        float before = ctx.get(wolf::getHealth);
        ctx.run(() -> castAt(provider, maid, wolf));
        ctx.await(40, "治疗落到主人的狼身上", () -> wolf.getHealth() > before);
        ctx.run(() -> {
            ctx.check(wolf.hasEffect(MobEffects.REGENERATION)).as("主人的狼获得生命恢复").isTrue();
            ctx.check(wolf.hasEffect(MobEffects.SLOWNESS)).as("主人的狼被施加缓慢").isFalse();
        });

        Mob zombie = ctx.get(() -> Actors.spawn(ctx, "minecraft:zombie", 4, 0, 0, true));
        ctx.await(ArsMagicaLegacyProvider.MAX_COOLDOWN_TICKS, "法术冷却结束", () -> !MaidSpellHooks.isOnCooldown(maid, MOD,
                ArsMagicaFixtures.PROJECTILE + "|arsmagicalegacy:heal,arsmagicalegacy:regeneration,arsmagicalegacy:slowness"));
        ctx.run(() -> castAt(provider, maid, zombie));
        ctx.await(40, "同一个法术命中僵尸时缓慢生效", () -> zombie.hasEffect(MobEffects.SLOWNESS));
    }

    /** Ars Magica 把召唤物的主人记在实体的附加数据里，任何生物都可能是召唤物。 */
    @DisplayName("女仆召唤出的生物算主人一方：与主人和女仆互为友方、不以主人为目标，没有主人记录的同类不算")
    @Test
    void summonedMinionJoinsOwnerSide(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ctx.run(() -> {
            ServerPlayer owner = Owners.visitor(ctx, "TlmsArsOwner", 0, 0, -3);
            EntityMaid maid = Owners.maid(ctx, owner, 0, 0, 0);
            Mob minion = Actors.spawn(ctx, "minecraft:zombie", 3, 0, 0, true);
            Mob wild = Actors.spawn(ctx, "minecraft:zombie", -3, 0, 0, true);
            minion.setData(AMAttachments.SUMMON_OWNER, maid.getUUID());
            ctx.check(MaidSpellAllyResolver.areFriendly(minion, maid)).as("召唤物与女仆是友方").isTrue();
            ctx.check(MaidSpellAllyResolver.areFriendly(minion, owner)).as("召唤物与女仆的主人是友方").isTrue();
            ctx.check(Owners.aim(minion, owner)).as("召唤物以女仆的主人为目标后的实际目标").isNull();
            ctx.check(MaidSpellAllyResolver.areFriendly(minion, wild)).as("召唤物与野生僵尸是友方").isFalse();
            ctx.check(MaidSpellAllyResolver.areFriendly(wild, maid)).as("野生僵尸与女仆是友方").isFalse();
            ctx.check(MaidSpellAllyResolver.areFriendly(wild, owner)).as("野生僵尸与玩家是友方").isFalse();
        });
    }

    @DisplayName("光束开始后逐刻施放，到时长上限自行结束并写入冷却；目标的受击无敌照常生效")
    @Test
    void continuousRunsToCap(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        Mob golem = ctx.get(() -> Actors.spawn(ctx, "minecraft:iron_golem", 0, 0, 5, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.beam()));
        int cap = ArsMagicaLegacyProvider.MAX_CONTINUOUS_TICKS;
        int started = ctx.get(() -> {
            castAt(provider, maid, golem);
            ctx.check(provider.isCasting(maid)).as("施放光束后女仆在施法").isTrue();
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BEAM_ID)).as("施法期间光束已在冷却").isFalse();
            return ctx.tick();
        });
        ctx.await(20, "光束打伤铁傀儡", () -> golem.getHealth() < golem.getMaxHealth());
        ctx.check(ctx.get(() -> provider.isCasting(maid))).as("打伤铁傀儡后女仆仍在施法").isTrue();
        ctx.run(() -> {
            MaidBeamSync.Beam beam = MaidBeamSync.current(maid);
            ctx.check(beam != null).as("施法期间女仆带着同步给客户端的光束状态").isTrue();
            ctx.check(beam.targetIds()).as("光束指向的实体").isEqualTo(List.of(golem.getId()));
            ctx.check(beam.color()).as("没设颜色的法术的光束颜色（不透明白色）").isEqualTo(0xffffffff);
        });
        ctx.await(cap + 20, "光束到时长上限后结束", () -> !provider.isCasting(maid));
        ctx.run(() -> {
            int lasted = ctx.tick() - started;
            float lost = golem.getMaxHealth() - golem.getHealth();
            ctx.record("continuousTicks", lasted);
            ctx.record("golemHealthLost", lost);
            ctx.check(lasted).as("光束持续的刻数").isBetween(cap - 2, cap + 3);
            // 逐刻施放 60 刻、受击无敌 10 刻放行一次：6 次伤害；不保留受击无敌的话会是 60 次
            ctx.check(lost).as("铁傀儡在整段光束里受到的伤害").isBetween(HIT * 5, HIT * 7);
            int expected = ArsMagicaLegacyProvider.cooldownTicks(25, cap);
            ctx.check(expected).as("每刻法力消耗 25、持续 3 秒的光束的冷却").isEqualTo(75);
            ctx.check(MaidSpellHooks.getCooldownRemaining(maid, MOD, ArsMagicaFixtures.BEAM_ID)).as("光束结束后的冷却").isBetween(expected - 3, expected);
            ctx.check(MaidBeamSync.current(maid) == null).as("光束结束后同步状态已清空").isTrue();
        });
    }

    @DisplayName("光束施放途中目标死亡，施法随即结束并写入冷却")
    @Test
    void continuousStopsWhenTargetDies(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        Mob zombie = ctx.get(() -> {
            Mob spawned = Actors.spawn(ctx, "minecraft:zombie", 0, 0, 5, true);
            spawned.setHealth(HIT * 2 - 1);
            return spawned;
        });
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.beam()));
        int started = ctx.get(() -> {
            castAt(provider, maid, zombie);
            ctx.check(provider.isCasting(maid)).as("施放光束后女仆在施法").isTrue();
            return ctx.tick();
        });
        ctx.await(30, "僵尸被光束打死", () -> !zombie.isAlive());
        ctx.await(5, "目标死亡后施法结束", () -> !provider.isCasting(maid));
        ctx.run(() -> {
            ctx.check(MaidBeamSync.current(maid) == null).as("目标死亡后光束的同步状态已清空").isTrue();
            ctx.record("continuousTicks", ctx.tick() - started);
            ctx.check(ctx.tick() - started).as("目标死亡时光束已持续的刻数").isLessThan(ArsMagicaLegacyProvider.MAX_CONTINUOUS_TICKS / 2);
            ctx.check(MaidSpellHooks.isOnCooldown(maid, MOD, ArsMagicaFixtures.BEAM_ID)).as("提前结束的光束进入冷却").isTrue();
        });
    }

    @DisplayName("光束施放途中女仆的法术物品被拿走，施法随即结束，光束的同步状态清空")
    @Test
    void continuousStopsWhenItemRemoved(Game game, @Plot.Size(32) @Plot.Centered Plot plot, TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ISpellBookProvider<?, ?> provider = SpellFixtures.provider(ctx, MOD);
        Mob golem = ctx.get(() -> Actors.spawn(ctx, "minecraft:iron_golem", 0, 0, 5, true));
        EntityMaid maid = caster(ctx, provider, ArsMagicaFixtures.spellItem(ArsMagicaFixtures.beam()));
        ctx.run(() -> castAt(provider, maid, golem));
        ctx.await(20, "施法期间女仆带着光束的同步状态", () -> MaidBeamSync.current(maid) != null);
        ctx.run(() -> maid.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY));
        ctx.await(10, "法术物品被拿走后施法结束", () -> !provider.isCasting(maid));
        ctx.run(() -> {
            ctx.check(MaidBeamSync.current(maid) == null).as("法术物品被拿走后光束的同步状态已清空").isTrue();
            ctx.check(golem.isAlive()).as("铁傀儡还活着（施法不是因目标死亡结束的）").isTrue();
        });
    }

    // ---- 公共步骤 ----

    /** 原点处无 AI、主手拿着 book 的女仆，主人是站在身后的测试玩家；等法术物品登记进法术数据后返回（测试线程）。 */
    private static EntityMaid caster(Stage ctx, ISpellBookProvider<?, ?> provider, ItemStack book) {
        ServerPlayer owner = ctx.get(() -> Owners.visitor(ctx, "TlmsArsOwner", 0, 0, -3));
        return caster(ctx, provider, owner, book);
    }

    private static EntityMaid caster(Stage ctx, ISpellBookProvider<?, ?> provider, ServerPlayer owner, ItemStack book) {
        EntityMaid maid = ctx.get(() -> {
            EntityMaid placed = Owners.maid(ctx, owner, 0, 0, 0);
            SpellFixtures.equip(ctx, provider, placed, book);
            return placed;
        });
        // 女仆进世界后的法术物品初始化排在下一个服务端任务里，会重置施法状态，等它跑完再施法
        ctx.ticks(3);
        ctx.await(20, "法术物品登记进女仆的法术数据", () -> {
            IMaidSpellData data = data(provider, maid.getUUID());
            return data != null && data.getSpellBooks().size() == 1;
        });
        return maid;
    }

    /** 与法术战斗任务相同的入口：给提供者设目标，再经法术管理器施法（服务端线程）。 */
    private static void castAt(ISpellBookProvider<?, ?> provider, EntityMaid maid, LivingEntity target) {
        provider.setTarget(maid, target);
        SpellBookManager.getOrCreateManager(maid).castSpell(maid);
    }

    private static IMaidSpellData data(ISpellBookProvider<?, ?> provider, UUID maid) {
        return Reflect.call(provider, ISpellBookProvider.class, "getExistingData", new Class<?>[]{UUID.class}, maid);
    }

    private static List<String> ids(List<MaidSpell> spells) {
        return spells.stream().map(MaidSpell::spellId).toList();
    }

    /** 僵尸周围着火的格数（服务端线程）。 */
    private static int fireBlocks(Stage ctx) {
        int count = 0;
        for (int dx = -FIRE_RADIUS; dx <= FIRE_RADIUS; dx++) {
            for (int dz = 5 - FIRE_RADIUS; dz <= 5 + FIRE_RADIUS; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    if (ctx.level().getBlockState(ctx.rel(dx, dy, dz)).is(BlockTags.FIRE)) {
                        count++;
                    }
                }
            }
        }
        return count;
    }

    private static void clearFire(Stage ctx) {
        for (int dx = -FIRE_RADIUS; dx <= FIRE_RADIUS; dx++) {
            for (int dz = 5 - FIRE_RADIUS; dz <= 5 + FIRE_RADIUS; dz++) {
                for (int dy = 0; dy <= 2; dy++) {
                    if (ctx.level().getBlockState(ctx.rel(dx, dy, dz)).is(BlockTags.FIRE)) {
                        ctx.setBlock(dx, dy, dz, Blocks.AIR);
                    }
                }
            }
        }
    }

    /** 女仆放出、还在飞的法术弹数（服务端线程）。 */
    private static int projectiles(EntityMaid maid) {
        return maid.level().getEntities(maid, maid.getBoundingBox().inflate(24),
                entity -> entity instanceof Projectile projectile && projectile.getOwner() == maid).size();
    }
}
