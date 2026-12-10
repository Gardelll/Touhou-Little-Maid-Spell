package com.github.yimeng261.maidspell;

import com.github.yimeng261.maidspell.compat.curios.CuriosCompat;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.TouhouLittleMaidLegacyModelPackCleaner;
import com.github.yimeng261.maidspell.compat.touhou_little_maid.TouhouLittleMaidModelPackInstaller;
import com.github.yimeng261.maidspell.item.MaidSpellItems;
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
        MaidSpellItems.register(modEventBus);
        CuriosCompat.init();

        // 配置文件按功能放进 config/<modid>/ 目录；旧的根目录配置先迁移，再注册新配置
        ConfigMigration.migrate();
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.COMBAT_SPEC, MOD_ID + "/combat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.BAUBLES_SPEC, MOD_ID + "/baubles.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.RETREAT_SPEC, MOD_ID + "/retreat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.COMPAT_SPEC, MOD_ID + "/compat.toml");
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.WORLDGEN_SPEC, MOD_ID + "/worldgen.toml");
        if (dist.isClient()) {
            modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        }
    }

    private void setup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SpellBookManager.finishRegistration();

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
