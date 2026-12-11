package com.github.yimeng261.maidspell.spell;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.utils.OwnerLookup;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 女仆的辅助法术（治疗、增益）可以主动对谁施放：女仆自己和她的主人，其他玩家与其他生物都不算。
 * <p>
 * 各法术提供者挑选辅助法术的施放对象、判断要不要施放时都以这里为准，不各自判断。
 * 这里只回答"谁有资格"，距离、视线以及法术模组自己的敌我表由提供者按具体法术另行检查。
 */
public final class SupportSpellRecipients {
    private SupportSpellRecipients() {
    }

    /** 该实体是否是这只女仆辅助法术的受益对象：女仆自己或她的主人 */
    public static boolean isRecipient(EntityMaid maid, @Nullable LivingEntity candidate) {
        if (candidate == null) {
            return false;
        }
        if (candidate == maid) {
            return true;
        }
        // 按 UUID 比：主人重生、换维度后是另一个实体对象
        UUID ownerId = OwnerLookup.ownerUuid(maid);
        return ownerId != null && ownerId.equals(candidate.getUUID());
    }

    /** 主人此刻能作为施放对象时返回主人（存活、不是旁观者、与女仆在同一个世界），否则为 null */
    @Nullable
    public static LivingEntity ownerRecipient(EntityMaid maid) {
        LivingEntity owner = maid.getOwner();
        if (owner == null || !owner.isAlive() || owner.isSpectator() || owner.level() != maid.level()) {
            return null;
        }
        return owner;
    }
}
