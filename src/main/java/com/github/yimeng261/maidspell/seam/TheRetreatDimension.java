package com.github.yimeng261.maidspell.seam;

import net.minecraft.resources.Identifier;

/** 顶替 {@code dimension.TheRetreatDimension}：没有任何维度被当作独立归隐之地。 */
public final class TheRetreatDimension {
    private TheRetreatDimension() {
    }

    public static boolean isPrivateRetreatDimension(Identifier dimensionLocation) {
        return false;
    }
}
