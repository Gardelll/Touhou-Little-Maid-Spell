package com.github.yimeng261.maidspell.stagewright.support;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.item.MaidSpellDataComponents;
import com.github.yimeng261.maidspell.item.bauble.silverCercis.SilverCercisBauble;
import com.github.yimeng261.maidspell.item.bauble.soulBook.SoulBookBauble;
import com.github.yimeng261.maidspell.item.bauble.springBloomReturn.SpringBloomReturnBauble;
import com.github.yimeng261.maidspell.item.bauble.woundRimeBlade.WoundRimeBladeBauble;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 各饰品内部记录的读取与触发：春花-返的层数、魂之书与破愈咒锋的受伤记录、紫荆银冠的计数。 */
public final class BaubleRecords {
    private BaubleRecords() {
    }

    /** 通知春花-返一次施法，返回当时的游戏时间；春花-返不看法术出自哪个模组，法术编号随意。 */
    public static long castSpringBloom(EntityMaid maid) {
        SpringBloomReturnBauble.onSpellCast(maid, "stagewright", "stagewright:probe_spell", null);
        return maid.level().getGameTime();
    }

    /** 第一个饰品槽里春花-返各层的过期时间。 */
    public static List<Long> springBloomExpiries(EntityMaid maid) {
        return maid.getMaidBauble().getStackInSlot(0)
                .getOrDefault(MaidSpellDataComponents.SPRING_BLOOM_RETURN_EXPIRIES.get(), List.of());
    }

    /** 魂之书记录的上次受伤时间是否还在。 */
    public static boolean soulBookRecorded(UUID maid) {
        Map<UUID, Integer> map = Reflect.field(null, SoulBookBauble.class, "lastHurtTimeMap");
        return map.containsKey(maid);
    }

    /** 破愈咒锋是否还有这只女仆打出的禁疗记录。 */
    public static boolean woundRimeRecorded(UUID maid) {
        Map<UUID, ?> map = Reflect.field(null, WoundRimeBladeBauble.class, "maidWoundRimeBladeMap");
        return map.containsKey(maid);
    }

    /** 紫荆银冠的受伤计数，没有记录时为 null。 */
    public static Integer silverCercisCount(UUID maid) {
        Map<UUID, oshi.util.tuples.Pair<Integer, Integer>> map = Reflect.field(null, SilverCercisBauble.class, "maidCercisMap");
        oshi.util.tuples.Pair<Integer, Integer> record = map.get(maid);
        return record == null ? null : record.getA();
    }
}
