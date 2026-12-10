package com.github.yimeng261.maidspell.worldgen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.Locale;
import java.util.function.IntSupplier;
import java.util.function.UnaryOperator;

/**
 * 车万女仆 2.0 把女仆的模型、任务、数值与开关搬进了数据附件，物品栏改成按位置排列的列表，且不升级旧存档；
 * 模板里的女仆仍是旧写法，这里在内存里逐项改写。每一项只在旧键存在、新位置还空着时才动，新写法的数据原样通过。
 */
public final class LegacyMaidData {
    public static final String MAID_ID = "touhou_little_maid:maid";

    private static final String ATTACHMENTS = "neoforge:attachments";
    private static final String PROFILE = "touhou_little_maid:profile";
    private static final String STATS = "touhou_little_maid:stats";
    private static final String TASK = "touhou_little_maid:task";
    private static final String CONFIG = "touhou_little_maid:config";
    private static final String BACKPACK = "touhou_little_maid:backpack";
    private static final String GAME = "touhou_little_maid:game";
    private static final String CURIOS_INVENTORY = "curios:inventory";

    private static final String DEFAULT_MODEL_ID = "touhou_little_maid:hakurei_reimu";
    private static final String DEFAULT_TASK_ID = "touhou_little_maid:idle";
    /** 旧版按枚举序号存拾取类型，新版按名字存。 */
    private static final List<String> PICKUP_TYPE_NAMES = List.of("only_item", "only_xp", "all");
    /** 旧版只为外部模型模组保存、新版已不读取的键。 */
    private static final List<String> DISCARDED_KEYS = List.of("IsYsmModel", "YsmModelId", "YsmModelTexture", "YsmModelName",
            "YsmRouletteAnim", "YsmRoamingVars", "YsmRoamingUpdateFlag", "MaidBackpackData", "MaidTaskDataMaps");

    /** 物品栏列表的长度就是新版物品栏的容量，必须与车万女仆里各物品栏的大小一致。 */
    private static final int MAID_INVENTORY_SIZE = 36;
    private static final int BAUBLE_INVENTORY_SIZE = 30;
    private static final int HIDE_INVENTORY_SIZE = 1;
    private static final int TASK_INVENTORY_SIZE = 9;

    private static final int PICKUP_FLAG = 0;
    private static final int HOME_MODE_FLAG = 1;
    private static final int RIDEABLE_FLAG = 2;
    private static final int SHOW_BACKPACK_FLAG = 3;
    private static final int SHOW_BACK_ITEM_FLAG = 4;
    private static final int CHAT_BUBBLE_SHOW_FLAG = 5;
    private static final int OPEN_DOOR_FLAG = 6;
    private static final int OPEN_FENCE_GATE_FLAG = 7;
    private static final int ACTIVE_CLIMBING_FLAG = 8;

    private LegacyMaidData() {
    }

    /**
     * @param stackUpgrade 把一个旧版本的物品堆升级到当前版本
     * @param nonHomeRange 未开启家模式时的活动半径；旧版不保存它，新版的任务数据却要求必填
     */
    public static void convert(CompoundTag maid, UnaryOperator<CompoundTag> stackUpgrade, IntSupplier nonHomeRange) {
        CompoundTag attachments = maid.getCompoundOrEmpty(ATTACHMENTS);
        convertProfile(maid, attachments);
        convertStats(maid, attachments);
        convertTask(maid, attachments, nonHomeRange);
        convertConfig(maid, attachments);
        convertBackpack(maid, attachments);
        convertGame(maid, attachments);
        discardEmptyLegacyCurios(attachments);
        if (!attachments.isEmpty()) {
            maid.put(ATTACHMENTS, attachments);
        }
        DISCARDED_KEYS.forEach(maid::remove);

        LegacyTemplateData.convertItemHandler(maid, "MaidInventory", MAID_INVENTORY_SIZE, stackUpgrade);
        LegacyTemplateData.convertItemHandler(maid, "MaidBaubleInventory", BAUBLE_INVENTORY_SIZE, stackUpgrade);
        LegacyTemplateData.convertItemHandler(maid, "MaidHideInventory", HIDE_INVENTORY_SIZE, stackUpgrade);
        LegacyTemplateData.convertItemHandler(maid, "MaidTaskInventory", TASK_INVENTORY_SIZE, stackUpgrade);
        convertKillRecord(maid);
    }

    private static void convertProfile(CompoundTag maid, CompoundTag attachments) {
        if (!containsAny(maid, "model_id", "SoundPackId")) {
            return;
        }
        if (!attachments.contains(PROFILE)) {
            CompoundTag profile = new CompoundTag();
            profile.putString("model_id", maid.getStringOr("model_id", DEFAULT_MODEL_ID));
            maid.getString("SoundPackId").ifPresent(soundPackId -> profile.putString("sound_pack_id", soundPackId));
            attachments.put(PROFILE, profile);
        }
        maid.remove("model_id");
        maid.remove("SoundPackId");
    }

    private static void convertStats(CompoundTag maid, CompoundTag attachments) {
        if (!containsAny(maid, "MaidHunger", "MaidFavorability", "MaidExperience", "StruckByLightning")) {
            return;
        }
        if (!attachments.contains(STATS)) {
            CompoundTag stats = new CompoundTag();
            stats.putInt("hunger", maid.getIntOr("MaidHunger", 0));
            stats.putInt("favorability", maid.getIntOr("MaidFavorability", 0));
            stats.putInt("experience", maid.getIntOr("MaidExperience", 0));
            stats.putBoolean("struck_by_lightning", maid.getBooleanOr("StruckByLightning", false));
            attachments.put(STATS, stats);
        }
        maid.remove("MaidHunger");
        maid.remove("MaidFavorability");
        maid.remove("MaidExperience");
        maid.remove("StruckByLightning");
    }

    private static void convertTask(CompoundTag maid, CompoundTag attachments, IntSupplier nonHomeRange) {
        if (!containsAny(maid, "MaidTask", "MaidScheduleMode")) {
            return;
        }
        if (!attachments.contains(TASK)) {
            CompoundTag task = new CompoundTag();
            task.putString("task_id", maid.getStringOr("MaidTask", DEFAULT_TASK_ID));
            task.putString("schedule", maid.getStringOr("MaidScheduleMode", "DAY").toLowerCase(Locale.ROOT));
            // 旧版不保存活动范围，读档后按日程坐标重新限定；这里填的是未开启家模式时的初始值
            task.putIntArray("restrict_center", new int[]{0, 0, 0});
            task.putInt("restrict_radius", nonHomeRange.getAsInt());
            attachments.put(TASK, task);
        }
        maid.remove("MaidTask");
        maid.remove("MaidScheduleMode");
    }

    private static void convertConfig(CompoundTag maid, CompoundTag attachments) {
        if (!containsAny(maid, "MaidIsPickup", "MaidIsHome", "MaidIsRideable", "MaidSubConfig")) {
            return;
        }
        if (!attachments.contains(CONFIG)) {
            CompoundTag subConfig = maid.getCompoundOrEmpty("MaidSubConfig");
            long flags = flag(PICKUP_FLAG, maid.getBooleanOr("MaidIsPickup", true))
                    | flag(HOME_MODE_FLAG, maid.getBooleanOr("MaidIsHome", false))
                    | flag(RIDEABLE_FLAG, maid.getBooleanOr("MaidIsRideable", true))
                    | flag(SHOW_BACKPACK_FLAG, subConfig.getBooleanOr("BackpackShow", true))
                    | flag(SHOW_BACK_ITEM_FLAG, subConfig.getBooleanOr("BackItemShow", true))
                    | flag(CHAT_BUBBLE_SHOW_FLAG, subConfig.getBooleanOr("ChatBubbleShow", true))
                    | flag(OPEN_DOOR_FLAG, subConfig.getBooleanOr("OpenDoor", true))
                    | flag(OPEN_FENCE_GATE_FLAG, subConfig.getBooleanOr("OpenFenceGate", true))
                    | flag(ACTIVE_CLIMBING_FLAG, subConfig.getBooleanOr("ActiveClimbing", true));
            int pickupType = subConfig.getIntOr("PickupType", PICKUP_TYPE_NAMES.size() - 1);
            CompoundTag config = new CompoundTag();
            config.putLong("boolean_value", flags);
            config.putString("pickup_type", PICKUP_TYPE_NAMES.get(Math.clamp(pickupType, 0, PICKUP_TYPE_NAMES.size() - 1)));
            config.putFloat("sound_freq", subConfig.getFloatOr("SoundFreq", 1.0F));
            attachments.put(CONFIG, config);
        }
        maid.remove("MaidIsPickup");
        maid.remove("MaidIsHome");
        maid.remove("MaidIsRideable");
        maid.remove("MaidSubConfig");
    }

    private static void convertBackpack(CompoundTag maid, CompoundTag attachments) {
        if (!maid.contains("MaidBackpackType")) {
            return;
        }
        if (!attachments.contains(BACKPACK)) {
            CompoundTag backpack = new CompoundTag();
            backpack.putString("type", maid.getStringOr("MaidBackpackType", "touhou_little_maid:empty"));
            attachments.put(BACKPACK, backpack);
        }
        maid.remove("MaidBackpackType");
    }

    private static void convertGame(CompoundTag maid, CompoundTag attachments) {
        if (!maid.contains("MaidGameSkillData")) {
            return;
        }
        if (!attachments.contains(GAME)) {
            CompoundTag winCounts = new CompoundTag();
            CompoundTag gameSkill = maid.getCompoundOrEmpty("MaidGameSkillData");
            for (String gameName : gameSkill.keySet()) {
                if (gameSkill.get(gameName) instanceof NumericTag) {
                    winCounts.putInt(gameName, gameSkill.getIntOr(gameName, 0));
                }
            }
            CompoundTag game = new CompoundTag();
            game.put("win_counts", winCounts);
            game.putByte("game_statue", (byte) 0);
            attachments.put(GAME, game);
        }
        maid.remove("MaidGameSkillData");
    }

    /** 饰品栏附件的旧写法现行版本读不出，每放置一次就整段报错；里面没有物品时去掉，读档时按默认重建。 */
    private static void discardEmptyLegacyCurios(CompoundTag attachments) {
        for (Tag slotType : attachments.getCompoundOrEmpty(CURIOS_INVENTORY).getListOrEmpty("Curios")) {
            if (!(slotType instanceof CompoundTag slot) || !(slot.get("Identifier") instanceof StringTag)) {
                return;
            }
            CompoundTag handler = slot.getCompoundOrEmpty("StacksHandler");
            if (!handler.getCompoundOrEmpty("Stacks").getListOrEmpty("Items").isEmpty()
                    || !handler.getCompoundOrEmpty("Cosmetics").getListOrEmpty("Items").isEmpty()) {
                return;
            }
        }
        attachments.remove(CURIOS_INVENTORY);
    }

    /** 旧版把总击杀数写在与外层同名的键下，新版读的是 TotalCount。 */
    private static void convertKillRecord(CompoundTag maid) {
        CompoundTag killRecord = maid.getCompoundOrEmpty("KillRecord");
        if (killRecord.contains("KillRecord") && !killRecord.contains("TotalCount")) {
            killRecord.putInt("TotalCount", killRecord.getIntOr("KillRecord", 0));
            killRecord.remove("KillRecord");
        }
    }

    private static long flag(int bit, boolean enabled) {
        return enabled ? 1L << bit : 0L;
    }

    private static boolean containsAny(CompoundTag tag, String... keys) {
        for (String key : keys) {
            if (tag.contains(key)) {
                return true;
            }
        }
        return false;
    }
}
