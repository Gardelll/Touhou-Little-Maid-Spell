package com.github.yimeng261.maidspell.stagewright.client;

import com.github.tartaricacid.touhoulittlemaid.client.resource.loader.CustomPackLoader;
import com.github.tartaricacid.touhoulittlemaid.client.resource.pojo.MaidModelInfo;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.MaidSpellMod;
import com.github.yimeng261.maidspell.spell.manager.SpellBookManager;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.LoadedClasses;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.parallel.ResourceLock;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 只装车万女仆的客户端：进游戏、把传统模型与 GeckoLib 模型的女仆各一只摆在玩家眼前渲染几秒，
 * 客户端不崩溃不掉线；之后本进程里没有加载过两组法术模组的类，也没有加载过本模组引用它们的桥接类。
 */
@Scene("tlms.minimalClient")
@DisplayName("只装车万女仆的客户端")
@ResourceLock(Players.HOST_PLAYER)
class MinimalClientTest {
    private static final String CLASSIC_MODEL = "touhou_little_maid:hakurei_reimu";
    private static final String GECKO_MODEL = "geckolib:winefox_elf";
    private static final int RENDER_TICKS = 100;

    private static final List<String> ABSENT_MODS = List.of("arsmagicalegacy", "spell_engine", "spell_power", "wizards",
            "paladins", "runes", "geckolib", "player_animation_library", "patchouli", "curios");

    /** 两组法术模组自己的包。 */
    private static final String[] SPELL_MOD_PACKAGES = {
            "at.minecraftschurli.mods.arsmagicalegacy.", "net.spell_engine.", "net.spell_power."};

    private static final String OWN = "com.github.yimeng261.maidspell.";

    /** 本模组里引用了法术模组类型的类，以及只经它们才用得到的提供者与法术数据；法术模组不在时一个都不该加载。 */
    private static final List<String> BRIDGE_CLASSES = List.of(
            OWN + "compat.arsmagicalegacy.ArsMagicaLegacyBridge",
            OWN + "compat.arsmagicalegacy.client.MaidBeamRenderer",
            OWN + "compat.spell_engine.SpellEngineBridge",
            OWN + "compat.spell_engine.MaidSpellEngineCastController",
            OWN + "compat.spell_engine.MaidCastPlan",
            OWN + "compat.spell_engine.MaidCastProcessView",
            OWN + "compat.spell_engine.client.MaidCastClientEffects",
            OWN + "spell.providers.ArsMagicaLegacyProvider",
            OWN + "spell.providers.SpellEngineProvider",
            OWN + "spell.data.MaidArsMagicaSpellData",
            OWN + "spell.data.MaidSpellEngineSpellData");

    @DisplayName("传统模型与 GeckoLib 模型的女仆在眼前渲染 5 秒，客户端不崩溃不掉线，法术模组的类与桥接类都没有加载")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void maidsRenderAndSpellBridgesStayUnloaded(Game game, @Plot.Size(32) @Plot.Centered Plot plot, Player host,
                                                TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer player = Players.host(ctx, host);
        ClientSide.awaitIdle(ctx);
        ctx.run(() -> {
            ctx.check(ModList.get().isLoaded(MaidSpellMod.MOD_ID)).as("本模组已加载").isTrue();
            for (String mod : ABSENT_MODS) {
                ctx.check(ModList.get().isLoaded(mod)).as("本场景装了 " + mod).isFalse();
            }
            ctx.check(SpellBookManager.getLoadedMods()).as("已登记的法术提供者").isEmpty();
        });
        // 断言只能在测试线程上做，客户端线程只负责把看到的东西取回来
        ctx.check(ClientSide.call(ctx, () -> isGecko(CLASSIC_MODEL))).as(CLASSIC_MODEL + " 是 GeckoLib 模型").isFalse();
        ctx.check(ClientSide.call(ctx, () -> isGecko(GECKO_MODEL))).as(GECKO_MODEL + " 是 GeckoLib 模型").isTrue();

        EntityMaid[] maids = ctx.get(() -> new EntityMaid[]{
                inFront(ctx, player, CLASSIC_MODEL, -1), inFront(ctx, player, GECKO_MODEL, 1)});
        ctx.ticks(RENDER_TICKS);

        ClientView view = ClientSide.call(ctx, () -> {
            Minecraft mc = Minecraft.getInstance();
            boolean inWorld = mc.getConnection() != null && mc.level != null && mc.player != null && mc.player.isAlive();
            List<String> seenModels = new ArrayList<>();
            if (inWorld) {
                for (EntityMaid maid : maids) {
                    seenModels.add(mc.level.getEntity(maid.getId()) instanceof EntityMaid seen ? seen.getModelId() : "");
                }
            }
            return new ClientView(inWorld, mc.getFps(), seenModels, String.valueOf(mc.levelRenderer.getEntityStatistics()));
        });
        ctx.check(view.inWorld()).as("客户端仍在世界里").isTrue();
        ctx.check(view.framesPerSecond()).as("客户端最近一秒画出的帧数").isGreaterThan(0);
        ctx.check(view.seenModels()).as("客户端看到的两只女仆的模型").isEqualTo(List.of(CLASSIC_MODEL, GECKO_MODEL));
        ctx.record("entityStatistics", view.entityStatistics());
        ctx.check(renderedEntities(view.entityStatistics())).as("上一帧提交渲染的实体数").isGreaterThan(maids.length - 1);

        // 集成服的客户端与服务端同在本进程，这份清单两端都算在内
        Set<String> ownMain = LoadedClasses.withPrefix(OWN + "MaidSpellMod");
        Set<String> spellMods = LoadedClasses.withPrefix(SPELL_MOD_PACKAGES);
        Set<String> ownCompat = LoadedClasses.withPrefix(OWN + "compat.arsmagicalegacy.", OWN + "compat.spell_engine.",
                OWN + "spell.providers.", OWN + "spell.data.", OWN + "mixin.arsmagicalegacy.", OWN + "mixin.spell_engine.");
        ctx.record("loadedCompatClasses", ownCompat);
        ctx.check(ownMain).as("已加载类的清单里有本模组的主类").contains(OWN + "MaidSpellMod");
        ctx.check(spellMods).as("已加载的法术模组的类").isEmpty();
        ctx.check(ownCompat.stream().filter(name -> BRIDGE_CLASSES.stream()
                .anyMatch(bridge -> name.equals(bridge) || name.startsWith(bridge + "$"))).toList())
                .as("已加载的桥接类").isEmpty();
    }

    private record ClientView(boolean inWorld, int framesPerSecond, List<String> seenModels, String entityStatistics) {
    }

    private static boolean isGecko(String modelId) {
        return CustomPackLoader.MAID_MODELS.getInfo(modelId).map(MaidModelInfo::isGeckoModel)
                .orElseThrow(() -> new IllegalStateException("客户端模型表里没有 " + modelId));
    }

    /** 玩家视线前方 3 格、向右偏 side 格处面朝玩家站着的女仆（服务端线程）。 */
    private static EntityMaid inFront(Stage ctx, ServerPlayer player, String modelId, int side) {
        EntityMaid maid = Actors.stillMaid(ctx, 0, 0, 0);
        maid.setModelId(modelId);
        Vec3 look = player.getLookAngle();
        Vec3 right = new Vec3(-look.z, 0, look.x).normalize();
        Vec3 at = player.getEyePosition().add(look.scale(3)).add(right.scale(side));
        maid.snapTo(at.x, player.getY(), at.z, player.getYRot() + 180, 0);
        return maid;
    }

    /** 从形如 "E: 3/12, SD: 10" 的统计里取斜杠前的数；取不到时为 -1。 */
    private static int renderedEntities(String statistics) {
        if (statistics == null || !statistics.startsWith("E: ") || statistics.indexOf('/') < 0) {
            return -1;
        }
        return Integer.parseInt(statistics.substring(3, statistics.indexOf('/')).trim());
    }
}
