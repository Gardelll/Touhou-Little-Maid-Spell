package com.github.yimeng261.maidspell.utils;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.init.InitDataComponent;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.UUID;

/** 魂符、照片里存的女仆数据。 */
public final class StoredMaidData {
    private StoredMaidData() {
    }

    /** 物品里存的必须是这位女仆本人、且主人一致；序列化被拦下时数据是空的，这里判为不符。 */
    public static boolean matches(ItemStack stack, EntityMaid maid) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        CustomData stored = stack.get(InitDataComponent.MAID_INFO);
        if (stored == null) {
            return false;
        }
        CompoundTag data = stored.copyTag();
        UUID storedId = data.read("UUID", UUIDUtil.CODEC).orElse(null);
        UUID storedOwner = data.read("Owner", UUIDUtil.CODEC).orElse(null);
        return maid.getUUID().equals(storedId) && storedOwner != null
                && storedOwner.equals(OwnerLookup.ownerUuid(maid));
    }
}
