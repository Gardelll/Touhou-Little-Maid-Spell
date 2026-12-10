package com.github.yimeng261.maidspell;

import com.github.yimeng261.maidspell.client.EnderPocketClientConfig;
import com.github.yimeng261.maidspell.compat.curios.CuriosCompat;
import com.github.yimeng261.maidspell.compat.spell_engine.MaidCastProcessSync;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.TouhouLittleMaidLegacyModelPackCleaner;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.TouhouLittleMaidModelPackInstaller;
import com.github.yimeng261.maidspell.event.TravelerTitlesStructureEvents;
import com.github.yimeng261.maidspell.item.MaidSpellItems;
import com.github.yimeng261.maidspell.effect.MaidSpellEffects;
import com.github.yimeng261.maidspell.effect.StaranchorStunEffect;
import com.github.yimeng261.maidspell.event.FoxLeafOwnerWaterWalking;
import com.github.yimeng261.maidspell.event.StaranchorPearlEvents;
import com.github.yimeng261.maidspell.item.MaidSpellCreativeTab;
import com.github.yimeng261.maidspell.item.MaidSpellDataComponents;
import com.github.yimeng261.maidspell.item.bauble.anchorCore.AnchorCoreBauble;
import com.github.yimeng261.maidspell.item.bauble.fragrantIngenuity.FragrantIngenuityBauble;
import com.github.yimeng261.maidspell.player.ChunkLoadingData;
import net.minecraft.core.Registry;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import com.github.yimeng261.maidspell.network.NetworkHandler;
import com.github.yimeng261.maidspell.particle.MaidSpellParticles;
import com.github.yimeng261.maidspell.block.MaidSpellBlocks;
import com.github.yimeng261.maidspell.block.entity.MaidSpellBlockEntities;
import com.github.yimeng261.maidspell.crafting.MaidSpellIngredientTypes;
import com.github.yimeng261.maidspell.dimension.RetreatImprintComponents;
import com.github.yimeng261.maidspell.dimension.RetreatTickets;
import com.github.yimeng261.maidspell.entity.MaidSpellEntities;
import com.github.yimeng261.maidspell.loot.OptionalModLootItem;
import com.github.yimeng261.maidspell.sound.MaidSpellSounds;
import com.github.yimeng261.maidspell.worldgen.MaidSpellStructurePieceTypes;
import com.github.yimeng261.maidspell.worldgen.MaidSpellStructurePlacements;
import com.github.yimeng261.maidspell.worldgen.MaidSpellStructures;
import com.github.yimeng261.maidspell.worldgen.structure.MaidSpellPoolElementTypes;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(MaidSpellMod.MOD_ID)
public class MaidSpellMod {
    public static final String MOD_ID = "touhou_little_maid_spell";
    public static final String MOD_NAME = "Touhou Little Maid: Spell";

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    public MaidSpellMod(IEventBus modEventBus, ModContainer modContainer, Dist dist) {
        TouhouLittleMaidLegacyModelPackCleaner.cleanGameDirectory();

        modEventBus.addListener(this::setup);
        modEventBus.addListener(AnchorCoreBauble::registerTicketController);
        AnchorCoreBauble.TICKET_TYPES.register(modEventBus);
        // 注册额外物品数据标签
        MaidSpellDataComponents.DATA_COMPONENTS.register(modEventBus);

        Registry.register(NeoForgeRegistries.ATTACHMENT_TYPES, ChunkLoadingData.ATTACHMENT_ID, ChunkLoadingData.ATTACHMENT_TYPE);
        AnchorCoreBauble.ATTACHMENT_TYPES.register(modEventBus);

        NeoForge.EVENT_BUS.register(FoxLeafOwnerWaterWalking.class);
        NeoForge.EVENT_BUS.register(StaranchorPearlEvents.class);
        NeoForge.EVENT_BUS.register(StaranchorStunEffect.class);
        MaidSpellBlocks.register(modEventBus);
        MaidSpellBlockEntities.register(modEventBus);
        MaidSpellItems.register(modEventBus);
        MaidSpellSounds.SOUNDS.register(modEventBus);
        MaidSpellEntities.register(modEventBus);
        RetreatImprintComponents.DATA_COMPONENTS.register(modEventBus);
        RetreatTickets.TICKET_TYPES.register(modEventBus);
        MaidSpellCreativeTab.register(modEventBus);
        MaidSpellEffects.register(modEventBus);
        modEventBus.addListener(FragrantIngenuityBauble::onRegisterEffects);
        modEventBus.addListener(NetworkHandler::registerMessages);
        NeoForge.EVENT_BUS.register(TravelerTitlesStructureEvents.class);
        MaidSpellParticles.PARTICLES.register(modEventBus);
        CuriosCompat.init();
        MaidCastProcessSync.register(modEventBus);
        // 注册自定义结构
        MaidSpellStructures.STRUCTURE_TYPES.register(modEventBus);
        MaidSpellStructurePlacements.STRUCTURE_PLACEMENTS.register(modEventBus);
        MaidSpellStructurePieceTypes.STRUCTURE_PIECE_TYPES.register(modEventBus);
        MaidSpellPoolElementTypes.POOL_ELEMENT_TYPES.register(modEventBus);
        MaidSpellIngredientTypes.INGREDIENT_TYPES.register(modEventBus);
        OptionalModLootItem.TYPES.register(modEventBus);

        // 配置文件按功能放进 config/<modid>/ 目录；旧的根目录配置先迁移，再注册新配置
        ConfigMigration.migrate();
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.COMBAT_SPEC, MOD_ID + "/combat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.BAUBLES_SPEC, MOD_ID + "/baubles.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.RETREAT_SPEC, MOD_ID + "/retreat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.COMPAT_SPEC, MOD_ID + "/compat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.WORLDGEN_SPEC, MOD_ID + "/worldgen.toml");
        modContainer.registerConfig(ModConfig.Type.CLIENT, EnderPocketClientConfig.SPEC,
                MOD_ID + "/client/ender_pocket.toml");
        if (dist.isClient()) {
            modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        }
    }

    private void setup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SpellBookManager.finishRegistration();
            MaidSpellBlocks.registerPottedPlants();

            // 内置女仆模型包自解压：TLM 只从 gameDir/tlm_custom_pack 读模型包。
            // 装完后强制刷一次服务端包列表，因为 TLM 自己的 initPacks 也挂在 setup 上，顺序无保证。
            if (TouhouLittleMaidModelPackInstaller.installIfNeeded()) {
                TouhouLittleMaidModelPackInstaller.reloadServerPacks();
            }

            if (checkDependencies()) {
                LOGGER.info("Dependencies verified - initialization complete");
            }
        });
    }

    private boolean checkDependencies() {
        return checkModLoaded("touhou_little_maid");
    }

    private boolean checkModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }


}
