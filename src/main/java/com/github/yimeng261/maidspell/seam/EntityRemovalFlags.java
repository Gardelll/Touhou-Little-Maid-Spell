package com.github.yimeng261.maidspell.seam;

import net.minecraft.world.entity.Entity;

/** 顶替对 {@code mixin.accessor.EntityInvoker#maidspell$invokeUnsetRemoved} 的调用：不清实体的移除标记。 */
public final class EntityRemovalFlags {
    private EntityRemovalFlags() {
    }

    public static void unsetRemoved(Entity entity) {
    }
}
