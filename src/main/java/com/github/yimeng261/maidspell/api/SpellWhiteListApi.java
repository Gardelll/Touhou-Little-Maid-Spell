package com.github.yimeng261.maidspell.api;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;

import java.util.Set;

/**
 * 法术白名单：名单内的法术可以对主人施放。本版本没有法术白名单饰品，两个查询恒为空结果。
 *
 * @since API 1
 */
public final class SpellWhiteListApi {
    private SpellWhiteListApi() {
    }

    /**
     * 女仆可对主人施放的法术 id（带命名空间），不可变；本版本恒为空
     */
    public static Set<String> getOwnerCastableSpellIds(EntityMaid maid) {
        return Set.of();
    }

    /**
     * 该法术是否在白名单内、可对主人施放
     */
    public static boolean canTargetOwner(EntityMaid maid, String spellId) {
        return getOwnerCastableSpellIds(maid).contains(spellId);
    }
}
