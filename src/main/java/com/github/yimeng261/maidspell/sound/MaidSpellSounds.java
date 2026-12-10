package com.github.yimeng261.maidspell.sound;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 女仆法术音效注册
 */
public class MaidSpellSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
        DeferredRegister.create(Registries.SOUND_EVENT, MaidSpellMod.MOD_ID);

    // 铃声音效
    public static final DeferredHolder<SoundEvent, SoundEvent> WIND_SEEKING_BELL = SOUNDS.register("wind_seeking_bell",
        () -> SoundEvent.createFixedRangeEvent(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "wind_seeking_bell"),16f));

    /** 战斗曲唱片（「b 小调第十协奏曲」）的曲目。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> STELLAR_WITCH_MUSIC = SOUNDS.register("music.stellar_witch",
            () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "music.stellar_witch")));

    /** 星途终岸唱片的曲目。 */
    public static final DeferredHolder<SoundEvent, SoundEvent> STARFALL_ENDSHORE_MUSIC =
            SOUNDS.register("music.starfall_endshore",
                    () -> SoundEvent.createVariableRangeEvent(
                            Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "music.starfall_endshore")));
}
