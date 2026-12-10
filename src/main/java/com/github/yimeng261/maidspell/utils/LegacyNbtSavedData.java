package com.github.yimeng261.maidspell.utils;

import com.github.yimeng261.maidspell.MaidSpellMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 整块 NBT 读写的存档数据：字段布局沿用旧版，旧存档的文件挪到新路径后原样可读。
 *
 * <p>存档数据文件现在按注册名分目录（{@code data/<命名空间>/<名字>.dat}），原版的存档升级只搬自己的文件，
 * 模组留在旧位置的文件要在首次读取前自己搬过去。
 */
public final class LegacyNbtSavedData {
    private LegacyNbtSavedData() {
    }

    public static <T extends SavedData> SavedDataType<T> type(String name, Supplier<T> constructor,
                                                              Function<CompoundTag, T> load,
                                                              Function<T, CompoundTag> save) {
        return new SavedDataType<>(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, name), constructor,
                CompoundTag.CODEC.xmap(load, save));
    }

    /** 取该维度的这份数据；新路径上没有而旧路径上有文件时先搬过去。 */
    public static <T extends SavedData> T computeIfAbsent(ServerLevel level, SavedDataType<T> type, String legacyName) {
        adoptLegacyFile(level, type.id(), legacyName);
        return level.getDataStorage().computeIfAbsent(type);
    }

    /** 该类型在这个维度落盘的文件位置。 */
    public static Path file(ServerLevel level, SavedDataType<?> type) {
        Path root = level.getServer().getWorldPath(LevelResource.ROOT);
        return type.id().withSuffix(".dat").resolveAgainst(
                DimensionType.getStorageFolder(level.dimension(), root).resolve("data"));
    }

    private static void adoptLegacyFile(ServerLevel level, Identifier id, String legacyName) {
        MinecraftServer server = level.getServer();
        Path root = server.getWorldPath(LevelResource.ROOT);
        Path dataFolder = DimensionType.getStorageFolder(level.dimension(), root).resolve("data");
        Path target = id.withSuffix(".dat").resolveAgainst(dataFolder);
        if (Files.exists(target)) {
            return;
        }
        Path legacy = legacyDataFolder(level, root, dataFolder).resolve(legacyName + ".dat");
        if (!Files.isRegularFile(legacy)) {
            return;
        }
        try {
            Files.createDirectories(target.getParent());
            Files.move(legacy, target);
        } catch (IOException e) {
            MaidSpellMod.LOGGER.error("搬迁旧版存档数据 {} 到 {} 失败，本次按没有旧数据处理", legacy, target, e);
        }
    }

    /** 原版三个维度的旧数据目录在存档根下，其余维度的数据目录位置没有变。 */
    private static Path legacyDataFolder(ServerLevel level, Path root, Path dataFolder) {
        if (level.dimension() == Level.OVERWORLD) {
            return root.resolve("data");
        }
        if (level.dimension() == Level.NETHER) {
            return root.resolve("DIM-1").resolve("data");
        }
        if (level.dimension() == Level.END) {
            return root.resolve("DIM1").resolve("data");
        }
        return dataFolder;
    }
}
