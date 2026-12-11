package com.github.yimeng261.maidspell.spell.providers;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.Config;
import com.github.yimeng261.maidspell.api.ISpellBookProvider;
import com.github.yimeng261.maidspell.api.MaidSpellHooks;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge.MaidSpell;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.MaidBeamSync;
import com.github.yimeng261.maidspell.spell.data.MaidArsMagicaSpellData;
import com.github.yimeng261.maidspell.utils.IdMatcher;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Ars Magica: Legacy 的法术提供者：女仆施放单个法术物品里的法术，以及法术书快捷栏里的法术。
 * 瞬发法术当刻施放；持续型法术（光束、引导）开始后逐刻施放，到时长上限或目标失效时结束。
 */
public class ArsMagicaLegacyProvider extends ISpellBookProvider<MaidArsMagicaSpellData, MaidSpell> {
    public static final String MOD_ID = "arsmagicalegacy";
    /** 持续型法术一次最多施放的刻数 */
    public static final int MAX_CONTINUOUS_TICKS = 60;
    public static final int MIN_COOLDOWN_TICKS = 20;
    public static final int MAX_COOLDOWN_TICKS = 1200;
    /** 施放失败的法术过这么久再试，免得每个攻击间隔都重试同一个放不出来的法术 */
    public static final int FAILED_CAST_RETRY_TICKS = 20;

    private static volatile List<String> blacklistSource = List.of();
    private static volatile IdMatcher blacklist = IdMatcher.empty();

    public ArsMagicaLegacyProvider() {
        super(MaidArsMagicaSpellData::getOrCreate, MaidArsMagicaSpellData::get,
                MaidArsMagicaSpellData::remove, MaidArsMagicaSpellData::clearAll, MaidSpell.class);
    }

    /** 单个法术物品、法术书与奥术法术书是三个物品类，算作同一种法术书 */
    @Override
    public String getExclusiveGroup(ItemStack spellBook) {
        return MOD_ID;
    }

    @Override
    public boolean isSpellBook(ItemStack itemStack) {
        return itemStack != null && !itemStack.isEmpty() && ArsMagicaLegacyBridge.isSpellItem(itemStack);
    }

    @Override
    protected List<MaidSpell> collectSpellFromSingleSpellBook(ItemStack spellBook, EntityMaid maid) {
        return isSpellBook(spellBook) ? ArsMagicaLegacyBridge.collectSpells(spellBook, maid) : List.of();
    }

    @Override
    protected void initiateCasting(EntityMaid maid) {
        MaidArsMagicaSpellData data = getExistingData(maid);
        LivingEntity target = data == null ? null : data.getTarget();
        if (target == null) {
            return;
        }
        List<MaidSpell> candidates = castableSpells(maid, data, target);
        if (candidates.isEmpty()) {
            return;
        }
        MaidSpell spell = candidates.get(maid.getRandom().nextInt(candidates.size()));
        maid.swing(InteractionHand.MAIN_HAND);
        if (spell.continuous()) {
            data.beginContinuous(spell);
            return;
        }
        updatePreciseOrientation(maid, target);
        if (ArsMagicaLegacyBridge.cast(spell, maid)) {
            MaidSpellHooks.applyCooldown(maid, MOD_ID, spell.spellId(), cooldownTicks(spell.manaCost(), 0));
            MaidSpellHooks.onSpellCast(maid, MOD_ID, spell.spellId(), target);
        } else {
            MaidSpellHooks.applyCooldown(maid, MOD_ID, spell.spellId(), FAILED_CAST_RETRY_TICKS);
        }
    }

    @Override
    public void processContinuousCasting(EntityMaid maid) {
        MaidArsMagicaSpellData data = getExistingData(maid);
        if (data == null || !data.isCasting()) {
            return;
        }
        MaidSpell spell = data.getContinuousSpell();
        LivingEntity target = data.getTarget();
        if (spell == null || target == null || !target.isAlive() || target.level() != maid.level()
                || !holdsSource(data, spell) || !withinReach(maid, target, spell)) {
            stopCasting(maid);
            return;
        }
        updatePreciseOrientation(maid, target);
        long gameTime = maid.level().getGameTime();
        data.restoreTargetInvulnerability(target, gameTime);
        boolean success = ArsMagicaLegacyBridge.cast(spell, maid);
        data.rememberTargetInvulnerability(target, gameTime);
        if (!success) {
            stopCasting(maid);
            return;
        }
        if (data.getContinuousTicks() == 0) {
            MaidSpellHooks.onSpellCast(maid, MOD_ID, spell.spellId(), target);
        }
        // 锁链跳到的实体逐刻在变，每刻重算；内容没变时不会重发
        MaidBeamSync.declare(maid, ArsMagicaLegacyBridge.beam(spell, maid, target));
        data.countContinuousTick();
        if (data.getContinuousTicks() >= MAX_CONTINUOUS_TICKS) {
            stopCasting(maid);
        }
    }

    @Override
    public void stopCasting(EntityMaid maid) {
        MaidBeamSync.declare(maid, null);
        MaidArsMagicaSpellData data = getExistingData(maid);
        if (data == null || !data.isCasting()) {
            return;
        }
        MaidSpell spell = data.getContinuousSpell();
        int castTicks = data.getContinuousTicks();
        data.resetCastingState();
        if (spell != null) {
            int cooldown = castTicks > 0 ? cooldownTicks(spell.manaCost(), castTicks) : FAILED_CAST_RETRY_TICKS;
            MaidSpellHooks.applyCooldown(maid, MOD_ID, spell.spellId(), cooldown);
        }
    }

    /**
     * 冷却 = 法力消耗 × 配置的折算系数。持续型法术的法力消耗是每刻的，按施放的秒数（不足一秒算一秒）折算；
     * {@code continuousTicks} 为 0 表示瞬发。
     */
    public static int cooldownTicks(double manaCost, int continuousTicks) {
        double seconds = continuousTicks > 0 ? Math.max(1.0, continuousTicks / 20.0) : 1.0;
        long ticks = Math.round(manaCost * Config.arsMagicaCooldownTicksPerMana * seconds);
        return (int) Mth.clamp(ticks, MIN_COOLDOWN_TICKS, MAX_COOLDOWN_TICKS);
    }

    private List<MaidSpell> castableSpells(EntityMaid maid, MaidArsMagicaSpellData data, LivingEntity target) {
        IdMatcher blacklist = currentBlacklist();
        List<MaidSpell> castable = new ArrayList<>();
        for (MaidSpell spell : collectSpellFromAvailableSpellBooks(maid)) {
            if (!data.isSpellOnCooldown(spell.spellId()) && !isBlacklisted(blacklist, spell) && withinReach(maid, target, spell)) {
                castable.add(spell);
            }
        }
        return castable;
    }

    private static boolean holdsSource(MaidArsMagicaSpellData data, MaidSpell spell) {
        for (ItemStack book : data.getSpellBooks()) {
            if (book == spell.source()) {
                return true;
            }
        }
        return false;
    }

    /** 法术从女仆眼部沿朝向射出，按眼部到目标碰撞箱的距离判断够不够得着 */
    private static boolean withinReach(EntityMaid maid, LivingEntity target, MaidSpell spell) {
        double reach = spell.reach();
        return reach == Double.POSITIVE_INFINITY
                || target.getBoundingBox().distanceToSqr(maid.getEyePosition()) <= reach * reach;
    }

    private static IdMatcher currentBlacklist() {
        List<String> source = Config.spellBlacklist;
        if (source != blacklistSource) {
            blacklist = IdMatcher.from(source);
            blacklistSource = source;
        }
        return blacklist;
    }

    /**
     * 法术黑名单在这里的含义：法术是玩家自组的，没有注册名，条目按部件注册名匹配，
     * 含有任一被列部件的法术整个不施放；条目也可以匹配完整的法术标识。
     */
    private static boolean isBlacklisted(IdMatcher blacklist, MaidSpell spell) {
        if (blacklist == IdMatcher.empty()) {
            return false;
        }
        if (blacklist.matches(spell.spellId())) {
            return true;
        }
        for (String partId : spell.partIds()) {
            if (blacklist.matches(partId)) {
                return true;
            }
        }
        return false;
    }
}
