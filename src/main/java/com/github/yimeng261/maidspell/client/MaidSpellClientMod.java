package com.github.yimeng261.maidspell.client;

import com.github.yimeng261.maidspell.client.renderer.entity.WindSeekingBellRenderer;
import com.github.yimeng261.maidspell.entity.MaidSpellEntities;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.client.model.AscensionHaloModel;
import com.github.yimeng261.maidspell.client.overlay.EnderPocketHudOverlay;
import com.github.yimeng261.maidspell.client.particle.VoidSpellParticle;
import com.github.yimeng261.maidspell.compat.arsmagicalegacy.client.MaidBeamRenderer;
import com.github.yimeng261.maidspell.compat.spell_engine.client.MaidCastClientEffects;
import com.github.yimeng261.maidspell.compat.travelerstitles.client.TravelerTitlesStructureClient;
import com.github.yimeng261.maidspell.particle.MaidSpellParticles;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddPackFindersEvent;

@EventBusSubscriber(modid = MaidSpellMod.MOD_ID, value = Dist.CLIENT)
public class MaidSpellClientMod {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(MaidSpellClientMod::registerTravelerTitlesCompat);
        event.enqueueWork(MaidSpellClientMod::registerArsMagicaLegacyCompat);
        event.enqueueWork(MaidSpellClientMod::registerSpellEngineCompat);
    }

    /** 光束渲染引用 Ars Magica: Legacy 的客户端类，只在装了它时登记，否则不会加载到那个类 */
    private static void registerArsMagicaLegacyCompat() {
        if (ModList.get().isLoaded("arsmagicalegacy")) {
            NeoForge.EVENT_BUS.register(MaidBeamRenderer.class);
        }
    }

    private static void registerSpellEngineCompat() {
        if (ModList.get().isLoaded("spell_engine")) {
            MaidCastClientEffects.register();
        }
    }

    private static void registerTravelerTitlesCompat() {
        if (ModList.get().isLoaded("travelerstitles")) {
            NeoForge.EVENT_BUS.register(TravelerTitlesStructureClient.class);
        }
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(KeyBinds.CATEGORY);
        event.register(KeyBinds.OPEN_ENDER_POCKET_GUI);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "ender_pocket_status"),
                new EnderPocketHudOverlay());
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(MaidSpellParticles.VOID_SPELL.get(), VoidSpellParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(AscensionHaloModel.LAYER_LOCATION, AscensionHaloModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(MaidSpellEntities.WIND_SEEKING_BELL.get(), WindSeekingBellRenderer::new);
    }

    @SubscribeEvent
    public static void onAddPackFinders(AddPackFindersEvent event) {
        event.addPackFinders(Identifier.fromNamespaceAndPath(MaidSpellMod.MOD_ID, "legacy_pack"),
                PackType.CLIENT_RESOURCES,
                Component.translatable("pack.touhou_little_maid_spell.legacy_textures.title"),
                PackSource.BUILT_IN, false, Pack.Position.TOP);
    }
}
