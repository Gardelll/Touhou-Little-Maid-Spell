package com.github.yimeng261.maidspell.mixin.tlm;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.api.entity.AnchoredEntityMaid;
import com.github.yimeng261.maidspell.item.bauble.anchorCore.AnchorCoreBauble;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/**
 * 让女仆实现 AnchoredEntityMaid 接口。锚定状态放在会同步给客户端的数据附件里：
 * 往别人的实体类里加同步数据项会因定义顺序不同造成编号错位，NeoForge 在开发环境直接拒绝。
 */
@Mixin(value = EntityMaid.class, remap = false)
public abstract class EntityMaidMixin extends TamableAnimal implements AnchoredEntityMaid {
    protected EntityMaidMixin(EntityType<? extends TamableAnimal> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public boolean maidSpell$isAnchored() {
        return getData(AnchorCoreBauble.ANCHORED_ATTACHMENT.get());
    }

    @Override
    public void maidSpell$setAnchored(boolean anchored) {
        // 每次写入都会向跟踪者发一次同步包，状态没变时不写
        if (maidSpell$isAnchored() != anchored) {
            setData(AnchorCoreBauble.ANCHORED_ATTACHMENT.get(), anchored);
        }
    }
}
