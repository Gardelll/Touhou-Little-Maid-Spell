package com.github.yimeng261.maidspell.utils;

import com.github.yimeng261.maidspell.mixin.accessor.StacksResourceHandlerAccessor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/**
 * 取物品处理器实际持有的那份物品。处理器的公开读取只给副本，
 * 把运行态写在物品组件上、或要原地改耐久的代码必须改到实物上才会留下来。
 */
public final class LiveStacks {
    private LiveStacks() {
    }

    @SuppressWarnings("unchecked")
    public static ItemStack get(ItemStacksResourceHandler handler, int index) {
        return ((StacksResourceHandlerAccessor<ItemStack>) handler).maidspell$getStacks().get(index);
    }
}
