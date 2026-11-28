package dev.badmod.client;
import dev.badmod.data.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.nio.file.*;
import java.util.*;

public final class BadMod {
    public static final Path CONFIG=FabricLoader.getInstance().getConfigDir().resolve("badmod/settings.json");
    public static Settings settings=new Settings();
    public static final Catalog catalog=new Catalog();
    public static final Prices prices=new Prices(catalog,()->settings,CONFIG.getParent().resolve("auction-prices.json"));
    public static final Valuation valuation=new Valuation(catalog,prices);
    public static Tracker tracker;
    public static SavedRuns savedRuns;
    public static String configError="";
    public static List<ChestView> chests=List.of();
    public static AbstractContainerScreen<?> current;
    private static int ticks;
    private static final dev.badmod.core.DropAlertGate dropAlerts=new dev.badmod.core.DropAlertGate();
    public static void init(){
        if(Files.exists(CONFIG))try{Settings loaded=JsonFiles.read(CONFIG,Settings.class);loaded.validate();settings=loaded;}
        catch(Exception e){configError="Settings could not load. Original file preserved; fix it before saving.";BadModClient.LOG.error(configError,e);}
        prices.loadCache();
        // Account-isolated history. No account credentials are stored.
        String account=Minecraft.getInstance().getUser().getProfileId().toString();
        savedRuns=new SavedRuns(CONFIG.getParent(),account,catalog);
        tracker=new Tracker(CONFIG.getParent().resolve("tracker").resolve(account),savedRuns::confirmedPurchase);
    }
    public static void save(Settings next)throws Exception {
        if(!configError.isEmpty())throw new IllegalStateException(configError);
        next.validate();JsonFiles.write(CONFIG,next);settings=next;
    }
    public static Settings copy(){return JsonFiles.GSON.fromJson(JsonFiles.GSON.toJson(settings),Settings.class);}
    public static void tick(Minecraft mc){
        if(mc.getConnection()==null){tracker.clearPending();dropAlerts.reset();chests=List.of();current=null;return;}
        prices.tick();
        if(!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)){dropAlerts.shouldPlay(null,false,false,0);current=null;chests=List.of();return;}
        if(screen!=current&&dev.badmod.core.MenuParser.kind(screen.getTitle().getString())==dev.badmod.core.MenuParser.Kind.MAIN_CROESUS)
            refreshSavedRuns();
        if(screen!=current || ++ticks%5==0){current=screen;try{chests=ChestView.read(screen,catalog,settings);savedRuns.observe(chests);MainCroesusOverlay.update(screen);}catch(Exception e){chests=List.of();BadModClient.LOG.warn("Menu parsing failed",e);}}
        boolean special=chests.stream().anyMatch(c->c.distinguished()&&c.state()==dev.badmod.core.MenuParser.ChestState.AVAILABLE);
        if(dropAlerts.shouldPlay(screen,settings.distinguishedSound,special,System.currentTimeMillis()))
            mc.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME,1.0f));
    }
    public static void refreshSavedRuns(){savedRuns.refresh(Minecraft.getInstance().getUser().getProfileId().toString());}
    public static void click(int containerId,int index) {
        var mc=Minecraft.getInstance();
        if(!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)||screen.getMenu().containerId!=containerId)return;
        if(dev.badmod.core.MenuParser.kind(screen.getTitle().getString())!=dev.badmod.core.MenuParser.Kind.SINGLE_CHEST)return;
        try {
            for(var chest:ChestView.read(screen,catalog,settings))if(chest.slot()==index&&chest.coins()!=null)
                tracker.arm(chest,valuation.chest(chest.items(),chest.coins(),chest.key(),settings));
        }catch(Exception e){BadModClient.LOG.warn("Could not prepare purchase snapshot",e);}
    }
}
