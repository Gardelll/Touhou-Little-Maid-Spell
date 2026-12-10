package com.github.yimeng261.maidspell.worldgen;

import com.github.tartaricacid.touhoulittlemaid.config.subconfig.MaidConfig;
import com.mojang.datafixers.DataFixer;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.DyeColor;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * 本模组的模板是旧版本保存的，其中模组实体与模组方块的数据原版升级不到：数据升级器只认得原版编号，
 * 车万女仆 2.0 又换了存档写法并拆分了女仆床。模板文件不改，读出标签后在这里补齐升级，再交给模板解析。
 */
public final class LegacyTemplateData {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final ThreadLocal<Boolean> OWN_TEMPLATE_LOADING = ThreadLocal.withInitial(() -> false);

    /** 数据升级器对不认识的实体编号整个跳过；借一个只有通用生物字段的原版编号，让装备、掉落率、名字等通用字段得到升级。 */
    private static final String BORROWED_ENTITY_ID = "minecraft:zombie";
    private static final String ORIGINAL_ENTITY_ID = "maidspell:original_id";

    private static final String PERSISTENT_DATA = "NeoForgeData";
    private static final String CHAIR_ID = "touhou_little_maid:chair";
    private static final String LEGACY_MAID_BED = "touhou_little_maid:maid_bed";
    private static final String GARAGE_KIT = "touhou_little_maid:garage_kit";
    private static final String SNACK_CABINET = "touhou_little_maid:snack_cabinet";
    private static final String SHRINE = "touhou_little_maid:shrine";
    private static final String MAID_INFO_COMPONENT = "touhou_little_maid:maid_info";
    private static final DyeColor DEFAULT_BED_COLOR = DyeColor.PINK;
    private static final int SHRINE_INVENTORY_SIZE = 1;
    private static final int FALLBACK_NON_HOME_RANGE = 8;

    /** 车万女仆 1.21 把这些方块实体字段写在 NeoForgeData 里，2.0 改成直接写在方块实体标签下。 */
    private static final Map<String, List<String>> RELOCATED_BLOCK_ENTITY_KEYS = Map.of(
            "touhou_little_maid:maid_beacon", List.of("PotionIndex", "StoragePower", "OverflowDelete"),
            "touhou_little_maid:wchess", List.of("ChessData", "ChessCounter", "SelectChessPoint", "Checkmate", "Repeat", "MoveNumberLimit", "SitId"),
            "touhou_little_maid:bookshelf", List.of("SitId"),
            SHRINE, List.of("StorageItem"),
            GARAGE_KIT, List.of("ExtraData"));

    private LegacyTemplateData() {
    }

    /** 模板解析处拿不到模板编号，由读取入口在同一线程上标出当前读的是不是本模组的模板。 */
    public static void setOwnTemplateLoading(boolean ownTemplate) {
        OWN_TEMPLATE_LOADING.set(ownTemplate);
    }

    public static boolean isOwnTemplateLoading() {
        return OWN_TEMPLATE_LOADING.get();
    }

    /**
     * @param version        模板文件的数据版本
     * @param vanillaUpgrade 原版对整个模板标签的数据升级
     */
    public static CompoundTag upgrade(DataFixer fixer, CompoundTag structure, int version, UnaryOperator<CompoundTag> vanillaUpgrade) {
        int currentVersion = SharedConstants.getCurrentVersion().dataVersion().version();
        boolean outdated = version < currentVersion;
        if (outdated) {
            forEachEntity(structure, LegacyTemplateData::borrowVanillaId);
        }
        CompoundTag upgraded = vanillaUpgrade.apply(structure);
        forEachEntity(upgraded, LegacyTemplateData::restoreOriginalId);

        UnaryOperator<CompoundTag> stackUpgrade = outdated
                ? stack -> upgradeStack(fixer, stack, version, currentVersion)
                : UnaryOperator.identity();
        try {
            forEachEntity(upgraded, entity -> convertEntity(entity, stackUpgrade));
            convertBlocks(upgraded, stackUpgrade);
        } catch (RuntimeException exception) {
            LOGGER.error("转换模板里的旧版数据失败，其余内容照常加载", exception);
        }
        return upgraded;
    }

    private static void forEachEntity(CompoundTag structure, Consumer<CompoundTag> action) {
        for (Tag element : structure.getListOrEmpty("entities")) {
            if (element instanceof CompoundTag entityInfo) {
                entityInfo.getCompound("nbt").ifPresent(entity -> forEachInVehicle(entity, action));
            }
        }
    }

    private static void forEachInVehicle(CompoundTag entity, Consumer<CompoundTag> action) {
        action.accept(entity);
        for (Tag passenger : entity.getListOrEmpty("Passengers")) {
            if (passenger instanceof CompoundTag passengerTag) {
                forEachInVehicle(passengerTag, action);
            }
        }
    }

    private static void borrowVanillaId(CompoundTag entity) {
        String id = entity.getStringOr("id", "");
        Identifier entityId = Identifier.tryParse(id);
        if (entityId != null && !Identifier.DEFAULT_NAMESPACE.equals(entityId.getNamespace())) {
            entity.putString(ORIGINAL_ENTITY_ID, id);
            entity.putString("id", BORROWED_ENTITY_ID);
        }
    }

    private static void restoreOriginalId(CompoundTag entity) {
        entity.getString(ORIGINAL_ENTITY_ID).ifPresent(id -> {
            entity.putString("id", id);
            entity.remove(ORIGINAL_ENTITY_ID);
        });
    }

    private static CompoundTag upgradeStack(DataFixer fixer, CompoundTag stack, int version, int currentVersion) {
        if (!stack.contains("id")) {
            return stack;
        }
        Tag upgraded = fixer.update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, (Tag) stack), version, currentVersion).getValue();
        return upgraded instanceof CompoundTag upgradedStack ? upgradedStack : stack;
    }

    private static void convertEntity(CompoundTag entity, UnaryOperator<CompoundTag> stackUpgrade) {
        String id = entity.getStringOr("id", "");
        if (LegacyMaidData.MAID_ID.equals(id)) {
            LegacyMaidData.convert(entity, stackUpgrade, LegacyTemplateData::nonHomeRange);
        } else if (CHAIR_ID.equals(id) && entity.contains("owner_uuid")) {
            // 座椅的主人在 2.0 改用与原版驯服生物相同的键
            Tag owner = entity.remove("owner_uuid");
            if (!entity.contains("Owner") && owner != null) {
                entity.put("Owner", owner);
            }
        }
    }

    private static int nonHomeRange() {
        try {
            return MaidConfig.MAID_NON_HOME_RANGE.get();
        } catch (RuntimeException exception) {
            return FALLBACK_NON_HOME_RANGE;
        }
    }

    /**
     * 把按槽位编号存放的旧物品栏（Size 加带 Slot 的 Items）改成按位置排列的 stacks 列表。
     * 列表里任何一项解码失败都会让整个物品栏读不出来，所以未安装模组的物品在这里就换成空位。
     */
    static void convertItemHandler(CompoundTag owner, String key, int size, UnaryOperator<CompoundTag> stackUpgrade) {
        CompoundTag inventory = owner.getCompoundOrEmpty(key);
        if (!inventory.contains("Items") || inventory.contains("stacks")) {
            return;
        }
        CompoundTag[] slots = new CompoundTag[size];
        for (Tag element : inventory.getListOrEmpty("Items")) {
            if (!(element instanceof CompoundTag slotStack)) {
                continue;
            }
            int slot = slotStack.getIntOr("Slot", -1);
            if (slot < 0 || slot >= size) {
                continue;
            }
            CompoundTag stack = stackUpgrade.apply(slotStack.copy());
            stack.remove("Slot");
            if (stack.contains("id") && !AbsentTemplateContent.isAbsentStack(stack)) {
                slots[slot] = stack;
            }
        }
        ListTag stacks = new ListTag();
        for (CompoundTag stack : slots) {
            stacks.add(stack == null ? new CompoundTag() : stack);
        }
        CompoundTag converted = new CompoundTag();
        converted.put("stacks", stacks);
        owner.put(key, converted);
    }

    private static void convertBlocks(CompoundTag structure, UnaryOperator<CompoundTag> stackUpgrade) {
        List<ListTag> palettes = new ArrayList<>();
        structure.getList("palette").ifPresent(palettes::add);
        for (Tag palette : structure.getListOrEmpty("palettes")) {
            if (palette instanceof ListTag paletteList) {
                palettes.add(paletteList);
            }
        }
        if (palettes.isEmpty() || palettes.stream().anyMatch(palette -> palette.size() != palettes.getFirst().size())) {
            return;
        }
        ListTag mainPalette = palettes.getFirst();
        List<CompoundTag> blocks = structure.getListOrEmpty("blocks").compoundStream().toList();

        Map<BlockPos, DyeColor> bedColors = new HashMap<>();
        for (CompoundTag block : blocks) {
            String blockId = blockId(mainPalette, block);
            CompoundTag blockEntity = block.getCompoundOrEmpty("nbt");
            if (LEGACY_MAID_BED.equals(blockId) && block.contains("nbt")) {
                bedColors.put(position(block), convertBedBlockEntity(blockEntity));
            }
            if (!blockEntity.isEmpty()) {
                convertBlockEntity(blockEntity, stackUpgrade);
            }
        }

        Map<String, Integer> derivedStates = new HashMap<>();
        for (CompoundTag block : blocks) {
            int state = block.getIntOr("state", -1);
            CompoundTag blockState = mainPalette.getCompoundOrEmpty(state);
            String blockId = blockState.getStringOr("Name", "");
            CompoundTag properties = blockState.getCompoundOrEmpty("Properties");
            if (LEGACY_MAID_BED.equals(blockId)) {
                DyeColor color = bedColors.getOrDefault(bedHeadPosition(block, properties), DEFAULT_BED_COLOR);
                String bedId = bedBlockId(color);
                block.putInt("state", deriveState(palettes, derivedStates, state, bedId, LEGACY_MAID_BED,
                        derived -> derived.putString("Name", bedId)));
            } else if (GARAGE_KIT.equals(blockId) && !properties.contains("facing")) {
                // 手办的朝向在 2.0 从方块实体数据改成了方块状态属性
                CompoundTag persistentData = block.getCompoundOrEmpty("nbt").getCompoundOrEmpty(PERSISTENT_DATA);
                Direction facing = Direction.byName(persistentData.getStringOr("GarageKitFacing", ""));
                String facingName = facing != null && facing.getAxis().isHorizontal() ? facing.getSerializedName() : Direction.NORTH.getSerializedName();
                persistentData.remove("GarageKitFacing");
                block.putInt("state", deriveState(palettes, derivedStates, state, facingName, GARAGE_KIT, derived -> {
                    CompoundTag derivedProperties = derived.getCompoundOrEmpty("Properties");
                    derivedProperties.putString("facing", facingName);
                    derived.put("Properties", derivedProperties);
                }));
            }
        }
    }

    private static String blockId(ListTag palette, CompoundTag block) {
        return palette.getCompoundOrEmpty(block.getIntOr("state", -1)).getStringOr("Name", "");
    }

    private static BlockPos position(CompoundTag block) {
        ListTag pos = block.getListOrEmpty("pos");
        return new BlockPos(pos.getIntOr(0, 0), pos.getIntOr(1, 0), pos.getIntOr(2, 0));
    }

    /** 只有床头有方块实体，床尾的颜色要到床头那一格去取。 */
    private static BlockPos bedHeadPosition(CompoundTag block, CompoundTag properties) {
        BlockPos pos = position(block);
        Direction facing = Direction.byName(properties.getStringOr("facing", ""));
        return "foot".equals(properties.getStringOr("part", "")) && facing != null ? pos.relative(facing) : pos;
    }

    /** 旧床的颜色是方块实体里的染料序号；2.0 按颜色拆成独立方块，方块实体里改存颜色名。 */
    private static DyeColor convertBedBlockEntity(CompoundTag blockEntity) {
        CompoundTag persistentData = blockEntity.getCompoundOrEmpty(PERSISTENT_DATA);
        DyeColor color = persistentData.get("BedColor") instanceof NumericTag
                ? DyeColor.byId(persistentData.getIntOr("BedColor", DEFAULT_BED_COLOR.getId()))
                : DEFAULT_BED_COLOR;
        if (!AbsentTemplateContent.isRegisteredBlock(Identifier.parse(bedBlockId(color)))) {
            color = DEFAULT_BED_COLOR;
        }
        persistentData.remove("BedColor");
        blockEntity.putString("BedColor", color.getSerializedName());
        return color;
    }

    private static String bedBlockId(DyeColor color) {
        return "touhou_little_maid:" + color.getSerializedName() + "_maid_bed";
    }

    /**
     * 给调色板追加一个由旧状态改出来的新状态并返回它的序号。模板有多套调色板时各套同一序号必须对应，
     * 所以每套都追加一项；某一套在这个序号上不是目标方块就原样复制。
     */
    private static int deriveState(List<ListTag> palettes, Map<String, Integer> derivedStates, int state, String variant,
                                   String targetBlockId, Consumer<CompoundTag> change) {
        return derivedStates.computeIfAbsent(state + "|" + variant, key -> {
            int index = palettes.getFirst().size();
            for (ListTag palette : palettes) {
                CompoundTag derived = palette.getCompoundOrEmpty(state).copy();
                if (targetBlockId.equals(derived.getStringOr("Name", ""))) {
                    change.accept(derived);
                }
                palette.add(derived);
            }
            return index;
        });
    }

    private static void convertBlockEntity(CompoundTag blockEntity, UnaryOperator<CompoundTag> stackUpgrade) {
        String id = blockEntity.getStringOr("id", "");
        CompoundTag persistentData = blockEntity.getCompoundOrEmpty(PERSISTENT_DATA);
        for (String key : RELOCATED_BLOCK_ENTITY_KEYS.getOrDefault(id, List.of())) {
            Tag value = persistentData.remove(key);
            if (value != null && !blockEntity.contains(key)) {
                blockEntity.put(key, value);
            }
        }
        if (SHRINE.equals(id)) {
            convertItemHandler(blockEntity, "StorageItem", SHRINE_INVENTORY_SIZE, stackUpgrade);
        } else if (SNACK_CABINET.equals(id)) {
            // 零食柜与原版容器同样按槽位存放，但数据升级器不认识它的编号，里面的物品堆要自己升级
            ListTag items = blockEntity.getListOrEmpty("Items");
            for (int index = 0; index < items.size(); index++) {
                if (items.get(index) instanceof CompoundTag stack) {
                    items.set(index, stackUpgrade.apply(stack));
                }
            }
        } else if (GARAGE_KIT.equals(id)) {
            convertGarageKitMaid(blockEntity.getCompoundOrEmpty("ExtraData"), stackUpgrade);
            convertGarageKitMaid(blockEntity.getCompoundOrEmpty("components").getCompoundOrEmpty(MAID_INFO_COMPONENT), stackUpgrade);
        }
    }

    /** 手办里存的是一份女仆实体数据，渲染时按它取模型。 */
    private static void convertGarageKitMaid(CompoundTag entity, UnaryOperator<CompoundTag> stackUpgrade) {
        if (LegacyMaidData.MAID_ID.equals(entity.getStringOr("id", ""))) {
            LegacyMaidData.convert(entity, stackUpgrade, LegacyTemplateData::nonHomeRange);
        }
    }
}
