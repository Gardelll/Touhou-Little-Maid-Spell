package com.github.yimeng261.maidspell.spell.manager;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.mojang.logging.LogUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;
import org.slf4j.Logger;


/**
 * 饰品状态管理器
 * 定期检测女仆饰品的变化，特别是法术增强饰品的卸下
 */
public class BaubleStateManager {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static boolean hasBauble(EntityMaid maid, ItemStack stack) {
        return hasBauble(maid, stack.getItem());
    }

    public static boolean hasBauble(EntityMaid maid, DeferredItem<Item> item) {
        return hasBauble(maid, item.get());
    }

    public static boolean hasBauble(EntityMaid maid, Item item) {
        // 女仆的父类构造函数里就会写生命、读属性，那时物品管理器还没创建
        return maid.getItemManager() != null && maid.getMaidBauble().containsItem(item);
    }

}