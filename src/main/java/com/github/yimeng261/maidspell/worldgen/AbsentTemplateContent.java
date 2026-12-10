package com.github.yimeng261.maidspell.worldgen;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

/**
 * 模板里放着未安装模组的物品与属性；原版对它们逐条解码失败，每放置一次模板就整段警告一遍，
 * 而且一个实体只要有一条属性认不出，它存下的全部属性都会被丢弃。模板加载后在内存里先剔掉这些条目，模板文件本身不动。
 */
public final class AbsentTemplateContent {
    /** 属性注册名里已取消的类别前缀；模组实体的存档不经原版数据升级，模板里还留着带前缀的旧名。 */
    private static final List<String> LEGACY_ATTRIBUTE_PREFIXES = List.of("generic.", "player.", "zombie.");

    private AbsentTemplateContent() {
    }

    public static void strip(List<StructureTemplate.Palette> palettes, List<StructureTemplate.StructureEntityInfo> entities) {
        for (StructureTemplate.Palette palette : palettes) {
            for (StructureTemplate.StructureBlockInfo block : palette.blocks()) {
                if (block.nbt() != null) {
                    stripAbsentSlotItems(block.nbt());
                }
            }
        }
        for (StructureTemplate.StructureEntityInfo entity : entities) {
            stripAbsentSlotItems(entity.nbt);
            repairAttributes(entity.nbt);
        }
    }

    /** 只处理按槽位存放的物品列表：删掉一项不影响其余各项的位置。 */
    private static void stripAbsentSlotItems(CompoundTag tag) {
        for (String key : List.copyOf(tag.keySet())) {
            Tag child = tag.get(key);
            if (child instanceof CompoundTag compound) {
                stripAbsentSlotItems(compound);
            } else if (child instanceof ListTag list) {
                list.removeIf(element -> element instanceof CompoundTag stack && isAbsentSlotItem(stack));
                for (Tag element : list) {
                    if (element instanceof CompoundTag compound) {
                        stripAbsentSlotItems(compound);
                    }
                }
            }
        }
    }

    private static boolean isAbsentSlotItem(CompoundTag stack) {
        if (!stack.contains("Slot") || !stack.contains("count")) {
            return false;
        }
        Identifier itemId = Identifier.tryParse(stack.getStringOr("id", ""));
        return itemId != null && !BuiltInRegistries.ITEM.containsKey(itemId);
    }

    private static void repairAttributes(CompoundTag entity) {
        entity.getList("attributes").ifPresent(attributes -> attributes.removeIf(element ->
                element instanceof CompoundTag attribute && !resolveAttribute(attribute)));
        for (Tag passenger : entity.getListOrEmpty("Passengers")) {
            if (passenger instanceof CompoundTag passengerTag) {
                repairAttributes(passengerTag);
            }
        }
    }

    /** 认得出的属性留下（旧名改成现名），认不出的返回 false。 */
    private static boolean resolveAttribute(CompoundTag attribute) {
        Identifier attributeId = Identifier.tryParse(attribute.getStringOr("id", ""));
        if (attributeId == null) {
            return false;
        }
        if (BuiltInRegistries.ATTRIBUTE.containsKey(attributeId)) {
            return true;
        }
        for (String prefix : LEGACY_ATTRIBUTE_PREFIXES) {
            if (attributeId.getPath().startsWith(prefix)) {
                Identifier renamed = attributeId.withPath(attributeId.getPath().substring(prefix.length()));
                if (BuiltInRegistries.ATTRIBUTE.containsKey(renamed)) {
                    attribute.putString("id", renamed.toString());
                    return true;
                }
            }
        }
        return false;
    }
}
