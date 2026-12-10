package com.github.yimeng261.maidspell.debug;

import com.github.yimeng261.maidspell.event.FestivalGreetingManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;


/**
 * Maid Spell 统一命令
 * <p>
 * 用法:
 * /maidspell festival <festival_id>                   - 节日祝福测试
 */
@EventBusSubscriber
public class MaidSpellCommand {
    /**
     * 节日 ID 自动补全提供器
     */
    private static final SuggestionProvider<CommandSourceStack> FESTIVAL_SUGGESTIONS = (context, builder)
            -> SharedSuggestionProvider.suggest(FestivalGreetingManager.getAllFestivalIds(), builder);

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("maidspell")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));

        // 接缝（世界）：/maidspell retreat reset <player> 依赖归隐之地的数据类

        // 节日祝福测试命令
        // /maidspell festival <festival_id>
        root.then(Commands.literal("festival")
                .then(Commands.argument("festival_id", StringArgumentType.string())
                        .suggests(FESTIVAL_SUGGESTIONS)
                        .executes(MaidSpellCommand::executeFestivalGreeting)
                )
        );

        dispatcher.register(root);
    }

    /**
     * 执行节日祝福测试命令
     */
    private static int executeFestivalGreeting(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        String festivalId = StringArgumentType.getString(context, "festival_id");

        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            context.getSource().sendFailure(Component.literal("此命令只能由玩家执行"));
            return 0;
        }

        FestivalGreetingManager.sendTestGreeting(player, festivalId);
        return 1;
    }
}
