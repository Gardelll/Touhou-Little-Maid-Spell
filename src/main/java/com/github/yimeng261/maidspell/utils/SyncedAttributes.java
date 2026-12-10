package com.github.yimeng261.maidspell.utils;

import com.github.yimeng261.maidspell.Config;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 法术强化核心与梦云水晶共同作用的属性集合：注册名的命名空间在配置项
 * {@code syncedAttributeNamespaces} 里的全部属性。
 */
public final class SyncedAttributes {
    private static volatile List<Holder<Attribute>> selected;
    /** 配置改动后不再入选的属性；穿戴中的修饰符靠它在下一次刷新时摘掉 */
    private static volatile List<Holder<Attribute>> deselected = List.of();

    private SyncedAttributes() {
    }

    /** 当前入选的属性。实体身上未必都有，取实例时要判空。 */
    public static List<Holder<Attribute>> selected() {
        List<Holder<Attribute>> current = selected;
        if (current == null) {
            current = resolve();
            selected = current;
        }
        return current;
    }

    public static List<Holder<Attribute>> deselected() {
        return deselected;
    }

    /** 配置重新载入后调用：重新按命名空间筛选，并记下被移出的属性。 */
    public static synchronized void invalidate() {
        List<Holder<Attribute>> previous = selected;
        List<Holder<Attribute>> current = resolve();
        if (previous != null) {
            Set<Holder<Attribute>> dropped = new HashSet<>(deselected);
            dropped.addAll(previous);
            current.forEach(dropped::remove);
            deselected = List.copyOf(dropped);
        }
        selected = current;
    }

    /** 从实体全部属性上摘掉指定修饰符，不依赖当前配置，卸下饰品时用。 */
    public static void removeModifierEverywhere(LivingEntity entity, Identifier modifierId) {
        BuiltInRegistries.ATTRIBUTE.listElements().forEach(holder -> {
            AttributeInstance instance = entity.getAttribute(holder);
            if (instance != null) {
                instance.removeModifier(modifierId);
            }
        });
    }

    private static List<Holder<Attribute>> resolve() {
        Set<String> namespaces = Set.copyOf(Config.syncedAttributeNamespaces);
        if (namespaces.isEmpty()) {
            return List.of();
        }
        return BuiltInRegistries.ATTRIBUTE.listElements()
                .filter(holder -> namespaces.contains(holder.key().identifier().getNamespace()))
                .<Holder<Attribute>>map(holder -> holder)
                .toList();
    }
}
