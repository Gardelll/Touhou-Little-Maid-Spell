package com.github.yimeng261.maidspell.dimension;

import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.storage.WorldData;

/**
 * 归隐之地维度专用 LevelData：在主世界数据之上只多带一份本维度的生成种子。
 * <p>
 * 昼夜由全服时钟驱动、天气与出生点都是全服一份，这里不再各自保存。
 */
public class RetreatLevelData extends DerivedLevelData {

    private final long generationSeed;

    public RetreatLevelData(WorldData worldData, ServerLevelData wrapped, long generationSeed) {
        super(worldData, wrapped);
        this.generationSeed = generationSeed;
    }

    public long getGenerationSeed() {
        return generationSeed;
    }
}
