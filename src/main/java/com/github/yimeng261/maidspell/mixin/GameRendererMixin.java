package com.github.yimeng261.maidspell.mixin;

import com.github.yimeng261.maidspell.client.RetreatTransitionClient;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 归隐之地的转场要盖住整帧界面，连界面之后才收集的提示框、调试信息与字幕也在内。 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // extractGui 收集完一帧里全部界面内容后，最后一步才是 applyCursor；NeoForge 的界面事件都在提示框之前
    @Inject(method = "extractGui", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;applyCursor(Lcom/mojang/blaze3d/platform/Window;)V"))
    private void maidspell$coverGuiWithRetreatTransition(CallbackInfo callback, @Local GuiGraphicsExtractor graphics) {
        RetreatTransitionClient.drawOverGui(graphics);
    }
}
