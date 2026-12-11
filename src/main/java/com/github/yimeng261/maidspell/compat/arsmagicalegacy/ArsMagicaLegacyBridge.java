package com.github.yimeng261.maidspell.compat.arsmagicalegacy;

import at.minecraftschurli.mods.arsmagicalegacy.AMServerConfig;
import at.minecraftschurli.mods.arsmagicalegacy.api.ArsMagicaApi;
import at.minecraftschurli.mods.arsmagicalegacy.api.constants.AMRegistries;
import at.minecraftschurli.mods.arsmagicalegacy.api.magic.Affinity;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.PrimarySpellShape;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.Spell;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellCastContext;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellComponent;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellHelper;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellModifier;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellPart;
import at.minecraftschurli.mods.arsmagicalegacy.api.spell.SpellShapeGroup;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMAttachments;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMDataComponents;
import at.minecraftschurli.mods.arsmagicalegacy.init.AMSpells;
import at.minecraftschurli.mods.arsmagicalegacy.item.ArcaneSpellBookItem;
import at.minecraftschurli.mods.arsmagicalegacy.item.SpellBookItem;
import at.minecraftschurli.mods.arsmagicalegacy.item.SpellItem;
import at.minecraftschurli.mods.arsmagicalegacy.spell.component.Effect;
import at.minecraftschurli.mods.arsmagicalegacy.spell.component.Heal;
import at.minecraftschurli.mods.arsmagicalegacy.spell.shape.Beam;
import at.minecraftschurli.mods.arsmagicalegacy.spell.shape.Chain;
import at.minecraftschurli.mods.arsmagicalegacy.spell.shape.Projectile;
import at.minecraftschurli.mods.arsmagicalegacy.spell.shape.Touch;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.api.MaidSpellAllies;
import com.github.yimeng261.maidspell.compat.EntityOwnerGetter;
import com.github.yimeng261.maidspell.compat.MaidSpellAllyResolver;
import com.github.yimeng261.maidspell.mixin.arsmagicalegacy.EffectAccessor;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 对 Ars Magica: Legacy 的全部直接引用。只有它在场时才会被加载：调用方是反射登记的提供者、
 * 按模组条件加载的 mixin，以及先判过模组在场的主人桥接表。
 */
public final class ArsMagicaLegacyBridge {
    public static final String MOD_ID = ArsMagicaApi.MOD_ID;

    private static final Logger LOGGER = LogUtils.getLogger();
    /** 法术弹的射程按速度乘存活时间估算，留一点余量免得弹体刚好在目标身前消失 */
    private static final double PROJECTILE_REACH_MARGIN = 0.9;
    private static final EntityOwnerGetter<Mob> SUMMON_OWNER = new EntityOwnerGetter<>(Mob.class, ArsMagicaLegacyBridge::summonOwner);
    /** 施放时抛过异常的法术，每种只记一次警告 */
    private static final Set<String> FAILED_SPELLS = ConcurrentHashMap.newKeySet();

    private ArsMagicaLegacyBridge() {
    }

    /**
     * 女仆手里的一个可施放法术。
     *
     * @param source         法术所在的物品（单个法术或法术书）
     * @param spellId        冷却与施法钩子用的标识：形状部件与语法部件的注册名，见 {@link #spellId}
     * @param partIds        当前形状组与语法里全部部件的注册名，黑名单按它匹配
     * @param manaCost       一次施放的法力消耗（持续型为每刻），已含奥术法术书的消耗倍率
     * @param statMultiplier 法术书带来的属性倍率
     * @param reach          能打到目标的最大距离，不受限时为正无穷
     */
    public record MaidSpell(Spell spell, ItemStack source, String spellId, List<String> partIds, double manaCost,
                            boolean continuous, double statMultiplier, double reach) {
    }

    public static boolean isSpellItem(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof SpellItem || item instanceof SpellBookItem;
    }

    /**
     * 物品里女仆能施放的法术：单个法术物品就是它自己；法术书取快捷栏那 8 格，其余格子只是存放处，玩家也施放不了。
     */
    public static List<MaidSpell> collectSpells(ItemStack stack, EntityMaid maid) {
        Item item = stack.getItem();
        List<MaidSpell> spells = new ArrayList<>();
        if (item instanceof SpellBookItem) {
            boolean arcane = item instanceof ArcaneSpellBookItem;
            double manaMultiplier = arcane ? AMServerConfig.ARCANE_SPELL_BOOK_MANA_MULTIPLIER.get() : 1;
            double statMultiplier = arcane ? AMServerConfig.ARCANE_SPELL_BOOK_STAT_MULTIPLIER.get() : 1;
            ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            int slots = Math.min(contents.getSlots(), SpellBookItem.HOTBAR_SLOTS);
            for (int slot = 0; slot < slots; slot++) {
                addSpell(spells, contents.getStackInSlot(slot).get(AMDataComponents.SPELL), stack, maid, manaMultiplier, statMultiplier);
            }
        } else if (item instanceof SpellItem) {
            addSpell(spells, stack.get(AMDataComponents.SPELL), stack, maid, 1, 1);
        }
        return spells;
    }

    private static void addSpell(List<MaidSpell> spells, @Nullable Spell spell, ItemStack source, EntityMaid maid,
                                 double manaMultiplier, double statMultiplier) {
        if (spell == null || spell.isEmpty() || spell.isMalformed()) {
            return;
        }
        RegistryAccess registryAccess = maid.registryAccess();
        List<String> partIds = new ArrayList<>();
        String shapeIds = joinPartIds(spell.currentShapeGroup().parts(), partIds);
        String grammarIds = joinPartIds(spell.grammar().parts(), partIds);
        spells.add(new MaidSpell(spell, source, spellId(shapeIds, grammarIds), List.copyOf(partIds),
                spell.getManaCost(registryAccess) * manaMultiplier, spell.isContinuous(), statMultiplier,
                reach(spell, maid, statMultiplier)));
    }

    /** 法术没有注册名，用"形状部件|语法部件"标识，部件之间用逗号；配方相同的法术共用冷却 */
    public static String spellId(String shapeIds, String grammarIds) {
        return shapeIds + '|' + grammarIds;
    }

    private static String joinPartIds(List<SpellPart> parts, List<String> collected) {
        StringBuilder joined = new StringBuilder();
        for (SpellPart part : parts) {
            Identifier id = AMRegistries.SPELL_PARTS.getKey(part);
            String name = id == null ? part.getClass().getName() : id.toString();
            collected.add(name);
            if (!joined.isEmpty()) {
                joined.append(',');
            }
            joined.append(name);
        }
        return joined.toString();
    }

    private static double reach(Spell spell, EntityMaid maid, double statMultiplier) {
        PrimarySpellShape shape = spell.currentShapeGroup().primaryShape();
        if (shape instanceof Touch) {
            return maid.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
        }
        if (shape instanceof Projectile) {
            SpellHelper helper = ArsMagicaApi.spellHelper();
            List<SpellModifier> modifiers = spell.currentShapeGroup().primaryModifiers();
            SpellCastContext context = new SpellCastContext(spell, maid.level(), maid, false, false, statMultiplier);
            double speed = helper.getModifiedStat(AMServerConfig.PROJECTILE_SPEED.get(), AMSpells.SPEED_STAT, modifiers, context);
            double duration = helper.getModifiedStat(AMServerConfig.PROJECTILE_DURATION.get(), AMSpells.DURATION_STAT, modifiers, context);
            return speed * duration * PROJECTILE_REACH_MARGIN;
        }
        return Double.POSITIVE_INFINITY;
    }

    /**
     * 以女仆为施法者施放一次，不耗法力、不给经验：法力与倦怠的上限属性只注册给玩家，女仆的法力恒为零。
     * 法术按施法者朝向瞄准，调用前须先转向目标。
     */
    public static boolean cast(MaidSpell maidSpell, EntityMaid maid) {
        Level level = maid.level();
        Spell spell = maidSpell.spell();
        try {
            if (!ArsMagicaApi.spellHelper().cast(spell, level, maid, false, false, 1, maidSpell.statMultiplier()).isSuccess()) {
                return false;
            }
        } catch (RuntimeException e) {
            // 部件按玩家施法写成时，可能读女仆没有的属性或附加数据
            if (FAILED_SPELLS.add(maidSpell.spellId())) {
                LOGGER.warn("[MaidSpell] Ars Magica spell {} cannot be cast by a maid", maidSpell.spellId(), e);
            }
            return false;
        }
        playCastSound(spell, level, maid);
        return true;
    }

    /**
     * 持续施放这个法术时该画的光束：只有光束与锁链两种形状有，其余形状返回 null。
     * 颜色的取法与 Ars Magica 画玩家的光束时相同；锁链顺次跳到的实体按它施法时的规则算出。
     */
    @Nullable
    public static MaidBeamSync.Beam beam(MaidSpell maidSpell, EntityMaid maid, LivingEntity target) {
        Spell spell = maidSpell.spell();
        SpellShapeGroup shapeGroup = spell.currentShapeGroup();
        PrimarySpellShape shape = shapeGroup.primaryShape();
        boolean chain = shape instanceof Chain;
        if (!chain && !(shape instanceof Beam)) {
            return null;
        }
        List<SpellModifier> modifiers = shapeGroup.primaryModifiers();
        int color = 0xff000000 | ArsMagicaApi.spellHelper().getColor(modifiers, spell, spell.activeShapeGroup());
        List<Integer> targetIds = new ArrayList<>();
        targetIds.add(target.getId());
        if (chain) {
            SpellCastContext context = new SpellCastContext(spell, maid.level(), maid, false, false, maidSpell.statMultiplier());
            for (Entity linked : Chain.getEntities(target, modifiers, context, maid)) {
                targetIds.add(linked.getId());
            }
        }
        return new MaidBeamSync.Beam(color, targetIds);
    }

    private static void playCastSound(Spell spell, Level level, EntityMaid maid) {
        RegistryAccess registryAccess = level.registryAccess();
        Affinity affinity = AMRegistries.affinities(registryAccess).getValue(spell.grammar().primaryAffinity(registryAccess));
        if (affinity == null) {
            return;
        }
        Optional<Holder<SoundEvent>> sound = spell.isContinuous() ? affinity.loopSound() : affinity.castSound();
        sound.ifPresent(event -> level.playSeededSound(null, maid, event, SoundSource.NEUTRAL, 1f, 1f, level.getRandom().nextLong()));
    }

    /**
     * 女仆一方的法术部件是否该跳过这次命中。
     * <ul>
     *     <li>命中友军：只让治疗与有益效果通过。伤害本身由友伤事件拦截，这里拦的是不经伤害事件的减益、击退、点燃等</li>
     *     <li>命中方块：以方块为对象的部件不生效，除非配置放行。点燃的地面、挖开的坑不分敌我，会烧到、困住主人一方</li>
     * </ul>
     */
    public static boolean skipsComponent(SpellComponent component, SpellCastContext context) {
        LivingEntity caster = context.caster();
        if (caster == null || !MaidSpellAllyResolver.isOwnedBy(caster, EntityMaid.class)) {
            return false;
        }
        if (context.hitResult() instanceof BlockHitResult) {
            return !Config.arsMagicaAllowBlockChanges
                    && (component instanceof SpellComponent.CastBlock || component instanceof SpellComponent.CastBoth);
        }
        return context.hitResult() instanceof EntityHitResult hit && hit.getEntity() != caster
                && MaidSpellAllies.areFriendly(caster, hit.getEntity()) && !isBeneficial(component);
    }

    /** 施法者是女仆一方（女仆或追溯到女仆的实体）且 {@code target} 是其友军 */
    public static boolean sparesAlly(@Nullable Entity caster, Entity target) {
        return caster != null && MaidSpellAllyResolver.isOwnedBy(caster, EntityMaid.class)
                && MaidSpellAllies.areFriendly(caster, target);
    }

    private static boolean isBeneficial(SpellComponent component) {
        if (component instanceof Heal) {
            return true;
        }
        return component instanceof Effect effect
                && ((EffectAccessor) effect).maidspell$effect().value().getCategory() == MobEffectCategory.BENEFICIAL;
    }

    /** 召唤物的主人记在实体附加数据里，任何生物都可能是召唤物 */
    @Nullable
    public static EntityOwnerGetter<?> summonOwnerGetter(Class<?> type) {
        return Mob.class.isAssignableFrom(type) ? SUMMON_OWNER : null;
    }

    @Nullable
    private static Entity summonOwner(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level)) {
            return null;
        }
        UUID ownerId = mob.getExistingDataOrNull(AMAttachments.SUMMON_OWNER);
        return ownerId == null || ownerId.equals(Util.NIL_UUID) ? null : level.getEntity(ownerId);
    }
}
