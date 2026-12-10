package com.github.yimeng261.maidspell.item;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.item.bauble.spellOverlimitCore.SpellOverlimitCore;
import com.github.yimeng261.maidspell.item.bauble.spellRangeTable.SpellRangeTable;
import com.github.yimeng261.maidspell.item.taskIcon.FarTaskIcon;
import com.github.yimeng261.maidspell.item.taskIcon.MeleeTaskIcon;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 女仆法术饰品物品注册
 */
public class MaidSpellItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MaidSpellMod.MOD_ID);

    public static final DeferredItem<Item> SPELL_OVERLIMIT_CORE = ITEMS.register("spell_overlimit_core", SpellOverlimitCore::new);
    public static final DeferredItem<Item> SPELL_RANGE_TABLE = ITEMS.register("spell_range_table", SpellRangeTable::new);

    // 任务图标物品
    public static final DeferredItem<Item> MELEE_TASK_ICON = ITEMS.register("melee_task_icon", MeleeTaskIcon::new);
    public static final DeferredItem<Item> FAR_TASK_ICON = ITEMS.register("far_task_icon", FarTaskIcon::new);

    /**
     * 注册物品
     */
    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }

    public static String itemDesc(DeferredItem<Item> item) {
        return Util.makeDescriptionId("item", item.getId());
    }
}
