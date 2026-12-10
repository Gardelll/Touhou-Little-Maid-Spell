package com.github.yimeng261.maidspell.compat.spell_engine;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.api.SpellWhiteListApi;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.container.SpellContainer;
import net.spell_engine.api.spell.container.SpellContainerHelper;
import net.spell_engine.api.spell.registry.SpellRegistry;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.target.EntityRelations;
import net.spell_engine.internals.target.SpellIntents;
import net.spell_engine.internals.target.SpellTarget;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Spell Engine 的只读查询：认物品、解析法术、判断女仆能否施放以及该对谁施放。
 * <p>
 * 引用了 Spell Engine 的类，只能从反射加载的提供者或其他确认已安装该模组的位置调用。
 */
public final class SpellEngineBridge {
    public static final String MOD_ID = "spell_engine";

    /** 以自身为中心、没有射程的伤害法术按这个距离判断敌人是否够得着 */
    private static final double SELF_CENTERED_FALLBACK_REACH = 3.0;

    private SpellEngineBridge() {
    }

    /** 物品是否带可用的法术容器（法杖、剑、法术书都可能带） */
    public static boolean hasSpellContainer(ItemStack stack) {
        return !stack.isEmpty() && SpellContainerHelper.hasUsableContainer(stack);
    }

    /** 物品容器里女仆能主动施放的法术，按容器里的顺序；法术注册表里已不存在的编号跳过 */
    public static List<Holder<Spell>> castableSpells(ItemStack stack, Level level) {
        SpellContainer container = SpellContainerHelper.containerFromItemStack(stack);
        if (container == null || container.spell_ids().isEmpty()) {
            return List.of();
        }
        Registry<Spell> registry = SpellRegistry.from(level);
        List<Holder<Spell>> spells = new ArrayList<>();
        for (String idText : container.spell_ids()) {
            Identifier id = Identifier.tryParse(idText);
            if (id == null) {
                continue;
            }
            registry.get(id).ifPresent(entry -> {
                if (isCastableByMaid(entry.value())) {
                    spells.add(entry);
                }
            });
        }
        return spells;
    }

    public static String spellId(Holder<Spell> entry) {
        return entry.unwrapKey().map(key -> key.identifier().toString()).orElse("");
    }

    /**
     * 女仆只施放主动法术。蓄力法术靠玩家按住再松开决定威力，近战与附魔箭矢的投送只对玩家生效，
     * 触发型目标没有主动施放的入口，这几类都排除。
     */
    public static boolean isCastableByMaid(Spell spell) {
        if (spell.type != Spell.Type.ACTIVE || spell.active == null || spell.active.cast == null) {
            return false;
        }
        if (spell.active.cast.duration > 0 && spell.active.cast.type == Spell.Active.Cast.Type.CHARGE) {
            return false;
        }
        if (spell.target == null || spell.target.type == Spell.Target.Type.FROM_TRIGGER) {
            return false;
        }
        if (spell.deliver == null) {
            return false;
        }
        return switch (spell.deliver.type) {
            case MELEE, AFFECT_ARROW, SHOOT_ARROW -> false;
            default -> true;
        };
    }

    /** 共享冷却组在本模组冷却表里的键；法术没有分组时为空 */
    @Nullable
    public static String cooldownGroupKey(Spell spell) {
        if (spell.cost == null || spell.cost.cooldown == null) {
            return null;
        }
        String group = spell.cost.cooldown.group;
        return group == null || group.isEmpty() ? null : MOD_ID + ":cooldown_group/" + group;
    }

    /** 法术是否带伤害或减益意图；治疗与伤害兼有的法术按伤害法术对敌施放 */
    public static boolean isHarmful(Spell spell) {
        if (SpellIntents.deliveryIntent(spell).filter(intent -> intent == SpellTarget.Intent.HARMFUL).isPresent()) {
            return true;
        }
        if (spell.impacts == null) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action != null && SpellIntents.impactIntent(impact.action) == SpellTarget.Intent.HARMFUL) {
                return true;
            }
        }
        return false;
    }

    /** 法术的全部效果是否都是治疗：这类法术只在受益者缺血时才值得施放 */
    private static boolean isPureHealing(Spell spell) {
        if (spell.impacts == null || spell.impacts.isEmpty()) {
            return false;
        }
        for (Spell.Impact impact : spell.impacts) {
            if (impact.action == null || impact.action.type != Spell.Impact.Action.Type.HEAL) {
                return false;
            }
        }
        return true;
    }

    /** 女仆施放该法术够得着的距离，已按女仆体型与最大施法距离配置截断 */
    public static double reach(EntityMaid maid, Holder<Spell> entry) {
        Spell spell = entry.value();
        double reach = SpellParameters.getRange(maid, entry) * maid.getScale();
        if (spell.target.type == Spell.Target.Type.AREA && spell.target.area != null) {
            reach *= spell.target.area.horizontal_range_multiplier;
        }
        return Math.min(reach, Config.maxSpellRange);
    }

    /**
     * 按法术的意图与射程决定这一轮能不能施放、对谁施放；不能施放时返回空。
     * <ul>
     *     <li>伤害法术：敌人在射程内且看得见。近战与远程任务用同一条规则，站位不同，够得着的法术自然不同</li>
     *     <li>辅助法术：法术白名单允许时对主人施放，否则对女仆自己；纯治疗法术只在受益者缺血时施放</li>
     * </ul>
     */
    @Nullable
    public static MaidCastPlan plan(EntityMaid maid, Holder<Spell> entry, @Nullable LivingEntity enemy) {
        Spell spell = entry.value();
        String spellId = spellId(entry);
        if (isHarmful(spell)) {
            if (spell.target.type == Spell.Target.Type.CASTER) {
                // 只作用于施法者自身的减益不是女仆该主动用的
                return null;
            }
            if (enemy == null || !enemy.isAlive() || !enemyWithinReach(maid, entry, enemy)) {
                return null;
            }
            return new MaidCastPlan(entry, spellId, enemy, true);
        }

        LivingEntity recipient = chooseRecipient(maid, entry, spellId);
        if (recipient == null) {
            return null;
        }
        if (isPureHealing(spell) && recipient.getHealth() >= recipient.getMaxHealth()) {
            return null;
        }
        return new MaidCastPlan(entry, spellId, recipient, false);
    }

    private static boolean enemyWithinReach(EntityMaid maid, Holder<Spell> entry, LivingEntity enemy) {
        double reach = reach(maid, entry);
        if (reach <= 0) {
            reach = SELF_CENTERED_FALLBACK_REACH;
        }
        return maid.distanceToSqr(enemy) <= reach * reach && maid.hasLineOfSight(enemy);
    }

    /** 辅助法术的受益者：白名单内且主人够得着时是主人，否则是女仆自己；光束打不到自己，没有主人可照时不施放 */
    @Nullable
    private static LivingEntity chooseRecipient(EntityMaid maid, Holder<Spell> entry, String spellId) {
        Spell.Target.Type targetType = entry.value().target.type;
        if (targetType != Spell.Target.Type.CASTER && SpellWhiteListApi.canTargetOwner(maid, spellId)) {
            LivingEntity owner = maid.getOwner();
            if (owner != null && owner.isAlive() && owner.level() == maid.level()) {
                double reach = reach(maid, entry);
                if (maid.distanceToSqr(owner) <= reach * reach && maid.hasLineOfSight(owner)
                        && allowsHelping(entry.value(), maid, owner)) {
                    return owner;
                }
            }
        }
        return targetType == Spell.Target.Type.BEAM ? null : maid;
    }

    /** Spell Engine 自己的敌我表是否允许女仆对该实体施放这个辅助法术 */
    public static boolean allowsHelping(Spell spell, EntityMaid maid, LivingEntity recipient) {
        return EntityRelations.actionAllowed(SpellIntents.focusMode(spell), SpellTarget.Intent.HELPFUL, maid, recipient);
    }
}
