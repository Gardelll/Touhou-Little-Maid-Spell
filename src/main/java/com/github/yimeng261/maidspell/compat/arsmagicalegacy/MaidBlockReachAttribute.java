package com.github.yimeng261.maidspell.compat.arsmagicalegacy;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

/**
 * 装了 Ars Magica: Legacy 时给女仆补上方块交互距离属性：它的触碰形状没碰到实体时会读施法者的这项属性，
 * 而原版只给玩家注册，女仆读它会抛异常。本类随模组总线自动订阅，不引用 Ars Magica 的类。
 */
@EventBusSubscriber(modid = MaidSpellMod.MOD_ID)
public final class MaidBlockReachAttribute {
    private MaidBlockReachAttribute() {
    }

    @SubscribeEvent
    public static void onAttributeModification(EntityAttributeModificationEvent event) {
        if (ModList.get().isLoaded("arsmagicalegacy") && !event.has(EntityMaid.TYPE, Attributes.BLOCK_INTERACTION_RANGE)) {
            event.add(EntityMaid.TYPE, Attributes.BLOCK_INTERACTION_RANGE);
        }
    }
}
