package dev.badmod.client;
import dev.badmod.core.MenuParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class TrackerTest {
    @TempDir Path dir;
    @Test void persistsFrozenValuationAndDeduplicatesHeader()throws Exception {
        var tracker=new Tracker(dir);var chest=new ChestView("Gold","Master Catacombs - Floor VI",31,0,0,Map.of("ESSENCE_WITHER",42),100000.0,true,MenuParser.ChestState.AVAILABLE,List.of(),false);
        var value=new Valuation.Result(500000,6250,493750,100000,200000,193750.0,List.of());
        tracker.arm(chest,value);tracker.message("GOLD CHEST REWARDS");tracker.message("GOLD CHEST REWARDS");assertEquals(1,tracker.entries().size());
        Path file=dir.resolve(tracker.entries().getFirst().id()+".json");
        for(int n=0;n<100&&!Files.exists(file);n++)Thread.sleep(20);
        assertTrue(Files.exists(file));var restored=new Tracker(dir);assertEquals(1,restored.entries().size());
        assertEquals(193750,restored.entries().getFirst().valuation().profit());assertTrue(restored.entries().getFirst().usedKey());
    }
    @Test void previewsAndBlockedChestsDoNotCount(){
        var tracker=new Tracker(dir);tracker.message("WOOD CHEST REWARDS");assertTrue(tracker.entries().isEmpty());
        tracker.arm(new ChestView("Wood","F6",31,0,0,Map.of("ESSENCE_WITHER",1),0.0,false,MenuParser.ChestState.OPENED,List.of(),false),null);
        tracker.message("WOOD CHEST REWARDS");assertTrue(tracker.entries().isEmpty());
    }
}
