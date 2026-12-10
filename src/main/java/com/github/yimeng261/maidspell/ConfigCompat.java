package com.github.yimeng261.maidspell;

import net.neoforged.neoforge.common.ModConfigSpec;

/** 可选联动相关的通用配置，存放在 compat.toml。 */
final class ConfigCompat {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    static {
        BUILDER.comment("联动相关配置",
                    "Integration configurations").push("compat");
    }
    private static final ModConfigSpec.BooleanValue AUTO_INSTALL_TLM_MODEL_PACK = BUILDER
            .comment("启动时安装内置 TLM 模型包并覆盖同名文件；自行维护 tlm_custom_pack 时请关闭",
                    "Installs the bundled TLM model pack on launch, overwriting matching files; disable if managed manually.")
            .define("autoInstallTlmModelPack", true);
    private static final ModConfigSpec.DoubleValue ARS_MAGICA_COOLDOWN_TICKS_PER_MANA = BUILDER
            .comment("女仆施放 Ars Magica: Legacy 法术后的冷却：每点法力消耗折算多少 tick (默认: 1.0)。持续型法术按施放的秒数累计，结果限制在 1 到 60 秒之间",
                    "Cooldown ticks per point of mana cost after a maid casts an Ars Magica: Legacy spell. Continuous spells accumulate per second cast; the result is kept between 1 and 60 seconds.")
            .defineInRange("arsMagicaCooldownTicksPerMana", 1.0, 0.0, 20.0);

    static {
        BUILDER.pop();
    }

    static final ModConfigSpec SPEC = BUILDER.build();

    private ConfigCompat() {
    }

    static void load() {
        Config.autoInstallTlmModelPack = AUTO_INSTALL_TLM_MODEL_PACK.get();
        Config.arsMagicaCooldownTicksPerMana = ARS_MAGICA_COOLDOWN_TICKS_PER_MANA.get();
    }
}
