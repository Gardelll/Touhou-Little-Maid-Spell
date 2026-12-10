package com.github.yimeng261.maidspell.dimension;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** 拓境物品上的两个数据组件 */
public final class RetreatImprintComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MaidSpellMod.MOD_ID);

    /** 拓境绑定的隐世之境：所在维度、结构起始区块和结构范围 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> RETREAT_IMPRINT_SOURCE =
            DATA_COMPONENTS.register("retreat_imprint_source", key -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .build());

    /** 拓境在主世界预览过的落点和预览者 */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> RETREAT_IMPRINT_TARGET =
            DATA_COMPONENTS.register("retreat_imprint_target", key -> DataComponentType.<CompoundTag>builder()
                    .persistent(CompoundTag.CODEC)
                    .build());

    private RetreatImprintComponents() {
    }
}
