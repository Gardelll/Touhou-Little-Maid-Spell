package com.github.yimeng261.maidspell.item.bauble.spellCore;

import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.utils.SyncedAttributes;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 法术强化饰品实现
 * 把主人高于默认值的那部分属性加到女仆身上，作用的属性见 {@link SyncedAttributes}
 * 直接对比女仆当前 modifier 数值，避免玩家级共享缓存导致多女仆串状态
 */
public class SpellEnhancementBauble implements IMaidBauble {
    /** 修饰符按属性实例各存一份，所有属性共用一个编号不会互相覆盖 */
    private static final Identifier MODIFIER_ID =
            Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "spell_enhancement_core");
    private static final int REFRESH_INTERVAL_TICKS = 40;

    @Override
    public void onTick(EntityMaid maid, ItemStack baubleItem) {
        if (maid.level().isClientSide() || maid.tickCount % REFRESH_INTERVAL_TICKS != 0) {
            return;
        }

        LivingEntity owner = maid.getOwner();
        if (!(owner instanceof Player player)) {
            return;
        }

        updateMaidEnhancements(maid, player);
    }

    @Override
    public void onTakeOff(EntityMaid maid, ItemStack baubleItem) {
        SyncedAttributes.removeModifierEverywhere(maid, MODIFIER_ID);
    }

    private void updateMaidEnhancements(EntityMaid maid, Player player) {
        for (Holder<Attribute> attribute : SyncedAttributes.deselected()) {
            AttributeInstance maidAttribute = maid.getAttribute(attribute);
            if (maidAttribute != null) {
                maidAttribute.removeModifier(MODIFIER_ID);
            }
        }

        for (Holder<Attribute> attribute : SyncedAttributes.selected()) {
            AttributeInstance maidAttribute = maid.getAttribute(attribute);
            AttributeInstance playerAttribute = player.getAttribute(attribute);
            if (maidAttribute == null) {
                continue;
            }

            double bonus = playerAttribute == null
                    ? 0.0D
                    : Math.max(0.0D, playerAttribute.getValue() - attribute.value().getDefaultValue());
            AttributeModifier currentModifier = maidAttribute.getModifier(MODIFIER_ID);
            if (bonus <= 0) {
                if (currentModifier != null) {
                    maidAttribute.removeModifier(MODIFIER_ID);
                }
                continue;
            }

            if (currentModifier != null && Double.compare(currentModifier.amount(), bonus) == 0) {
                continue;
            }

            maidAttribute.addOrUpdateTransientModifier(new AttributeModifier(
                    MODIFIER_ID,
                    bonus,
                    AttributeModifier.Operation.ADD_VALUE
            ));
        }
    }
}
