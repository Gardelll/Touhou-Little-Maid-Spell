package com.github.yimeng261.maidspell.mixin.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.item.ItemCamera;
import com.github.yimeng261.maidspell.utils.AnchorCoreProtection;
import com.github.yimeng261.maidspell.utils.MaidHardRemovalProtection;
import com.github.yimeng261.maidspell.utils.StoredMaidData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/**
 * 相机收起女仆按事务处理：照片先扣下不进背包，照片数据校验通过且女仆确实被移除后才把照片交给玩家；
 * 任一步失败都不出照片、恢复女仆的家模式并返回失败，避免照片与女仆同时存在。
 */
@Mixin(ItemCamera.class)
public abstract class ItemCameraMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/github/tartaricacid/touhoulittlemaid/util/MaidItemStorageHelper;saveMaid(Lnet/minecraft/world/item/ItemStack;Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;Ljava/util/function/Consumer;)V"))
    private void maidspell$capturePhotoForAuthorizedCamera(ItemStack photo, EntityMaid maid, Consumer<CompoundTag> tagEditor,
                                                           Operation<Void> original,
                                                           @Share("maidspell$capturedPhoto") LocalRef<ItemStack> capturedPhoto,
                                                           @Share("maidspell$previousHomeMode") LocalBooleanRef previousHomeMode) {
        capturedPhoto.set(ItemStack.EMPTY);
        // 女仆的移除归服务端处理，客户端不预测
        if (maid.level().isClientSide()) {
            return;
        }

        // 存入照片会把家模式关掉，收起失败时要还原。
        boolean wasHomeMode = maid.isHomeModeEnable();
        previousHomeMode.set(wasHomeMode);
        try {
            AnchorCoreProtection.runWithInternalSerialization(maid, () -> original.call(photo, maid, tagEditor));
        } catch (RuntimeException e) {
            maid.setHomeModeEnable(wasHomeMode);
            throw e;
        }
        if (StoredMaidData.matches(photo, maid)) {
            capturedPhoto.set(photo);
        } else {
            maid.setHomeModeEnable(wasHomeMode);
        }
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Inventory;placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;)V"))
    private void maidspell$deferCameraPhoto(Inventory inventory, ItemStack photo, Operation<Void> original) {
        // 照片在女仆确认移除之后由 maidspell$commitCameraPhotoOrFail 交给玩家
    }

    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;discard()V"))
    private void maidspell$authorizeCameraDiscard(EntityMaid maid, Operation<Void> original,
                                                  @Share("maidspell$capturedPhoto") LocalRef<ItemStack> capturedPhoto,
                                                  @Share("maidspell$previousHomeMode") LocalBooleanRef previousHomeMode,
                                                  @Share("maidspell$cameraRemoved") LocalBooleanRef cameraRemoved) {
        ItemStack photo = capturedPhoto.get();
        if (photo == null || photo.isEmpty()) {
            cameraRemoved.set(false);
            return;
        }

        MaidHardRemovalProtection.runAuthorizedRemoval(maid, () -> original.call(maid));
        boolean removed = maid.isRemoved();
        cameraRemoved.set(removed);
        if (!removed) {
            maid.setHomeModeEnable(previousHomeMode.get());
        }
    }

    @Inject(method = "use", cancellable = true, at = @At(value = "INVOKE",
            target = "Lcom/github/tartaricacid/touhoulittlemaid/entity/passive/EntityMaid;discard()V",
            shift = At.Shift.AFTER))
    private void maidspell$commitCameraPhotoOrFail(Level worldIn, Player playerIn, InteractionHand handIn,
                                                   CallbackInfoReturnable<InteractionResult> cir,
                                                   @Share("maidspell$capturedPhoto") LocalRef<ItemStack> capturedPhoto,
                                                   @Share("maidspell$cameraRemoved") LocalBooleanRef cameraRemoved) {
        ItemStack photo = capturedPhoto.get();
        if (photo == null || photo.isEmpty() || !cameraRemoved.get()) {
            cir.setReturnValue(InteractionResult.FAIL);
            return;
        }

        playerIn.getInventory().placeItemBackInInventory(photo);
    }
}
