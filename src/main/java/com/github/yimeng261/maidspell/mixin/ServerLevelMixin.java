package com.github.yimeng261.maidspell.mixin;

import com.github.yimeng261.maidspell.worldgen.accessor.RandomStateAccessor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.Executor;

/**
 * 维度创建时把维度记到它的 RandomState 上：结构选址只拿得到 RandomState，
 * 而定位命令可能在该维度生成第一个区块之前就触发选址，所以不能等到区块生成时再记。
 */
@Mixin(ServerLevel.class)
public class ServerLevelMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void maidspell$rememberDimensionOnRandomState(
            MinecraftServer server,
            Executor executor,
            LevelStorageSource.LevelStorageAccess levelStorage,
            ServerLevelData levelData,
            ResourceKey<Level> dimension,
            LevelStem levelStem,
            boolean isDebug,
            long biomeZoomSeed,
            List<CustomSpawner> customSpawners,
            boolean tickTime,
            CallbackInfo ci
    ) {
        // RandomState 每个维度一份，ChunkGenerator 可能被多个维度共用，维度信息只能记在前者上
        ServerLevel level = (ServerLevel) (Object) this;
        ((RandomStateAccessor) (Object) level.getChunkSource().randomState()).maidspell$setDimensionKey(dimension);
    }
}
