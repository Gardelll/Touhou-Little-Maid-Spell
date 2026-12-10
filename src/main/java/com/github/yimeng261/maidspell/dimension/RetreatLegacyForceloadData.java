package com.github.yimeng261.maidspell.dimension;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.utils.LegacyNbtSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * 按维度记录旧版寻风之铃强加载残留是否已经清理过。
 * 存在该维度自己的 data/ 目录，和原版强加载列表一起落盘；维度被删掉重建时两者一起消失。
 */
public class RetreatLegacyForceloadData extends SavedData {
    private static final String LEGACY_DATA_NAME = MaidSpellMod.MOD_ID + "_retreat_legacy_forceload";
    private static final SavedDataType<RetreatLegacyForceloadData> TYPE = LegacyNbtSavedData.type(
            "retreat_legacy_forceload", RetreatLegacyForceloadData::new,
            RetreatLegacyForceloadData::load, RetreatLegacyForceloadData::save);

    private boolean released;

    private RetreatLegacyForceloadData() {
    }

    private static RetreatLegacyForceloadData load(CompoundTag tag) {
        RetreatLegacyForceloadData data = new RetreatLegacyForceloadData();
        data.released = tag.getBooleanOr("Released", false);
        return data;
    }

    public static RetreatLegacyForceloadData get(ServerLevel level) {
        return LegacyNbtSavedData.computeIfAbsent(level, TYPE, LEGACY_DATA_NAME);
    }

    public boolean isReleased() {
        return this.released;
    }

    public void markReleased() {
        this.released = true;
        this.setDirty();
    }

    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("Released", this.released);
        return tag;
    }
}
