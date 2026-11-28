package dev.badmod.client;
import com.google.gson.*;
import dev.badmod.core.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class UnknownPricesCaptureTest {
    @TempDir Path folder;
    private JsonObject fixture(){return JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/captures/unknown-prices-session.json"))).getAsJsonObject();}
    @Test void migratesTheActualCachedRewardsWithoutAnApiRequest() throws Exception {
        var file=fixture();var cache=new JsonObject();cache.addProperty("profile","test");cache.addProperty("updated",1);cache.add("runs",file.get("runs"));
        JsonFiles.write(folder.resolve("saved-runs-test.json"),cache);
        var service=new SavedRuns(folder,"test",new Catalog());assertEquals(50,service.runs.size());
        for(var run:service.runs)for(var chest:run.chests()){
            assertTrue(chest.items().keySet().stream().noneMatch(k->k.startsWith("UNKNOWN:")),chest.items().toString());
            assertTrue(ChestCosts.calculate(run,chest).isPresent(),chest.items().toString());
        }
        assertFalse(java.nio.file.Files.exists(folder.resolve("profile-api-cooldown.json")));
    }
    @Test void capturedLootCanBeValuedWhenItsMarketQuotesAreAvailable(){
        var catalog=new Catalog();var settings=new Settings();var prices=new Prices(catalog);
        // Isolate identity/cost parsing from the network; these are deliberately synthetic prices.
        var bz=new HashMap<String,Prices.Quote>();var ah=new HashMap<String,Prices.Quote>();
        for(var item:catalog.all(settings)){
            var q=new Prices.Quote(1000,1200,1000000,System.currentTimeMillis());
            (item.market().equals("BAZAAR")?bz:ah).put(item.id(),q);
        }
        prices.bazaar=Map.copyOf(bz);prices.auctions=Map.copyOf(ah);var valuation=new Valuation(catalog,prices);int count=0;
        for(var value:fixture().getAsJsonArray("previews"))for(var s:value.getAsJsonObject().getAsJsonArray("slots")){
            var lore=s.getAsJsonObject().getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList();var cost=MenuParser.cost(lore);if(cost.isEmpty())continue;
            Map<String,Integer> items=new HashMap<>();
            for(var loot:MenuParser.runChestLoot(lore))items.merge(catalog.resolve(loot.name(),settings).orElseThrow(),loot.quantity(),Integer::sum);
            assertTrue(valuation.chest(items,cost.get().coins().doubleValue(),cost.get().requiresKey(),settings).complete());count++;
        }
        assertTrue(count>50);
    }
    @Test void purchaseEvidenceResolvesEveryRunOnTheCapturedPages(){
        var file=fixture();var raw=JsonFiles.GSON.fromJson(file.get("runs"),TreasureData.Run[].class);
        var runs=TreasureData.normalize(List.of(raw),new Catalog().ids(new Settings()));
        for(var value:file.getAsJsonArray("menus")){
            var menu=value.getAsJsonObject();long at=Instant.parse(menu.get("capturedAt").getAsString()).toEpochMilli();var entries=new ArrayList<MenuRunMatcher.Entry>();
            for(var e:menu.getAsJsonArray("entries")){
                var row=e.getAsJsonObject();entries.add(MenuRunMatcher.parse(row.get("slot").getAsInt(),row.get("name").getAsString(),row.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList(),at).orElseThrow());
            }
            var matched=MenuRunMatcher.match(entries,runs);
            assertEquals(entries.size(),matched.size());
            for(int i=0;i<entries.size();i++)assertEquals("run-"+i,matched.get(entries.get(i).slot()).id());
        }
    }
}
