package dev.badmod.client;

import dev.badmod.core.MenuParser;
import dev.badmod.client.mixin.ContainerScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.*;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.slf4j.*;

public final class BadModClient implements ClientModInitializer {
    public static final Logger LOG=LoggerFactory.getLogger("badmod");
    public static final CaptureSession CAPTURE=new CaptureSession();
    private boolean openMenu;
    @Override public void onInitializeClient() {
        BadMod.init();
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher,context) ->
            BadModCommands.register(dispatcher,()->openMenu=true,CAPTURE::start,()->CAPTURE.stop()));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (openMenu) { openMenu=false;mc.gui.setScreen(new BadModScreen()); }
            CAPTURE.tick(mc);
            BadMod.tick(mc);
        });
        ClientReceiveMessageEvents.GAME.register((message,overlay) -> {
            CAPTURE.gameMessage(message.getString(),overlay);
            if(!overlay)BadMod.tracker.message(message.getString());
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,width,height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            if(MenuParser.kind(screen.getTitle().getString())==MenuParser.Kind.MAIN_CROESUS){
                var access=(ContainerScreenAccessor)container;
                Screens.getWidgets(screen).add(new DarkButton(
                    Math.max(3,Math.min(width-71,access.badmod$left()+182)),Math.max(3,access.badmod$top()-24),68,20,
                    Component.literal("Saved runs"),button->mc.gui.setScreen(BadModScreen.savedRuns())));
            }
            ScreenEvents.afterBackground(screen).register((s,g,mx,my,dt) -> {
                if (!BadMod.settings.overlays || MenuParser.kind(s.getTitle().getString())!=MenuParser.Kind.MAIN_CROESUS) return;
                MainCroesusOverlay.background(container,g);
            });
            ScreenEvents.afterForeground(screen).register((s,g,mx,my,dt) -> {MainCroesusOverlay.foreground(container,g,mx,my);Overlays.draw(container,g,mx,my);});
            ScreenEvents.afterExtract(screen).register((s,g,mx,my,dt) -> {
                if (!CAPTURE.recording()) return;
                g.fill(0,0,s.width,20,0xDD101522);
                g.text(mc.font,"Bad Mod capture: "+MenuParser.kind(s.getTitle().getString()).name().toLowerCase(java.util.Locale.ROOT).replace('_',' ')+" | /badmod capture stop",5,6,0xFF72E5D0);
            });
        });
        LOG.info("Bad Mod initialized for Minecraft 26.2");
    }
    public static String money(double value) {
        double a=Math.abs(value);String sign=value<0?"-":"";
        if(a>=1_000_000_000)return sign+String.format(java.util.Locale.ROOT,"%.2fb",a/1_000_000_000);
        if(a>=1_000_000)return sign+String.format(java.util.Locale.ROOT,"%.2fm",a/1_000_000);
        if(a>=1000)return sign+String.format(java.util.Locale.ROOT,"%.1fk",a/1000);
        return sign+String.format(java.util.Locale.ROOT,"%.0f",a);
    }
    public static void say(String message) { say(Component.literal(message)); }
    public static void say(Component message) {
        var mc=Minecraft.getInstance();
        if(mc==null)return;
        var player=mc.player;
        if (player!=null) player.sendSystemMessage(Component.literal("[Bad Mod] ").append(message));
    }
}
