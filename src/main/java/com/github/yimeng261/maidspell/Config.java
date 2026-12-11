package com.github.yimeng261.maidspell;

import com.github.yimeng261.maidspell.spell.SimplifiedSpellCaster;
import com.github.yimeng261.maidspell.task.SpellCombatFarTask;
import com.github.yimeng261.maidspell.task.SpellCombatMeleeTask;
import net.minecraft.resources.Identifier;
import com.github.yimeng261.maidspell.item.bauble.dreamCatCrystal.DreamCatCrystalBauble;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Set;

/** 按功能拆分后的通用配置门面：各配置文件加载后把值写入这里的静态字段，供其余代码读取。 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public final class Config {
    public static final ModConfigSpec COMBAT_SPEC = ConfigCombat.SPEC;
    public static final ModConfigSpec BAUBLES_SPEC = ConfigBaubles.SPEC;
    public static final ModConfigSpec RETREAT_SPEC = ConfigRetreat.SPEC;
    public static final ModConfigSpec COMPAT_SPEC = ConfigCompat.SPEC;
    public static final ModConfigSpec WORLDGEN_SPEC = ConfigWorldgen.SPEC;

    public static volatile double maxSpellRange;
    public static volatile double meleeRange;
    public static volatile double farRange;
    public static volatile double spellDamageMultiplier;
    public static volatile double coolDownMultiplier;
    public static volatile int meleeAttackInterval;
    public static volatile int farAttackInterval;
    public static volatile List<String> spellBlacklist = List.of();
    public static volatile boolean powerfulFriendlyFireProtection = false;

    public static volatile double silverCercisTrueDamageMultiplier;
    public static volatile double springRingMaxDamageBonus;
    public static volatile double flowCoreHealthRegenRate;
    public static volatile double bleedingHeartHealRatio;
    public static volatile double flowCoreDamageReduction;
    public static volatile double doubleHeartChainShareRatio;
    public static volatile double doubleHeartChainMaxDistance;
    public static volatile double quickChantRingCooldownReduction;
    public static volatile int rockCrystalKnockbackResistance;
    public static volatile int flowCoreTickInterval;
    public static volatile int silverCercisTriggerCount;
    public static volatile int silverCercisCooldownTicks;
    public static volatile int woundRimeBladeRecordTimes;
    public static volatile double hairpinBeneficialEffectExtension;
    public static volatile int hairpinMinExtensionTicks;
    public static volatile int fragrantIngenuityFavorabilityGain;
    public static volatile int fragrantIngenuityBuffDuration;
    public static volatile List<String> fragrantIngenuityEffectBlacklist = List.of();
    public static volatile int springBloomReturnMaxStacks;
    public static volatile int springBloomReturnStackDurationTicks;
    public static volatile int springBloomReturnGainCooldownTicks;
    public static volatile int springBloomReturnTriggerCooldownTicks;
    public static volatile double springBloomReturnDamageThreshold;
    public static volatile double springBloomReturnDamageThresholdRatio;
    public static volatile double springBloomReturnHealRatio;
    public static volatile double springBloomReturnCooldownRefundRatio;
    public static volatile double chaosBookTrueDamageMin;
    public static volatile double chaosBookTrueDamagePercent;
    public static volatile int chaosBookDamageSplitCount;
    public static volatile double chaosBookMinSplitDamage;
    public static volatile double soulBookDamageThresholdPercent;
    public static volatile int soulBookDamageIntervalThreshold;
    public static volatile double floatingFoxLeafOwnerRange;
    public static volatile double moltenFoxLeafOwnerRange;
    public static volatile List<String> dreamCrystalEffectBlacklist = List.of();
    public static volatile boolean dreamCrystalUseEffectWhitelist;
    public static volatile List<String> dreamCrystalEffectWhitelist = List.of();
    public static volatile List<String> syncedAttributeNamespaces = List.of("spell_power");
    public static volatile boolean dreamCrystalExtraTrueDamageEnabled;

    public static volatile boolean enablePrivateDimensions;
    public static volatile boolean enableSharedQuotaLimit;
    public static volatile boolean disableHostileMobSpawning;
    public static volatile boolean allowAllStructures;
    public static volatile Set<Identifier> allowedStructures = Set.of();
    public static volatile boolean allowMobSpawnsInRetreat;
    public static volatile boolean allowHostileMobSpawnsInRetreat;
    public static volatile int retreatRecordRetentionDays;
    public static volatile boolean autoInstallTlmModelPack;
    public static volatile double arsMagicaCooldownTicksPerMana = 1.0;
    public static volatile boolean arsMagicaAllowBlockChanges;
    public static volatile boolean enableStarfallGarden = true;


    private static volatile boolean combatLoaded;
    private static volatile boolean baublesLoaded;
    private static volatile boolean retreatLoaded;
    private static volatile boolean compatLoaded;
    private static volatile boolean worldgenLoaded;

    private Config() {
    }

    @SubscribeEvent
    static void onLoad(final ModConfigEvent.Loading event) {
        onConfigEvent(event);
    }

    @SubscribeEvent
    static void onReload(final ModConfigEvent.Reloading event) {
        onConfigEvent(event);
    }

    private static void onConfigEvent(ModConfigEvent event) {
        Object spec = event.getConfig().getSpec();
        if (spec == COMBAT_SPEC) {
            ConfigCombat.load();
            combatLoaded = true;
        } else if (spec == BAUBLES_SPEC) {
            ConfigBaubles.load();
            baublesLoaded = true;
        } else if (spec == RETREAT_SPEC) {
            ConfigRetreat.load();
            retreatLoaded = true;
        } else if (spec == COMPAT_SPEC) {
            ConfigCompat.load();
            compatLoaded = true;
        } else if (spec == WORLDGEN_SPEC) {
            ConfigWorldgen.load();
            worldgenLoaded = true;
        } else {
            return;
        }

        if (combatLoaded && baublesLoaded && retreatLoaded && compatLoaded && worldgenLoaded) {
            applyRuntimeValues();
        }
    }

    private static void applyRuntimeValues() {
        SpellCombatMeleeTask.setSpellRange((float) maxSpellRange);
        SpellCombatFarTask.setSpellRange((float) maxSpellRange);
        SimplifiedSpellCaster.MELEE_RANGE = (float) meleeRange;
        SimplifiedSpellCaster.FAR_RANGE = (float) farRange;
        Global.resetCommonDamageCalc();
        Global.resetCommonCoolDownCalc();
        DreamCatCrystalBauble.registerCommonCallbacks();
    }
}
