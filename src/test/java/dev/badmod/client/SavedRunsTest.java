package dev.badmod.client;
import dev.badmod.core.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SavedRunsTest {
    @TempDir Path folder;
    private final List<SavedRuns> services=new ArrayList<>();
    private SavedRuns service(){var service=new SavedRuns(folder,"test",new Catalog());services.add(service);return service;}
    @org.junit.jupiter.api.AfterEach void finishWrites(){services.forEach(SavedRuns::close);}
    private TreasureData.Chest chest(String id,boolean paid,int rerolls){return new TreasureData.Chest(id,"gold",Map.of("ESSENCE_WITHER",100),paid,rerolls);}
    private TreasureData.Run run(String id,TreasureData.Chest... chests){return new TreasureData.Run(id,100,"master_catacombs",6,List.of(chests));}
    private Valuation value(Settings settings){
        var p=new Prices(new Catalog());
        p.bazaar=Map.of("ESSENCE_WITHER",new Prices.Quote(1000,2000,Double.NaN,System.currentTimeMillis()),"DUNGEON_CHEST_KEY",new Prices.Quote(10000,20000,Double.NaN,System.currentTimeMillis()));
        return new Valuation(new Catalog(),p);
    }
    @Test void calculatedCostIsReplacedOnlyByAMatchingObservedChest(){
        var service=service();var c=chest("c",false,0);var r=run("r",c);service.runs=List.of(r);
        var settings=new Settings();var v=value(settings);
        var before=service.estimate(r,c,false,v,settings);assertTrue(before.estimated());assertEquals(100000,before.value().coins());assertEquals(-1125,before.value().profit());
        service.observe(List.of(new ChestView("Gold",r.menuTitle(),10,0,0,c.items(),25000.0,false,MenuParser.ChestState.AVAILABLE,List.of(),false)));
        var after=service.estimate(r,c,false,v,settings);assertFalse(after.estimated());assertEquals(73875,after.value().profit());
        var rerolled=chest("c",false,1);var again=service.estimate(run("r",rerolled),rerolled,false,v,settings);
        assertTrue(again.estimated());assertEquals(100000,again.value().coins());
    }
    @Test void ambiguousRunsDoNotBorrowEachOthersCosts(){
        var service=service();var c=chest("c",false,0);var r=run("r",c);service.runs=List.of(r,run("other",chest("d",false,0)));
        service.observe(List.of(new ChestView("Gold",r.menuTitle(),10,0,0,c.items(),25000.0,false,MenuParser.ChestState.AVAILABLE,List.of(),false)));
        assertTrue(service.estimate(r,c,false,value(new Settings()),new Settings()).estimated());
    }
    @Test void paidChestsCannotBeRecommendedAndSecondChestIncludesKey(){
        var service=service();var c=chest("c",false,0);var r=run("r",c,new TreasureData.Chest("d","wood",Map.of("ESSENCE_WITHER",50),true,0));service.runs=List.of(r);
        var s=new Settings();s.minimumProfit=0;var rule=new Settings.ItemRule();rule.customPrice=2000.0;s.items.put("ESSENCE_WITHER",rule);
        assertEquals(0,service.choice(r,value(s),s).first());assertNull(service.choice(r,value(s),s).second());
        assertEquals(87862.5,service.estimate(r,c,true,value(s),s).value().profit());
    }
    @Test void missingCostCannotRecommendAnOtherwisePricedChest(){
        var service=service();var c=new TreasureData.Chest("future","gold",Map.of("FUTURE_REWARD",1),false,0);var r=run("r",c);
        var s=new Settings();var rule=new Settings.ItemRule();rule.customPrice=10000000.0;s.items.put("FUTURE_REWARD",rule);
        var estimate=service.estimate(r,c,false,value(s),s);
        assertNull(estimate.value().profit());assertTrue(Double.isNaN(estimate.value().coins()));assertTrue(estimate.value().missing().contains("Chest cost"));
        assertNull(service.choice(r,value(s),s).first());
        service.runs=List.of(r);
        service.observe(List.of(new ChestView("Gold",r.menuTitle(),10,0,0,c.items(),250000.0,false,MenuParser.ChestState.AVAILABLE,List.of(),false)));
        var observed=service.estimate(r,c,false,value(s),s);
        assertTrue(observed.value().complete());assertEquals(250000,observed.value().coins());assertFalse(observed.estimated());
    }
    @Test void confirmedPurchaseAndObservedCostSurviveCacheReload() throws Exception {
        var service=service();var c=chest("c",false,0);var r=run("r",c);service.runs=List.of(r);service.profile="profile-test";
        service.confirmedPurchase(new Tracker.Entry("purchase","now","Gold",r.menuTitle(),c.items(),25000,false,null));
        assertTrue(service.paid(c));
        var path=folder.resolve("saved-runs-test.json");
        long deadline=System.nanoTime()+2_000_000_000L;
        while(!java.nio.file.Files.exists(path)&&System.nanoTime()<deadline)Thread.sleep(10);
        assertTrue(java.nio.file.Files.exists(path));
        var restored=service();
        assertEquals("profile-test",restored.profile);assertEquals(1,restored.runs.size());assertTrue(restored.paid(c));
        var estimate=restored.estimate(r,c,false,value(new Settings()),new Settings());
        assertFalse(estimate.estimated());assertEquals(25000,estimate.value().coins());assertFalse(estimate.available());
    }
}
