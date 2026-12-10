package com.github.yimeng261.maidspell.mixin.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidTeleportManager;
import com.github.yimeng261.maidspell.item.MaidSpellItems;
import com.github.yimeng261.maidspell.spell.manager.BaubleStateManager;
import com.github.yimeng261.maidspell.utils.FoxLeafSurfaceHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 戴熔岩狐叶的女仆可以传送到岩浆表面：落点判定在传送管理器里。 */
@Mixin(value = MaidTeleportManager.class, remap = false)
public class MaidTeleportManagerFoxLeafMixin {
    @Shadow
    @Final
    private EntityMaid maid;

    @Inject(method = "canTeleportTo(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void maidspell$allowMoltenFoxLeafTeleport(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!BaubleStateManager.hasBauble(maid, MaidSpellItems.MOLTEN_FOX_LEAF)) {
            return;
        }

        boolean lavaSurface = FoxLeafSurfaceHelper.isFluidSurface(maid.level(), pos, FluidTags.LAVA);
        if (!lavaSurface) {
            return;
        }

        BlockPos delta = pos.subtract(maid.blockPosition());
        cir.setReturnValue(maid.level().noCollision(maid, maid.getBoundingBox().move(delta)));
    }
}
