package com.github.yimeng261.maidspell.seam;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

/** 顶替 {@code utils.AnchorCoreProtection}：没有女仆佩戴锚定核心，序列化不设豁免。 */
public final class AnchorCoreProtection {
    private AnchorCoreProtection() {
    }

    public static boolean hasAnchorCore(EntityMaid maid) {
        return false;
    }

    public static void runWithInternalSerialization(EntityMaid maid, Runnable action) {
        action.run();
    }
}
