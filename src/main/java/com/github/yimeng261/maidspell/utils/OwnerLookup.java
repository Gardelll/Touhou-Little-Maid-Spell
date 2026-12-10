package com.github.yimeng261.maidspell.utils;

import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class OwnerLookup {
    private OwnerLookup() {
    }

    /** 主人不在线、所在区块未加载时也能取到，不解析实体。 */
    @Nullable
    public static UUID ownerUuid(OwnableEntity entity) {
        EntityReference<LivingEntity> owner = entity.getOwnerReference();
        return owner == null ? null : owner.getUUID();
    }
}
