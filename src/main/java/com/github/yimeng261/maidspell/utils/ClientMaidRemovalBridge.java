package com.github.yimeng261.maidspell.utils;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.UUID;

/**
 * 隔离通用代码对客户端类 ClientMaidRemovalGuard 的直接引用，
 * 避免专用服务端加载客户端专有类。
 */
public final class ClientMaidRemovalBridge {
    private static final boolean IS_CLIENT = FMLEnvironment.getDist().isClient();

    private ClientMaidRemovalBridge() {
    }

    public static boolean protectsIndex(EntityMaid maid) {
        return IS_CLIENT && ClientOnly.protectsIndex(maid);
    }

    public static boolean hasProtectedIndexes() {
        return IS_CLIENT && ClientOnly.hasProtectedIndexes();
    }

    public static boolean isOnClientThread() {
        return IS_CLIENT && ClientOnly.isOnClientThread();
    }

    public static void markProtected(int entityId, UUID uuid) {
        if (IS_CLIENT) {
            ClientOnly.markProtected(entityId, uuid);
        }
    }

    public static void unmark(int entityId, UUID uuid) {
        if (IS_CLIENT) {
            ClientOnly.unmark(entityId, uuid);
        }
    }

    public static void allowRemovalNow(int entityId, UUID uuid) {
        if (IS_CLIENT) {
            ClientOnly.allowRemovalNow(entityId, uuid);
        }
    }

    // 接缝（客户端）：以下方法应逐个转调 ClientMaidRemovalGuard 的同名方法
    private static final class ClientOnly {
        private ClientOnly() {
        }

        private static boolean protectsIndex(EntityMaid maid) {
            return false;
        }

        private static boolean hasProtectedIndexes() {
            return false;
        }

        private static boolean isOnClientThread() {
            return false;
        }

        private static void markProtected(int entityId, UUID uuid) {
        }

        private static void unmark(int entityId, UUID uuid) {
        }

        private static void allowRemovalNow(int entityId, UUID uuid) {
        }
    }
}
