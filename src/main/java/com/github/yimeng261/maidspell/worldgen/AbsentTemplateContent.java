package com.github.yimeng261.maidspell.worldgen;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;

/**
 * 模板里放着未安装模组的物品、属性与数据附件；原版对它们逐条解码失败，每放置一次模板就整段警告一遍，
 * 而且一个实体只要有一条属性认不出，它存下的全部属性都会被丢弃。模板加载后在内存里先剔掉这些条目，模板文件本身不动。
 */
public final class AbsentTemplateContent {
    /** 属性注册名里已取消的类别前缀；模组实体的存档不经原版数据升级，模板里还留着带前缀的旧名。 */
    private static final List<String> LEGACY_ATTRIBUTE_PREFIXES = List.of("generic.", "player.", "zombie.");
    private static final String ATTACHMENTS = "neoforge:attachments";
    private static final String POTION_CONTENTS = "minecraft:potion_contents";

    private AbsentTemplateContent() {
    }

    public static void strip(List<StructureTemplate.Palette> palettes, List<StructureTemplate.StructureEntityInfo> entities) {
        for (StructureTemplate.Palette palette : palettes) {
            for (StructureTemplate.StructureBlockInfo block : palette.blocks()) {
                if (block.nbt() != null) {
                    stripAbsentSlotItems(block.nbt());
                    stripAbsentAttachments(block.nbt());
                }
            }
        }
        for (StructureTemplate.StructureEntityInfo entity : entities) {
            stripAbsentSlotItems(entity.nbt);
            repairEntity(entity.nbt);
        }
    }

    public static boolean isRegisteredBlock(Identifier blockId) {
        return BuiltInRegistries.BLOCK.containsKey(blockId);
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
        return isAbsentStack(stack);
    }

    /**
     * 物品本身未注册，或者是原版药水瓶、药箭一类却装着未注册的药水：后者解码时只丢掉药水组件，
     * 留下一件没有任何效果的物品，实质上仍是未安装模组的内容。
     */
    public static boolean isAbsentStack(CompoundTag stack) {
        Identifier itemId = Identifier.tryParse(stack.getStringOr("id", ""));
        if (itemId == null) {
            return false;
        }
        return !BuiltInRegistries.ITEM.containsKey(itemId) || hasAbsentPotion(stack.getCompoundOrEmpty("components"));
    }

    /** 药水组件既可以写成带 potion 字段的复合标签，也可以直接写成药水编号。 */
    private static boolean hasAbsentPotion(CompoundTag components) {
        String potion = components.getString(POTION_CONTENTS)
                .orElseGet(() -> components.getCompoundOrEmpty(POTION_CONTENTS).getStringOr("potion", ""));
        Identifier potionId = potion.isEmpty() ? null : Identifier.tryParse(potion);
        return potionId != null && !BuiltInRegistries.POTION.containsKey(potionId);
    }

    private static void repairEntity(CompoundTag entity) {
        entity.getList("attributes").ifPresent(attributes -> attributes.removeIf(element ->
                element instanceof CompoundTag attribute && !resolveAttribute(attribute)));
        // 装备按部位名存放，其中一件认不出会连累整套装备读不出来
        entity.getCompound("equipment").ifPresent(equipment -> equipment.keySet().removeIf(slot ->
                equipment.get(slot) instanceof CompoundTag stack && isAbsentStack(stack)));
        // 物品展示框里认不出的展示物只会留下空框，先拿掉免得每次放置都报一遍
        if (entity.get("Item") instanceof CompoundTag displayed && isAbsentStack(displayed)) {
            entity.remove("Item");
        }
        // 女仆的效果留到放置时再剔：预设效果快照要先按完整列表记下未安装模组的效果名
        if (!LegacyMaidData.MAID_ID.equals(entity.getStringOr("id", ""))) {
            stripAbsentEffects(entity);
        }
        stripAbsentAttachments(entity);
        for (Tag passenger : entity.getListOrEmpty("Passengers")) {
            if (passenger instanceof CompoundTag passengerTag) {
                repairEntity(passengerTag);
            }
        }
    }

    /** 效果列表整体解码，其中一条认不出会连累其余效果一起丢失。 */
    public static void stripAbsentEffects(CompoundTag entity) {
        entity.getList("active_effects").ifPresent(effects -> effects.removeIf(element ->
                element instanceof CompoundTag effect && isAbsentEffect(effect)));
    }

    private static boolean isAbsentEffect(CompoundTag effect) {
        Identifier effectId = Identifier.tryParse(effect.getStringOr("id", ""));
        return effectId != null && !BuiltInRegistries.MOB_EFFECT.containsKey(effectId);
    }

    private static void stripAbsentAttachments(CompoundTag holder) {
        holder.getCompound(ATTACHMENTS).ifPresent(attachments -> {
            attachments.keySet().removeIf(key -> {
                Identifier attachmentId = Identifier.tryParse(key);
                return attachmentId != null && !NeoForgeRegistries.ATTACHMENT_TYPES.containsKey(attachmentId);
            });
            if (attachments.isEmpty()) {
                holder.remove(ATTACHMENTS);
            }
        });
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
