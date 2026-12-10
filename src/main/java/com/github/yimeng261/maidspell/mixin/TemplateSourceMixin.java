package com.github.yimeng261.maidspell.mixin;

import com.github.yimeng261.maidspell.worldgen.LegacyTemplateData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.DataFixer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.levelgen.structure.templatesystem.loader.TemplateSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TemplateSource.class)
public abstract class TemplateSourceMixin {
    /**
     * 方块状态在模板解析调色板时就定下来，认不出的方块当场变成空气，所以旧方块的改名必须赶在解析之前；
     * 物品堆的升级又需要模板文件的数据版本，而它只在这里还拿得到。
     */
    @WrapOperation(
            method = "readStructure(Lnet/minecraft/nbt/CompoundTag;)Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/datafix/DataFixTypes;updateToCurrentVersion(Lcom/mojang/datafixers/DataFixer;Lnet/minecraft/nbt/CompoundTag;I)Lnet/minecraft/nbt/CompoundTag;")
    )
    private CompoundTag maidSpell$upgradeLegacyTemplateData(DataFixTypes type, DataFixer fixer, CompoundTag structure, int version,
                                                            Operation<CompoundTag> original) {
        if (!LegacyTemplateData.isOwnTemplateLoading()) {
            return original.call(type, fixer, structure, version);
        }
        return LegacyTemplateData.upgrade(fixer, structure, version, tag -> original.call(type, fixer, tag, version));
    }
}
