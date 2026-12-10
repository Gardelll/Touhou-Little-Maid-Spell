package com.github.yimeng261.maidspell.worldgen.modifier;

import com.github.yimeng261.maidspell.MaidSpellMod;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 向原版模板池添加结构
 *
 * @author Gardel &lt;gardel741@outlook.com&gt;
 * @since 2026-01-25 18:24
 */
@EventBusSubscriber
public class TemplatePoolModifier {
    private static final Identifier VILLAGE_DESERT_STREETS_POOL = Identifier.fromNamespaceAndPath("minecraft", "village/desert/streets");
    private static final Identifier VILLAGE_PLAINS_STREETS_POOL = Identifier.fromNamespaceAndPath("minecraft", "village/plains/streets");
    private static final Identifier VILLAGE_SAVANNA_STREETS_POOL = Identifier.fromNamespaceAndPath("minecraft", "village/savanna/streets");
    private static final Identifier VILLAGE_SNOWY_STREETS_POOL = Identifier.fromNamespaceAndPath("minecraft", "village/snowy/streets");
    private static final Identifier VILLAGE_TAIGA_STREETS_POOL = Identifier.fromNamespaceAndPath("minecraft", "village/taiga/streets");

    private static final Identifier ENCHANTRESS_FOOTSTEPS_VILLAGE_DESERT_STREETS_POOL = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "enchantress_footsteps/village/desert_streets");
    private static final Identifier ENCHANTRESS_FOOTSTEPS_VILLAGE_PLAINS_STREETS_POOL = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "enchantress_footsteps/village/plains_streets");
    private static final Identifier ENCHANTRESS_FOOTSTEPS_VILLAGE_SAVANNA_STREETS_POOL = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "enchantress_footsteps/village/savanna_streets");
    private static final Identifier ENCHANTRESS_FOOTSTEPS_VILLAGE_SNOWY_STREETS_POOL = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "enchantress_footsteps/village/snowy_streets");
    private static final Identifier ENCHANTRESS_FOOTSTEPS_VILLAGE_TAIGA_STREETS_POOL = Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "enchantress_footsteps/village/taiga_streets");

    private static void mergeBuildingPool(Registry<StructureTemplatePool> templatePoolRegistry, Identifier target, Identifier from) {
        StructureTemplatePool targetTemplatePool = templatePoolRegistry.getValue(target);
        StructureTemplatePool fromTemplatePool = templatePoolRegistry.getValue(from);
        if (targetTemplatePool == null || fromTemplatePool == null) {
            return;
        }
        var templates = fromTemplatePool.templates;
        targetTemplatePool.templates.addAll(templates);
        var rawTemplates = fromTemplatePool.rawTemplates;
        List<Pair<StructurePoolElement, Integer>> mergedRawTemplates = new ArrayList<>(targetTemplatePool.rawTemplates);
        mergedRawTemplates.addAll(rawTemplates);
        targetTemplatePool.rawTemplates = mergedRawTemplates;
    }

    @SubscribeEvent
    public static void modifyTemplatePoolBeforeServerStart(ServerAboutToStartEvent event) {
        Registry<StructureTemplatePool> templatePoolRegistry = event.getServer().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        mergeBuildingPool(templatePoolRegistry, VILLAGE_DESERT_STREETS_POOL, ENCHANTRESS_FOOTSTEPS_VILLAGE_DESERT_STREETS_POOL);
        mergeBuildingPool(templatePoolRegistry, VILLAGE_PLAINS_STREETS_POOL, ENCHANTRESS_FOOTSTEPS_VILLAGE_PLAINS_STREETS_POOL);
        mergeBuildingPool(templatePoolRegistry, VILLAGE_SAVANNA_STREETS_POOL, ENCHANTRESS_FOOTSTEPS_VILLAGE_SAVANNA_STREETS_POOL);
        mergeBuildingPool(templatePoolRegistry, VILLAGE_SNOWY_STREETS_POOL, ENCHANTRESS_FOOTSTEPS_VILLAGE_SNOWY_STREETS_POOL);
        mergeBuildingPool(templatePoolRegistry, VILLAGE_TAIGA_STREETS_POOL, ENCHANTRESS_FOOTSTEPS_VILLAGE_TAIGA_STREETS_POOL);
    }
}
