package dev.badmod.client;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class BadModCommands {
    private BadModCommands() {}
    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher,
                                Runnable openMenu,Runnable startCapture,Runnable stopCapture) {
        dispatcher.register(literal("badmod")
            .executes(context->{openMenu.run();return 1;})
            .then(literal("capture")
                .then(literal("start").executes(context->{startCapture.run();return 1;}))
                .then(literal("stop").executes(context->{stopCapture.run();return 1;}))));
    }
}
