package dev.badmod.client;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BadModCommandsTest {
    @Test void rootCommandOffersTabCompletionAndOpensMenu() throws Exception {
        var dispatcher=new CommandDispatcher<FabricClientCommandSource>();
        var calls=new ArrayList<String>();
        BadModCommands.register(dispatcher,()->calls.add("open"),()->calls.add("start"),()->calls.add("stop"));
        var suggestions=dispatcher.getCompletionSuggestions(dispatcher.parse("bad",null)).get().getList();
        assertTrue(suggestions.stream().anyMatch(s->s.getText().equals("badmod")));
        assertEquals(1,dispatcher.execute("badmod",null));
        assertEquals(List.of("open"),calls);
    }
    @Test void diagnosticSubcommandsRemainAvailableWithoutOpeningMenu() throws Exception {
        var dispatcher=new CommandDispatcher<FabricClientCommandSource>();
        var calls=new ArrayList<String>();
        BadModCommands.register(dispatcher,()->calls.add("open"),()->calls.add("start"),()->calls.add("stop"));
        dispatcher.execute("badmod capture start",null);
        dispatcher.execute("badmod capture stop",null);
        assertEquals(List.of("start","stop"),calls);
    }
}
