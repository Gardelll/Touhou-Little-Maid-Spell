package com.github.yimeng261.maidspell.mixin.tlm;

import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.MaidDeathManager;
import com.github.tartaricacid.touhoulittlemaid.api.bauble.IMaidBauble;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.inventory.handler.BaubleItemHandler;
import com.github.yimeng261.maidspell.utils.MaidReviveEffectCleanup;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.BiPredicate;

/** 女仆死亡时的饰品分发在死亡管理器里，复活饰品生效后的清理挂在那一次分发上。 */
@Mixin(value = MaidDeathManager.class, remap = false)
public class EntityMaidBaubleReviveCleanupMixin {
    @Shadow
    @Final
    private EntityMaid maid;

    @Redirect(
            method = "die",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/github/tartaricacid/touhoulittlemaid/inventory/handler/BaubleItemHandler;fireEvent(Ljava/util/function/BiPredicate;)Z",
                    remap = false
            )
    )
    private boolean maidspell$cleanupAfterBaubleRevive(
            BaubleItemHandler handler,
            BiPredicate<IMaidBauble, ItemStack> function) {
        var effectsBeforeRevive = MaidReviveEffectCleanup.rememberEffectsBeforeBaubleRevive(maid);
        boolean revived = handler.fireEvent(function);
        if (revived) {
            MaidReviveEffectCleanup.cleanupAfterBaubleRevive(maid, effectsBeforeRevive);
        }
        return revived;
    }
}
