package dev.badmod.client;
import dev.badmod.core.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MainCroesusSummaryTest {
    @TempDir Path folder;
    private Valuation valuation(){var p=new Prices(new Catalog());p.bazaar=Map.of("ESSENCE_WITHER",new Prices.Quote(1000,2000,Double.NaN,System.currentTimeMillis()),"DUNGEON_CHEST_KEY",new Prices.Quote(200000,400000,Double.NaN,System.currentTimeMillis()));return new Valuation(new Catalog(),p);}
    private TreasureData.Run run(){return new TreasureData.Run("r",1,"master_catacombs",6,List.of(new TreasureData.Chest("w","wood",Map.of("ESSENCE_WITHER",500),false,0),new TreasureData.Chest("g","gold",Map.of("ESSENCE_WITHER",400),false,0)));}
    @Test void liveOpenedChestIsExcludedEvenWhenApiHasNotRefreshed(){
        var s=new Settings();s.minimumProfit=90000;var service=new SavedRuns(folder,"test",new Catalog());
        var summary=service.summary(run(),MenuParser.RunState.ONE_OPENED,Set.of("Wood"),valuation(),s);
        assertEquals(97750,summary.profit());assertTrue(summary.keyWorthwhile());assertTrue(summary.estimated());
        assertEquals(0xA0808080,MainCroesusOverlay.highlight(MenuParser.RunState.ONE_OPENED,summary));
        s.minimumProfit=100000;summary=service.summary(run(),MenuParser.RunState.ONE_OPENED,Set.of("Wood"),valuation(),s);
        assertFalse(summary.keyWorthwhile());assertEquals(0,MainCroesusOverlay.highlight(MenuParser.RunState.ONE_OPENED,summary));
    }
    @Test void purpleOverridesGreenAndGrayButCompletedRunsStayDark(){
        var s=new Settings();s.minimumProfit=90000;var rule=new Settings.ItemRule();rule.distinguished=true;s.items.put("ESSENCE_WITHER",rule);
        var service=new SavedRuns(folder,"test",new Catalog());
        var first=service.summary(run(),MenuParser.RunState.UNOPENED,Set.of(),valuation(),s);
        assertEquals(592125,first.profit());assertTrue(first.distinguished());assertEquals(0xA08B42C6,MainCroesusOverlay.highlight(MenuParser.RunState.UNOPENED,first));
        var key=service.summary(run(),MenuParser.RunState.ONE_OPENED,Set.of("Wood"),valuation(),s);
        assertEquals(0xA08B42C6,MainCroesusOverlay.highlight(MenuParser.RunState.ONE_OPENED,key));
        var done=service.summary(run(),MenuParser.RunState.FULLY_OPENED,Set.of(),valuation(),s);
        assertEquals(0,done.profit());assertFalse(done.distinguished());assertEquals(0xDC08090C,MainCroesusOverlay.highlight(MenuParser.RunState.FULLY_OPENED,done));
        assertEquals(0,MainCroesusOverlay.highlight(MenuParser.RunState.ONE_OPENED,null));
    }
}
