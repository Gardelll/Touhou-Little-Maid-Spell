package com.github.yimeng261.maidspell.seam;

import com.github.yimeng261.maidspell.network.message.RetreatTransitionAckMessage;
import net.minecraft.server.level.ServerPlayer;

/** 顶替 {@code dimension.RetreatTransition}：客户端的转场回报被丢弃。 */
public final class RetreatTransition {
    private RetreatTransition() {
    }

    public static void onAcknowledged(ServerPlayer player, RetreatTransitionAckMessage message) {
    }
}
