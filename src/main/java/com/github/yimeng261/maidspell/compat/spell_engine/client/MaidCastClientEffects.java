package com.github.yimeng261.maidspell.compat.spell_engine.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.client.animation.MaidCastingPose;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.fx.Sound;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCaster;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 女仆 Spell Engine 施法在客户端的表现：按同步过来的施法进程给出施法姿势，并在吟唱或持续施法期间
 * 播放法术声明的循环吟唱声。Spell Engine 自己只给玩家做这两件事。
 * <p>
 * 引用了 Spell Engine 的类，只在确认安装了它的客户端上登记。
 */
public final class MaidCastClientEffects {
    /** 每只女仆正在播放的循环吟唱声；女仆离开客户端世界后随键一起回收 */
    private static final Map<EntityMaid, MaidCastingLoopSound> LOOP_SOUNDS = new WeakHashMap<>();

    private MaidCastClientEffects() {
    }

    public static void register() {
        MaidCastingPose.addSource(MaidCastClientEffects::poseOf);
        NeoForge.EVENT_BUS.register(MaidCastClientEffects.class);
    }

    private static MaidCastingPose poseOf(EntityMaid maid) {
        SpellCast.Process process = processOf(maid);
        if (process == null) {
            return MaidCastingPose.NONE;
        }
        return SpellParameters.isChanneled(process.spell().value()) ? MaidCastingPose.CHANNEL : MaidCastingPose.WIND_UP;
    }

    /** 法术在客户端注册表里不存在时当作没有施法 */
    @Nullable
    private static SpellCast.Process processOf(EntityMaid maid) {
        if (!(maid instanceof SpellCaster.Entity caster)) {
            return null;
        }
        SpellCast.Process process = caster.getSpellCastProcess();
        return process == null || process.spell() == null ? null : process;
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof EntityMaid maid && maid.level().isClientSide()) {
            updateLoopSound(maid);
        }
    }

    private static void updateLoopSound(EntityMaid maid) {
        SpellCast.Process process = processOf(maid);
        String castingSpellId = process == null ? null : process.id().toString();
        MaidCastingLoopSound playing = LOOP_SOUNDS.get(maid);
        if (playing != null && (playing.hasEnded() || !playing.spellId().equals(castingSpellId))) {
            playing.end();
            LOOP_SOUNDS.remove(maid);
            playing = null;
        }
        if (playing == null && process != null) {
            MaidCastingLoopSound started = loopSoundFor(maid, castingSpellId, process.spell().value());
            if (started != null) {
                LOOP_SOUNDS.put(maid, started);
                Minecraft.getInstance().getSoundManager().play(started);
            }
        }
    }

    /** 法术没有声明循环吟唱声，或声明的编号不合法时为空 */
    @Nullable
    private static MaidCastingLoopSound loopSoundFor(EntityMaid maid, String spellId, Spell spell) {
        Sound sound = spell.active == null || spell.active.cast == null ? null : spell.active.cast.sound;
        Identifier soundId = sound == null || sound.id() == null ? null : Identifier.tryParse(sound.id());
        if (soundId == null) {
            return null;
        }
        return new MaidCastingLoopSound(maid, spellId, soundId, sound.volume(), sound.randomizedPitch());
    }

    /** 女仆正在播放的循环吟唱声的编号，没有时为空 */
    @Nullable
    public static Identifier loopSoundOf(EntityMaid maid) {
        MaidCastingLoopSound playing = LOOP_SOUNDS.get(maid);
        return playing == null || playing.hasEnded() ? null : playing.soundId();
    }
}
