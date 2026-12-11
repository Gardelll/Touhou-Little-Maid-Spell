package com.github.yimeng261.maidspell.dimension;

import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;

/**
 * 归隐之地维度专用 LevelData。
 * <p>
 * 昼夜由全服时钟驱动、天气与出生点都是全服一份，生成种子随维度模板传入，这里都不保存。
 */
public class RetreatLevelData extends DerivedLevelData {

    public RetreatLevelData(WorldData worldData, ServerLevelData wrapped) {
        super(worldData, wrapped);
    }
}
