package com.github.yimeng261.maidspell.spell.data;

import com.github.yimeng261.maidspell.api.IMaidSpellData;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.ArsMagicaLegacyBridge;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 每个女仆的 Ars Magica: Legacy 施法状态：法术物品与冷却在基类里，这里只记正在进行的持续施法。
 */
public class MaidArsMagicaSpellData extends IMaidSpellData {
    private static final Map<UUID, MaidArsMagicaSpellData> MAID_DATA_MAP = new ConcurrentHashMap<>();

    @Nullable
    private ArsMagicaLegacyBridge.MaidSpell continuousSpell;
    private int continuousTicks;
    /** 目标因本次持续施法获得的受击无敌到期的游戏刻 */
    private long targetInvulnerableUntil;

    private MaidArsMagicaSpellData() {
    }

    public static MaidArsMagicaSpellData getOrCreate(UUID maidId) {
        return MAID_DATA_MAP.computeIfAbsent(maidId, id -> new MaidArsMagicaSpellData());
    }

    @Nullable
    public static MaidArsMagicaSpellData get(UUID maidId) {
        return MAID_DATA_MAP.get(maidId);
    }

    public static void remove(UUID maidId) {
        MAID_DATA_MAP.remove(maidId);
    }

    public static void clearAll() {
        MAID_DATA_MAP.clear();
    }

    public void beginContinuous(ArsMagicaLegacyBridge.MaidSpell spell) {
        this.continuousSpell = spell;
        this.continuousTicks = 0;
        this.targetInvulnerableUntil = 0;
        this.isCasting = true;
    }

    @Nullable
    public ArsMagicaLegacyBridge.MaidSpell getContinuousSpell() {
        return continuousSpell;
    }

    /** 本次持续施法已经成功施放的刻数 */
    public int getContinuousTicks() {
        return continuousTicks;
    }

    public void countContinuousTick() {
        continuousTicks++;
    }

    /**
     * 把目标的受击无敌补回上一刻施放后该剩的时长。法术管理器每刻都会把目标的无敌时间清零，
     * 逐刻施放的持续型法术不补回的话每刻都结算一次伤害，是玩家手持同一法术时的十倍。
     */
    public void restoreTargetInvulnerability(LivingEntity target, long gameTime) {
        int remaining = (int) (targetInvulnerableUntil - gameTime);
        if (remaining > target.invulnerableTime) {
            target.invulnerableTime = remaining;
        }
    }

    public void rememberTargetInvulnerability(LivingEntity target, long gameTime) {
        targetInvulnerableUntil = gameTime + target.invulnerableTime;
    }

    @Override
    public void resetCastingState() {
        super.resetCastingState();
        continuousSpell = null;
        continuousTicks = 0;
        targetInvulnerableUntil = 0;
    }
}
