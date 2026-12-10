package com.github.yimeng261.maidspell.stagewright.support;

import com.github.yimeng261.maidspell.stagewright.data.StructureSnapshots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 从已放置的结构里读出与 {@link StructureSnapshots} 同一规则的内容（规则见快照类注释）。
 */
public final class WorldExtract {
    /** 模板里只作可选装饰的模组：没装时它的方块按设计变成空气，不算缺失。 */
    private static final Set<String> OPTIONAL_DECORATION_MODS = Set.of("waystones");

    /** 生成 finalize 时会随机给装备的实体，装备不进签名。 */
    private static final Set<String> RANDOM_GEAR = Set.of("minecraft:fox");

    /** 手持与护甲槽位在实体存档 equipment 里的名字，顺序与快照签名里的一致。 */
    private static final List<String> HAND_SLOTS = List.of("mainhand", "offhand");
    private static final List<String> ARMOR_SLOTS = List.of("feet", "legs", "chest", "head");

    private WorldExtract() {
    }

    /**
     * 没有本游戏版本的旧联动模组：模板文件里还留着它们的方块、物品与实体，放置时按设计被跳过（方块变成空气），不算缺失。
     */
    private static final Set<String> LEGACY_INTEGRATION_MODS = Set.of("irons_spellbooks", "goety", "farmersdelight",
            "youkaishomecoming", "youkaisfeasts");

    /** 快照里的女仆床是不分颜色的一种方块，现在按颜色拆成了多种；比对时只看有没有床，颜色不比。 */
    private static final String MAID_BED = "touhou_little_maid:maid_bed";
    private static final Pattern COLORED_MAID_BED = Pattern.compile("touhou_little_maid:[a-z_]+_maid_bed");

    private static final String POTION_STAND = "minecraft:brewing_stand|items=minecraft:potion*1";
    private static final String TWO_POTION_STAND = POTION_STAND + ",minecraft:potion*1";
    private static final String THREE_POTION_STAND = TWO_POTION_STAND + ",minecraft:potion*1";

    /**
     * 装着旧联动模组药水的酿造台：药水种类未注册的格子放置时整格剔除，而快照只记物品不记药水种类，
     * 这里按模板文件里的实际药水逐台写明剔除后的样子（一瓶不剩的为 null）。
     */
    private static final Map<String, List<String[]>> LEGACY_POTION_STANDS = Map.of(
            Checks.NS + "cherry_cabin", List.<String[]>of(new String[]{TWO_POTION_STAND, POTION_STAND}),
            Checks.NS + "enchantress_footsteps/outpost/watchtower", List.<String[]>of(new String[]{POTION_STAND, null}),
            Checks.NS + "enchantress_footsteps/village/snowy_house", List.<String[]>of(new String[]{POTION_STAND, null}),
            Checks.NS + "hidden_retreat/hidden_retreat_building", List.of(new String[]{THREE_POTION_STAND, TWO_POTION_STAND},
                    new String[]{THREE_POTION_STAND, null}));

    /** 方块、方块实体或物品 id 属于没装的可选装饰模组或旧联动模组时为 true。 */
    public static boolean absentOptional(String id) {
        Identifier location = Identifier.tryParse(id);
        return location != null && !ModList.get().isLoaded(location.getNamespace())
                && (OPTIONAL_DECORATION_MODS.contains(location.getNamespace())
                || LEGACY_INTEGRATION_MODS.contains(location.getNamespace()));
    }

    /** 本模组模板对应的拼图片（原版补充片不参与快照比对）。 */
    public static List<StructureStage.Piece> ownPieces(StructureStage.Placed placed) {
        return placed.pieces().stream().filter(p -> p.template().startsWith(Checks.NS)).toList();
    }

    /**
     * 已放置的本模组模板在快照里的预期内容合集。
     * 快照是改模板时的基准，记着模板文件里的全部内容；其中注册表里已经没有的方块、物品、实体与效果
     * （旧联动模组的，以及本模组删掉的）放置时被跳过，比对前先从预期里去掉。
     */
    public static StructureSnapshots.Template expected(StructureStage.Placed placed) {
        Set<String> special = new TreeSet<>();
        List<String> containers = new ArrayList<>();
        List<String> entities = new ArrayList<>();
        List<Map<String, String>> maids = new ArrayList<>();
        for (StructureStage.Piece piece : ownPieces(placed)) {
            StructureSnapshots.Template template = StructureSnapshots.TEMPLATES.get(piece.template());
            template.specialBlocks().stream()
                    .filter(block -> block.equals(MAID_BED) || !absentOptional(block) && registered(BuiltInRegistries.BLOCK, block))
                    .forEach(special::add);
            List<String> templateContainers = new ArrayList<>(template.containers());
            for (String[] change : LEGACY_POTION_STANDS.getOrDefault(piece.template(), List.of())) {
                if (templateContainers.remove(change[0]) && change[1] != null) {
                    templateContainers.add(change[1]);
                }
            }
            templateContainers.stream().map(WorldExtract::registeredContainer).filter(Objects::nonNull).forEach(containers::add);
            template.entities().stream().map(WorldExtract::registeredEntity).filter(Objects::nonNull).forEach(entities::add);
            template.maids().stream().map(WorldExtract::registeredMaid).forEach(maids::add);
        }
        return new StructureSnapshots.Template(List.copyOf(special), containers, entities, maids);
    }

    private static boolean registered(Registry<?> registry, String id) {
        Identifier location = Identifier.tryParse(id);
        return location != null && registry.containsKey(location);
    }

    /** 逗号分隔的列表里只留下 keep 认可的项。 */
    private static String keepListed(String list, Predicate<String> keep) {
        return Arrays.stream(list.split(",")).filter(keep).collect(Collectors.joining(","));
    }

    /** 容器签名里去掉未注册的物品；容器方块未注册，或固定物品一件不剩时返回 null（放置后不会有这一条）。 */
    private static String registeredContainer(String signature) {
        int separator = signature.indexOf('|');
        if (!registered(BuiltInRegistries.BLOCK, signature.substring(0, separator))) {
            return null;
        }
        String itemsMark = "|items=";
        if (!signature.startsWith(itemsMark, separator)) {
            return signature;
        }
        String items = keepListed(signature.substring(separator + itemsMark.length()),
                item -> registered(BuiltInRegistries.ITEM, item.substring(0, item.lastIndexOf('*'))));
        return items.isEmpty() ? null : signature.substring(0, separator) + itemsMark + items;
    }

    /** 实体签名里去掉未注册的展示物品与装备；实体类型未注册时返回 null（放置时被跳过）。 */
    private static String registeredEntity(String signature) {
        String[] parts = signature.split("\\|");
        if (!registered(BuiltInRegistries.ENTITY_TYPE, parts[0])) {
            return null;
        }
        StringBuilder out = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            String part = parts[i];
            if (part.startsWith("item=")) {
                if (registered(BuiltInRegistries.ITEM, part.substring("item=".length()))) {
                    out.append('|').append(part);
                }
            } else if (part.startsWith("gear=")) {
                String gear = keepListed(part.substring("gear=".length()), item -> registered(BuiltInRegistries.ITEM, item));
                if (!gear.isEmpty()) {
                    out.append("|gear=").append(gear);
                }
            } else {
                out.append('|').append(part);
            }
        }
        return out.toString();
    }

    /** 女仆的手持、护甲、背包、饰品、饰品上的法术列表与效果里去掉未注册的项；手持与护甲按槽位排列，去掉的位置留空。 */
    private static Map<String, String> registeredMaid(Map<String, String> maid) {
        Map<String, String> out = new LinkedHashMap<>(maid);
        for (String field : List.of("hand", "armor")) {
            out.computeIfPresent(field, (key, value) -> Arrays.stream(value.split(",", -1))
                    .map(item -> registered(BuiltInRegistries.ITEM, item) ? item : "").collect(Collectors.joining(",")));
        }
        for (String field : List.of("inventory", "baubles")) {
            out.computeIfPresent(field, (key, value) -> keepListed(value,
                    slot -> registered(BuiltInRegistries.ITEM, slot.substring(slot.indexOf(':') + 1))));
        }
        out.computeIfPresent("effects", (key, value) -> keepListed(value, effect -> registered(BuiltInRegistries.MOB_EFFECT, effect)));
        // 法术列表记在法术白名单（blue_note）上，这件饰品未注册时随它一起被跳过
        if (!registered(BuiltInRegistries.ITEM, Checks.NS + "blue_note")) {
            out.computeIfPresent("blueNoteSpells", (key, value) -> "");
        }
        return out;
    }

    public static Set<String> specialBlocks(ServerLevel level, StructureStage.Placed placed) {
        // 先收集出现过的方块种类，最后再换算成 ID，避免逐格构造字符串
        Set<Block> seen = new HashSet<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (StructureStage.Piece piece : ownPieces(placed)) {
            BoundingBox box = piece.extent();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int y = box.minY(); y <= box.maxY(); y++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        seen.add(level.getBlockState(cursor.set(x, y, z)).getBlock());
                    }
                }
            }
        }
        Set<String> out = new TreeSet<>();
        for (Block block : seen) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals("minecraft")) {
                out.add(COLORED_MAID_BED.matcher(id.toString()).matches() ? MAID_BED : id.toString());
            }
        }
        return out;
    }

    public static List<String> containers(ServerLevel level, StructureStage.Placed placed) {
        Map<BlockPos, BlockEntity> found = new LinkedHashMap<>();
        for (StructureStage.Piece piece : ownPieces(placed)) {
            BoundingBox box = piece.extent();
            for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
                for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                    level.getChunk(cx, cz).getBlockEntities().forEach((pos, be) -> {
                        if (box.isInside(pos)) {
                            found.put(pos, be);
                        }
                    });
                }
            }
        }
        List<String> out = new ArrayList<>();
        found.forEach((pos, be) -> {
            String id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).toString();
            String entry = container(id, be.saveWithoutMetadata(level.registryAccess()));
            if (entry != null) {
                out.add(entry);
            }
        });
        return out;
    }

    public static List<Entity> entities(ServerLevel level, StructureStage.Placed placed) {
        Set<Entity> out = new LinkedHashSet<>();
        for (StructureStage.Piece piece : ownPieces(placed)) {
            AABB box = AABB.of(piece.extent()).inflate(0.5);
            out.addAll(level.getEntities((Entity) null, box, e -> !(e instanceof Player)
                    && !(e instanceof ItemEntity) && !(e instanceof ExperienceOrb)));
        }
        return new ArrayList<>(out);
    }

    public static CompoundTag nbtOf(Entity entity) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        CompoundTag tag = output.buildResult();
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        return tag;
    }

    // ---- 以下与快照类注释里的规则逐条对应 ----

    public static String container(String block, CompoundTag nbt) {
        if (nbt.contains("LootTable")) {
            return block + "|loot=" + nbt.getStringOr("LootTable", "");
        }
        if (block.equals("minecraft:spawner")) {
            return block + "|spawn=" + nbt.getCompoundOrEmpty("SpawnData").getCompoundOrEmpty("entity").getStringOr("id", "");
        }
        String model = findString(nbt, "model_id");
        if (model != null) {
            return block + "|model=" + model;
        }
        List<String> items = new ArrayList<>();
        stacks(nbt, items);
        if (!items.isEmpty()) {
            return block + "|items=" + String.join(",", sorted(items));
        }
        return null;
    }

    public static String entity(CompoundTag nbt) {
        StringBuilder sig = new StringBuilder(nbt.getStringOr("id", ""));
        if (nbt.contains("Item") && !nbt.getCompoundOrEmpty("Item").getStringOr("id", "").isEmpty()) {
            sig.append("|item=").append(nbt.getCompoundOrEmpty("Item").getStringOr("id", ""));
        }
        List<String> gear = new ArrayList<>();
        if (!RANDOM_GEAR.contains(nbt.getStringOr("id", ""))) {
            for (String id : equipmentIds(nbt, HAND_SLOTS, "HandItems")) {
                if (!id.isEmpty()) {
                    gear.add(id);
                }
            }
            for (String id : equipmentIds(nbt, ARMOR_SLOTS, "ArmorItems")) {
                if (!id.isEmpty()) {
                    gear.add(id);
                }
            }
        }
        if (!gear.isEmpty()) {
            sig.append("|gear=").append(String.join(",", sorted(gear)));
        }
        if (nbt.contains("variant")) {
            sig.append("|variant=").append(nbt.getStringOr("variant", ""));
        }
        return sig.toString();
    }

    public static Map<String, String> maid(CompoundTag n) {
        String blue = "";
        for (CompoundTag bauble : slotStacks(n.getCompoundOrEmpty("MaidBaubleInventory")).values()) {
            ListTag ids = bauble.getCompoundOrEmpty("components")
                    .getListOrEmpty("touhou_little_maid_spell:spell_ids");
            if (!ids.isEmpty()) {
                List<String> spells = new ArrayList<>();
                for (int j = 0; j < ids.size(); j++) {
                    spells.add(ids.getStringOr(j, ""));
                }
                blue = String.join(",", spells);
            }
        }
        List<String> effects = new ArrayList<>();
        ListTag active = n.getListOrEmpty("active_effects");
        for (int i = 0; i < active.size(); i++) {
            effects.add(active.getCompoundOrEmpty(i).getStringOr("id", ""));
        }
        Map<String, String> f = new LinkedHashMap<>();
        // 女仆的模型、好感、任务、背包与日程存在数据附件里；日程按小写名字保存，快照记的是枚举名
        CompoundTag attachments = n.getCompoundOrEmpty("neoforge:attachments");
        CompoundTag task = attachments.getCompoundOrEmpty("touhou_little_maid:task");
        f.put("model_id", attachments.getCompoundOrEmpty("touhou_little_maid:profile").getStringOr("model_id", ""));
        f.put("favorability", numeric(attachments.getCompoundOrEmpty("touhou_little_maid:stats"), "favorability"));
        f.put("sitting", numeric(n, "Sitting"));
        f.put("task", task.getStringOr("task_id", ""));
        f.put("structureSpawn", numeric(n, "StructureSpawn"));
        f.put("backpack", attachments.getCompoundOrEmpty("touhou_little_maid:backpack").getStringOr("type", ""));
        f.put("scheduleMode", task.getStringOr("schedule", "").toUpperCase(Locale.ROOT));
        f.put("hand", String.join(",", equipmentIds(n, HAND_SLOTS, "HandItems")));
        f.put("armor", String.join(",", equipmentIds(n, ARMOR_SLOTS, "ArmorItems")));
        f.put("inventory", slots(n.getCompoundOrEmpty("MaidInventory")));
        f.put("baubles", slots(n.getCompoundOrEmpty("MaidBaubleInventory")));
        f.put("blueNoteSpells", blue);
        f.put("effects", String.join(",", sorted(effects)));
        return f;
    }

    private static String numeric(CompoundTag tag, String key) {
        return tag.get(key) instanceof NumericTag number ? String.valueOf(number.longValue()) : "0";
    }

    /**
     * 按给定槽位顺序列出装备的物品 ID，空槽为空串。
     * 实体存档把装备写在 equipment 下按槽位名索引；模板里女仆这类未经数据修复的旧数据仍是按顺序排的列表。
     */
    private static List<String> equipmentIds(CompoundTag nbt, List<String> slotNames, String legacyListKey) {
        List<String> ids = new ArrayList<>();
        if (nbt.contains(legacyListKey)) {
            ListTag list = nbt.getListOrEmpty(legacyListKey);
            for (int i = 0; i < list.size(); i++) {
                ids.add(list.getCompoundOrEmpty(i).getStringOr("id", ""));
            }
            return ids;
        }
        CompoundTag equipment = nbt.getCompoundOrEmpty("equipment");
        for (String slotName : slotNames) {
            ids.add(equipment.getCompoundOrEmpty(slotName).getStringOr("id", ""));
        }
        return ids;
    }

    /**
     * 背包里非空的物品，按槽位号排序。
     * 物品处理器现在把每个槽位依次写进 stacks（空槽是空复合标签）；模板里的旧数据是带 Slot 的 Items 列表。
     */
    private static SortedMap<Integer, CompoundTag> slotStacks(CompoundTag inventory) {
        SortedMap<Integer, CompoundTag> out = new TreeMap<>();
        ListTag legacyItems = inventory.getListOrEmpty("Items");
        for (int i = 0; i < legacyItems.size(); i++) {
            CompoundTag stack = legacyItems.getCompoundOrEmpty(i);
            out.put(stack.getIntOr("Slot", 0), stack);
        }
        ListTag stacks = inventory.getListOrEmpty("stacks");
        for (int i = 0; i < stacks.size(); i++) {
            CompoundTag stack = stacks.getCompoundOrEmpty(i);
            if (!stack.getStringOr("id", "").isEmpty()) {
                out.put(i, stack);
            }
        }
        return out;
    }

    private static String slots(CompoundTag inventory) {
        List<String> out = new ArrayList<>();
        slotStacks(inventory).forEach((slot, stack) -> out.add(slot + ":" + stack.getStringOr("id", "")));
        return String.join(",", out);
    }

    private static void stacks(Tag tag, List<String> out) {
        if (tag instanceof CompoundTag compound) {
            if (compound.getString("id").isPresent() && (compound.contains("count") || compound.contains("Count"))) {
                long count = compound.get(compound.contains("count") ? "count" : "Count") instanceof NumericTag number
                        ? number.longValue() : 0;
                if (!compound.getStringOr("id", "").equals("minecraft:air") && count > 0) {
                    out.add(compound.getStringOr("id", "") + "*" + count);
                }
                return;
            }
            for (String key : compound.keySet()) {
                stacks(compound.get(key), out);
            }
        } else if (tag instanceof ListTag list) {
            for (Tag element : list) {
                stacks(element, out);
            }
        }
    }

    private static String findString(Tag tag, String key) {
        if (tag instanceof CompoundTag compound) {
            if (compound.getString(key).isPresent()) {
                return compound.getStringOr(key, "");
            }
            for (String name : compound.keySet()) {
                String found = findString(compound.get(name), key);
                if (found != null) {
                    return found;
                }
            }
        } else if (tag instanceof ListTag list) {
            for (Tag element : list) {
                String found = findString(element, key);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static List<String> sorted(List<String> values) {
        return values.stream().sorted().toList();
    }
}
