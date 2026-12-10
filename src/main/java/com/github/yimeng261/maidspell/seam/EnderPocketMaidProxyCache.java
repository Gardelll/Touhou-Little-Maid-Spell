package com.github.yimeng261.maidspell.seam;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/** 顶替 {@code item.bauble.enderPocket.EnderPocketMaidProxyCache}：不保存代理，查找恒为空。 */
public final class EnderPocketMaidProxyCache {
    private EnderPocketMaidProxyCache() {
    }

    public static void store(Level currentLevel, EntityMaid proxy) {
    }

    @Nullable
    public static EntityMaid find(Level currentLevel, int entityId) {
        return null;
    }

    public static void clear() {
    }
}
