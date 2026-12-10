package com.github.yimeng261.maidspell.mixin;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.worldgen.LegacyTemplateData;
import com.github.yimeng261.maidspell.worldgen.accessor.StructureTemplateAccessor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(StructureTemplateManager.class)
public abstract class StructureTemplateManagerMixin {
    /** 模板标签的解析处不知道模板编号，读取前先在本线程标出是不是本模组的模板。 */
    @Inject(method = "tryLoad", at = @At("HEAD"))
    private void maidSpell$beginTemplateLoad(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        LegacyTemplateData.setOwnTemplateLoading(MaidSpellMod.MOD_ID.equals(id.getNamespace()));
    }

    /** 本模组命名空间的模板加载后打上标记，放置实体时据此补上乘客。 */
    @Inject(method = "tryLoad", at = @At("RETURN"))
    private void maidSpell$markOwnTemplate(Identifier id, CallbackInfoReturnable<Optional<StructureTemplate>> cir) {
        LegacyTemplateData.setOwnTemplateLoading(false);
        if (MaidSpellMod.MOD_ID.equals(id.getNamespace())) {
            cir.getReturnValue().ifPresent(StructureTemplateAccessor::markOwn);
        }
    }
}
