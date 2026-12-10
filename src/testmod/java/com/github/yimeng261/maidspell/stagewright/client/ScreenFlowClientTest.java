package com.github.yimeng261.maidspell.stagewright.client;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.yimeng261.maidspell.stagewright.support.Actors;
import com.github.yimeng261.maidspell.stagewright.support.Maids;
import com.github.yimeng261.maidspell.stagewright.support.Owners;
import com.github.yimeng261.maidspell.stagewright.support.Players;
import com.github.yimeng261.maidspell.stagewright.support.Stage;
import net.magicterra.stagewright.test.Client;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Player;
import net.magicterra.stagewright.test.Requires;
import net.magicterra.stagewright.test.Scene;
import net.magicterra.worlddriver.api.methods.client.ClientContracts;
import net.magicterra.worlddriver.api.methods.screen.ScreenBlockingApi;
import net.magicterra.worlddriver.api.methods.screen.ScreenContracts;
import net.magicterra.worlddriver.api.methods.shared.CommonTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按玩家的操作方式驱动客户端界面：
 * 按末影腰包按键打开女仆列表，点选后打开女仆背包。
 */
@DisplayName("客户端界面操作流程")
@Scene("tlms.integrated")
class ScreenFlowClientTest {
    private static final String NS = "touhou_little_maid_spell:";
    /** 等界面出现的上限（刻）。 */
    private static final int WAIT_TICKS = 300;
    private static final String POCKET_MAID = "TlmsPocketMaid";

    /** 按末影腰包按键：列出装备末影腰包的自有女仆，点选后打开她的背包界面。 */
    @DisplayName("按末影腰包按键列出戴腰包的自有女仆，点选后打开她的背包界面")
    @Test
    @Requires(Requires.Capability.CLIENT)
    void enderPocketKeyOpensMaidBackpack(Game game, Client client, @Plot.Size(32) @Plot.Centered Plot plot, Player player,
                                         TestReporter reporter) {
        Stage ctx = Stage.flat(game, plot, reporter);
        ServerPlayer owner = Players.host(ctx, player);
        ScreenBlockingApi screen = client.api(ScreenBlockingApi::of);
        // 车万女仆的饰品栏存档格式随版本变，这里直接在服务端摆好女仆，不经 summon 的 NBT
        ctx.run(() -> {
            EntityMaid maid = Owners.maid(ctx, owner, 2, 0, 0);
            maid.setCustomName(Component.literal(POCKET_MAID));
            Maids.putOn(maid, 0, Actors.stack(NS + "ender_pocket"));
        });
        try {
            // 列表由服务端在按键时生成，打开后不会刷新；女仆刚召唤时可能还没登记，列表里没有她就关掉重按
            Integer entryRef = null;
            for (int tick = 0; tick < WAIT_TICKS && entryRef == null; tick++) {
                if (screenType(screen).contains("EnderPocket")) {
                    entryRef = findWidget(screen, POCKET_MAID);
                    if (entryRef != null) {
                        break;
                    }
                    closeScreen(screen);
                }
                screen.keybind(new ScreenContracts.KeybindParams(Optional.of("key.touhou_little_maid_spell.open_ender_pocket"),
                        ScreenContracts.KeyAction.CLICK, false, Optional.empty()));
                ctx.ticks(1);
            }
            assertTrue(entryRef != null, "末影腰包列表里出现女仆 " + POCKET_MAID);
            var reply = screen.click(new ScreenContracts.ClickParams(Optional.of(entryRef), Optional.empty(), Optional.empty(),
                    0, ScreenContracts.InputRoute.SCREEN, false, Optional.empty()));
            assertInstanceOf(ClientContracts.Clicked.class, reply, "点选女仆条目");
            // 打开的是 TLM 的女仆背包界面（按背包类型不同，类名如 EmptyBackpackContainerScreen、MaidMainContainerScreen）
            awaitScreen(ctx, screen, "女仆背包界面", type -> type.endsWith("ContainerScreen") && !type.contains("EnderPocket"));
        } finally {
            closeScreen(screen);
        }
    }

    // ---- 工具 ----

    private static String screenType(ScreenBlockingApi screen) {
        return screen.screenInfo(new CommonTypes.NoParams()).type().orElse("");
    }

    private static void awaitScreen(Stage ctx, ScreenBlockingApi screen, String what, Predicate<String> accept) {
        for (int tick = 0; tick < WAIT_TICKS; tick++) {
            if (accept.test(screenType(screen))) {
                return;
            }
            ctx.ticks(1);
        }
        throw ctx.fail("等待" + what + "超时，当前界面：" + screenType(screen));
    }

    private static void closeScreen(ScreenBlockingApi screen) {
        screen.closeScreen(new ScreenContracts.CloseParams(Optional.empty()));
    }

    /** 控件树里按显示文字找控件，返回它的引用（没有时为 null）。 */
    private static Integer findWidget(ScreenBlockingApi screen, String message) {
        for (var node : screen.screenTree(new CommonTypes.NoParams()).nodes()) {
            if (node.message().filter(text -> text.contains(message)).isPresent()) {
                return node.ref();
            }
        }
        return null;
    }
}
