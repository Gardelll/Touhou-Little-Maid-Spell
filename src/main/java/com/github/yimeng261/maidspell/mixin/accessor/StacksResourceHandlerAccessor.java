package com.github.yimeng261.maidspell.mixin.accessor;

import net.minecraft.core.NonNullList;
import net.neoforged.neoforge.transfer.StacksResourceHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StacksResourceHandler.class)
public interface StacksResourceHandlerAccessor<S> {
    @Accessor("stacks")
    NonNullList<S> maidspell$getStacks();
}
