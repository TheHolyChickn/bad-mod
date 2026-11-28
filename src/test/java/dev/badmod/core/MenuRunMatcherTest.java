package dev.badmod.core;
import com.google.gson.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class MenuRunMatcherTest {
    private TreasureData.Run run(String id,long time,int floor){return new TreasureData.Run(id,time,"master_catacombs",floor,List.of());}
    private MenuRunMatcher.Entry row(int slot,long from,long to){return new MenuRunMatcher.Entry(slot,"master_catacombs",6,from,to,Set.of(),MenuParser.RunState.UNOPENED,Set.of());}
    @Test void allThreeCapturedMainMenusMatchTheirActualApiRuns(){
        var captures=JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/captures/main-croesus-matching.json"))).getAsJsonArray();
        var api=JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/captures/api-treasures.json"))).getAsJsonObject();
        // This API response was taken hours after these older menus, after purchases.
        // Keep time/party evidence, but don't apply later purchase state retroactively.
        var runs=TreasureData.parse(api,new Catalog().ids(new Settings())).stream()
            .map(r->new TreasureData.Run(r.id(),r.completed(),r.dungeon(),r.floor(),List.of(),r.players())).toList();
        for(var value:captures){var capture=value.getAsJsonObject();long at=Instant.parse(capture.get("capturedAt").getAsString()).toEpochMilli();var entries=new ArrayList<MenuRunMatcher.Entry>();
            for(var s:capture.getAsJsonArray("entries")){var slot=s.getAsJsonObject();entries.add(MenuRunMatcher.parse(slot.get("slot").getAsInt(),slot.get("name").getAsString(),slot.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList(),at).orElseThrow());}
            var matched=MenuRunMatcher.match(entries,runs);assertEquals(entries.size(),matched.size());
            List<String> expected=entries.size()==5?List.of("run-2","run-3","run-4","run-5","run-6"):List.of("run-3","run-4","run-5","run-6");
            assertEquals(expected,entries.stream().map(e->matched.get(e.slot()).id()).toList());
        }
    }
    @Test void coarseTimesCanBeResolvedByOrderWithoutDependingOnPageOrSlotOffset(){
        var rows=List.of(row(19,100,500),row(20,100,500));
        var matches=MenuRunMatcher.match(rows,List.of(run("newer-off-page",900,6),run("a",400,6),run("b",200,6),run("older-off-page",50,6)));
        assertEquals("a",matches.get(19).id());assertEquals("b",matches.get(20).id());
    }
    @Test void capturedPageChangesKeepAllRunEntriesRecognizable(){
        var pages=JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/captures/paginated-croesus.json"))).getAsJsonArray();
        assertEquals(3,pages.size());
        for(int i=0;i<pages.size();i++){
            var page=pages.get(i).getAsJsonObject();
            assertEquals(MenuParser.Kind.MAIN_CROESUS,MenuParser.kind(page.get("title").getAsString()));
            long at=Instant.parse(page.get("capturedAt").getAsString()).toEpochMilli();
            var entries=new ArrayList<MenuRunMatcher.Entry>();
            for(var value:page.getAsJsonArray("entries")){
                var slot=value.getAsJsonObject();
                entries.add(MenuRunMatcher.parse(slot.get("slot").getAsInt(),slot.get("name").getAsString(),
                    slot.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList(),at).orElseThrow());
            }
            assertFalse(entries.isEmpty());
            assertTrue(entries.stream().allMatch(e->e.state()!=MenuParser.RunState.UNKNOWN&&e.earliest()<=e.latest()));
        }
        // Going back restores page one's contents, despite reusing the same slot numbers.
        assertEquals(pages.get(0).getAsJsonObject().get("entries"),pages.get(2).getAsJsonObject().get("entries"));
        assertNotEquals(pages.get(0).getAsJsonObject().get("entries"),pages.get(1).getAsJsonObject().get("entries"));
    }
    @Test void missingNewRunsAndAmbiguousPagesNeverStealAnotherRunsData(){
        assertTrue(MenuRunMatcher.match(List.of(row(10,100,500),row(11,100,500)),List.of(run("only-one-in-api",300,6))).isEmpty());
        assertTrue(MenuRunMatcher.match(List.of(row(10,100,500)),List.of(run("a",400,6),run("b",200,6))).isEmpty());
    }
    @Test void roundedAgeUsesTheWholeUnitAndUnsupportedAgesRemainUnmatched(){
        var e=MenuRunMatcher.parse(10,"Master Mode The Catacombs",List.of("Floor VI","Completed: 1 hour ago","No chests opened yet!"),10_000_000).orElseThrow();
        assertTrue(e.earliest()<2_800_000);assertTrue(e.latest()>6_400_000);
        var unknown=MenuRunMatcher.parse(10,"Master Mode The Catacombs",List.of("Floor VI","Completed: just now","No chests opened yet!"),10_000_000).orElseThrow();
        assertEquals(MenuParser.RunState.UNOPENED,unknown.state());assertTrue(MenuRunMatcher.match(List.of(unknown),List.of(run("a",10_000_000,6))).isEmpty());
    }
    @Test void knownPartyDisagreementRejectsTheMatch(){
        var e=new MenuRunMatcher.Entry(10,"master_catacombs",6,0,1000,Set.of("alice"),MenuParser.RunState.UNOPENED,Set.of());
        var r=new TreasureData.Run("a",500,"master_catacombs",6,List.of(),Set.of("bob"));
        assertTrue(MenuRunMatcher.match(List.of(e),List.of(r)).isEmpty());
    }
    @Test void purchaseEvidenceRejectsConflictsButAllowsAnOlderApiSnapshot(){
        var wood=new MenuRunMatcher.Entry(10,"master_catacombs",6,0,1000,Set.of(),MenuParser.RunState.ONE_OPENED,Set.of("Wood"));
        var paidGold=new TreasureData.Chest("c","gold",Map.of(),true,0);
        var paidWood=new TreasureData.Chest("w","wood",Map.of(),true,0);
        var wrong=new TreasureData.Run("wrong",500,"master_catacombs",6,List.of(paidGold));
        var right=new TreasureData.Run("right",400,"master_catacombs",6,List.of(paidWood));
        assertEquals("right",MenuRunMatcher.match(List.of(wood),List.of(wrong,right)).get(10).id());
        assertEquals("lagging",MenuRunMatcher.match(List.of(wood),List.of(run("lagging",300,6))).get(10).id());
        assertTrue(MenuRunMatcher.match(List.of(row(10,0,1000)),List.of(right)).isEmpty());
        var spent=new TreasureData.Run("spent",400,"master_catacombs",6,List.of(paidWood,paidGold));
        assertTrue(MenuRunMatcher.match(List.of(wood),List.of(spent)).isEmpty());
    }
}
