package com.github.yimeng261.maidspell.dimension;

import net.minecraft.core.UUIDUtil;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.utils.LegacyNbtSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 归隐之地数据持久化
 * 保存每个玩家的归隐之地维度信息
 */
public class RetreatDimensionData extends SavedData {
    private static final String LEGACY_DATA_NAME = MaidSpellMod.MOD_ID + "_retreat_dimensions";
    private static final SavedDataType<RetreatDimensionData> TYPE = LegacyNbtSavedData.type(
            "retreat_dimensions", RetreatDimensionData::new, RetreatDimensionData::load, RetreatDimensionData::save);
    private static final long ACCESS_TIME_UPDATE_INTERVAL_MS = 30_000L;

    // 玩家UUID到维度信息的映射
    private final Map<UUID, DimensionInfo> playerDimensions = new HashMap<>();

    public RetreatDimensionData() {
        super();
    }

    /**
     * 维度信息
     */
    public static class DimensionInfo {
        public final UUID playerUUID;
        public long createdTime;
        public long lastAccessTime;

        // 共享模式专属字段
        public int structureQuota;      // 结构配额（0=无配额，1=有一个配额）
        @Nullable
        public BlockPos foundStructurePos; // 已知的结构位置（共享模式用于重复查看；私人模式为生成时的起点，用作搜索中心）

        // 私人模式专属字段
        public boolean structureGenerated; // 结构是否已生成（持久化，防止重启后重复生成）
        @Nullable
        public String pendingRestoreDimension; // 玩家下线于归隐之地时，记录待恢复的维度
        @Nullable
        public BlockPos pendingRestorePos; // 玩家下线于归隐之地时，记录待恢复的位置

        public DimensionInfo(UUID playerUUID) {
            this.playerUUID = playerUUID;
            this.createdTime = System.currentTimeMillis();
            this.lastAccessTime = this.createdTime;
            this.structureQuota = 0;
            this.foundStructurePos = null;
            this.structureGenerated = false;
            this.pendingRestoreDimension = null;
            this.pendingRestorePos = null;
        }

        public DimensionInfo(UUID playerUUID, long createdTime, long lastAccessTime, int structureQuota,
                             @Nullable BlockPos foundStructurePos, boolean structureGenerated,
                             @Nullable String pendingRestoreDimension, @Nullable BlockPos pendingRestorePos) {
            this.playerUUID = playerUUID;
            this.createdTime = createdTime;
            this.lastAccessTime = lastAccessTime;
            this.structureQuota = structureQuota;
            this.foundStructurePos = foundStructurePos;
            this.structureGenerated = structureGenerated;
            this.pendingRestoreDimension = pendingRestoreDimension;
            this.pendingRestorePos = pendingRestorePos;
        }

        public void updateAccessTime() {
            this.lastAccessTime = System.currentTimeMillis();
        }

        public CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.store("PlayerUUID", UUIDUtil.CODEC, playerUUID);
            tag.putLong("CreatedTime", createdTime);
            tag.putLong("LastAccessTime", lastAccessTime);
            tag.putInt("StructureQuota", structureQuota);
            if (foundStructurePos != null) {
                tag.putInt("FoundStructureX", foundStructurePos.getX());
                tag.putInt("FoundStructureY", foundStructurePos.getY());
                tag.putInt("FoundStructureZ", foundStructurePos.getZ());
                tag.putBoolean("HasFoundStructure", true);
            }
            tag.putBoolean("StructureGenerated", structureGenerated);
            if (pendingRestoreDimension != null && pendingRestorePos != null) {
                tag.putString("PendingRestoreDimension", pendingRestoreDimension);
                tag.putInt("PendingRestoreX", pendingRestorePos.getX());
                tag.putInt("PendingRestoreY", pendingRestorePos.getY());
                tag.putInt("PendingRestoreZ", pendingRestorePos.getZ());
            }
            return tag;
        }

        @Nullable
        public static DimensionInfo load(CompoundTag tag) {
            if (!tag.read("PlayerUUID", UUIDUtil.CODEC).isPresent()) {
                MaidSpellMod.LOGGER.warn("Skipping corrupted retreat dimension entry without valid PlayerUUID");
                return null;
            }
            UUID playerUUID = tag.read("PlayerUUID", UUIDUtil.CODEC).orElseThrow();
            long createdTime = tag.getLongOr("CreatedTime", 0L);
            long lastAccessTime = tag.getLongOr("LastAccessTime", 0L);
            int structureQuota = tag.getIntOr("StructureQuota", 0);
            BlockPos foundPos = null;
            if (tag.getBooleanOr("HasFoundStructure", false)) {
                foundPos = new BlockPos(
                        tag.getIntOr("FoundStructureX", 0),
                        tag.getIntOr("FoundStructureY", 0),
                        tag.getIntOr("FoundStructureZ", 0)
                );
            }
            boolean structureGenerated = tag.getBooleanOr("StructureGenerated", false);
            String pendingRestoreDimension = tag.getString("PendingRestoreDimension").isPresent()
                    ? tag.getStringOr("PendingRestoreDimension", "")
                    : null;
            BlockPos pendingRestorePos = null;
            if (pendingRestoreDimension != null
                    && tag.contains("PendingRestoreX")
                    && tag.contains("PendingRestoreY")
                    && tag.contains("PendingRestoreZ")) {
                pendingRestorePos = new BlockPos(
                        tag.getIntOr("PendingRestoreX", 0),
                        tag.getIntOr("PendingRestoreY", 0),
                        tag.getIntOr("PendingRestoreZ", 0)
                );
            }

            return new DimensionInfo(
                    playerUUID,
                    createdTime,
                    lastAccessTime,
                    structureQuota,
                    foundPos,
                    structureGenerated,
                    pendingRestoreDimension,
                    pendingRestorePos
            );
        }

        @Nullable
        public ResourceKey<Level> getPendingRestoreDimensionKey() {
            if (pendingRestoreDimension == null || pendingRestoreDimension.isBlank()) {
                return null;
            }

            Identifier location = Identifier.tryParse(pendingRestoreDimension);
            if (location == null) {
                return null;
            }

            return ResourceKey.create(Registries.DIMENSION, location);
        }
    }

    /**
     * 获取或创建数据实例
     */
    public static RetreatDimensionData get(MinecraftServer server) {
        return LegacyNbtSavedData.computeIfAbsent(server.overworld(), TYPE, LEGACY_DATA_NAME);
    }

    /**
     * 从NBT加载数据
     */
    public static RetreatDimensionData load(CompoundTag tag) {
        RetreatDimensionData data = new RetreatDimensionData();

        if (tag.getList("PlayerDimensions").isPresent()) {
            ListTag list = tag.getListOrEmpty("PlayerDimensions");
            for (Tag element : list) {
                CompoundTag dimensionTag = (CompoundTag) element;
                DimensionInfo info = DimensionInfo.load(dimensionTag);
                if (info != null) {
                    data.playerDimensions.put(info.playerUUID, info);
                }
            }
        }

        MaidSpellMod.LOGGER.info("Loaded {} retreat dimension records", data.playerDimensions.size());
        return data;
    }

    /**
     * 保存数据到NBT
     */
    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();

        for (DimensionInfo info : playerDimensions.values()) {
            list.add(info.save());
        }

        tag.put("PlayerDimensions", list);

        MaidSpellMod.LOGGER.debug("Saved {} retreat dimension records", playerDimensions.size());
        return tag;
    }

    /**
     * 注册玩家的归隐之地维度
     */
    public void registerDimension(UUID playerUUID) {
        if (!playerDimensions.containsKey(playerUUID)) {
            playerDimensions.put(playerUUID, new DimensionInfo(playerUUID));
            setDirty();
            MaidSpellMod.LOGGER.info("Registered new retreat dimension for player: " + playerUUID);
        } else {
            // 已存在则更新访问时间
            updateAccessTime(playerUUID);
        }
    }

    /**
     * 更新玩家维度的访问时间
     */
    public void updateAccessTime(UUID playerUUID) {
        DimensionInfo info = playerDimensions.get(playerUUID);
        if (info != null) {
            long now = System.currentTimeMillis();
            if ((now - info.lastAccessTime) >= ACCESS_TIME_UPDATE_INTERVAL_MS) {
                info.lastAccessTime = now;
                setDirty();
            }
        }
    }

    /**
     * 检查玩家是否已有归隐之地
     */
    public boolean hasDimension(UUID playerUUID) {
        return playerDimensions.containsKey(playerUUID);
    }

    /**
     * 获取玩家的维度信息
     */
    public DimensionInfo getDimensionInfo(UUID playerUUID) {
        return playerDimensions.get(playerUUID);
    }

    /**
     * 移除玩家的维度记录（用于清理）
     */
    public void removeDimension(UUID playerUUID) {
        if (playerDimensions.remove(playerUUID) != null) {
            setDirty();
            MaidSpellMod.LOGGER.info("Removed retreat dimension record for player: " + playerUUID);
        }
    }

    /**
     * 清理长时间未访问的维度记录（可选功能）
     */
    public int cleanupOldDimensions(long maxInactiveTime, Set<UUID> protectedPlayers) {
        if (maxInactiveTime <= 0L) {
            return 0;
        }

        long currentTime = System.currentTimeMillis();
        Set<UUID> protectedIds = protectedPlayers == null ? Set.of() : protectedPlayers;
        int removedCount = 0;
        Iterator<Map.Entry<UUID, DimensionInfo>> iterator = playerDimensions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, DimensionInfo> entry = iterator.next();
            DimensionInfo info = entry.getValue();
            if (protectedIds.contains(entry.getKey()) || !isEmptyMetadata(info)
                    || info.lastAccessTime <= 0L || info.lastAccessTime > currentTime) {
                continue;
            }
            if (currentTime - info.lastAccessTime > maxInactiveTime) {
                iterator.remove();
                removedCount++;
                MaidSpellMod.LOGGER.info("Cleaned up inactive empty retreat metadata for player: {}", entry.getKey());
            }
        }
        if (removedCount > 0) {
            setDirty();
        }
        return removedCount;
    }

    private static boolean isEmptyMetadata(DimensionInfo info) {
        return info.structureQuota == 0
            && info.foundStructurePos == null
            && !info.structureGenerated
            && info.pendingRestoreDimension == null
            && info.pendingRestorePos == null;
    }

    /**
     * 标记玩家维度的结构已生成并记下位置（私人模式持久化），位置供寻风之铃作搜索中心
     */
    public void markStructureGenerated(UUID playerUUID, BlockPos pos) {
        DimensionInfo info = playerDimensions.computeIfAbsent(playerUUID, DimensionInfo::new);
        if (!info.structureGenerated) {
            info.structureGenerated = true;
            info.foundStructurePos = pos.immutable();
            setDirty();
            MaidSpellMod.LOGGER.info("Persisted structure generated flag for player {} at {}", playerUUID, pos);
        } else if (info.foundStructurePos == null) {
            // 旧存档生成结构时没有记位置，寻风之铃搜到后补上
            info.foundStructurePos = pos.immutable();
            setDirty();
            MaidSpellMod.LOGGER.info("Backfilled structure position for player {} at {}", playerUUID, pos);
        }
    }

    /**
     * 设置玩家已找到的结构位置
     */
    public void setFoundStructurePos(UUID playerUUID, @Nullable BlockPos pos) {
        DimensionInfo info = pos == null
            ? playerDimensions.get(playerUUID)
            : playerDimensions.computeIfAbsent(playerUUID, DimensionInfo::new);
        if (info != null) {
            info.foundStructurePos = pos == null ? null : pos.immutable();
            setDirty();
            MaidSpellMod.LOGGER.info("Saved found structure position for player {}: {}", playerUUID, pos);
        }
    }

    /**
     * 获取玩家已找到的结构位置
     */
    @Nullable
    public BlockPos getFoundStructurePos(UUID playerUUID) {
        DimensionInfo info = playerDimensions.get(playerUUID);
        return info != null ? info.foundStructurePos : null;
    }

    public void setPendingRestore(UUID playerUUID, ResourceKey<Level> dimensionKey, BlockPos pos) {
        DimensionInfo info = playerDimensions.computeIfAbsent(playerUUID, DimensionInfo::new);
        info.pendingRestoreDimension = dimensionKey.identifier().toString();
        info.pendingRestorePos = pos.immutable();
        setDirty();
        MaidSpellMod.LOGGER.info("Saved pending retreat restore for player {}: {} @ {}",
                playerUUID, info.pendingRestoreDimension, pos);
    }

    public void clearPendingRestore(UUID playerUUID) {
        DimensionInfo info = playerDimensions.get(playerUUID);
        if (info != null && (info.pendingRestoreDimension != null || info.pendingRestorePos != null)) {
            info.pendingRestoreDimension = null;
            info.pendingRestorePos = null;
            setDirty();
            MaidSpellMod.LOGGER.debug("Cleared pending retreat restore for player {}", playerUUID);
        }
    }
}
