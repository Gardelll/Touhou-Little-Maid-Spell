package com.github.yimeng261.maidspell.compat.spell_engine.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * 跟着女仆移动的循环吟唱声，施法结束或女仆离开客户端世界时停下。
 */
public final class MaidCastingLoopSound extends AbstractTickableSoundInstance {
    private final EntityMaid maid;
    private final String spellId;
    private boolean ended;

    public MaidCastingLoopSound(EntityMaid maid, String spellId, Identifier soundId, float volume, float pitch) {
        super(SoundEvent.createVariableRangeEvent(soundId), maid.getSoundSource(), SoundInstance.createUnseededRandom());
        this.maid = maid;
        this.spellId = spellId;
        this.volume = volume;
        this.pitch = pitch;
        this.looping = true;
        this.delay = 0;
        follow();
    }

    /** 这段吟唱声属于哪个法术 */
    public String spellId() {
        return spellId;
    }

    public Identifier soundId() {
        return getIdentifier();
    }

    /** 施法结束；声音引擎在下一刻把它停掉 */
    public void end() {
        ended = true;
    }

    public boolean hasEnded() {
        return ended || maid.isRemoved();
    }

    /** 音量被调成零时也要登记进声音引擎，施法中途调回音量才接得上 */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public boolean canPlaySound() {
        return !maid.isSilent();
    }

    @Override
    public void tick() {
        if (hasEnded()) {
            stop();
        } else {
            follow();
        }
    }

    private void follow() {
        x = maid.getX();
        y = maid.getY();
        z = maid.getZ();
    }
}
