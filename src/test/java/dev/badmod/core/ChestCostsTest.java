package dev.badmod.core;

import com.google.gson.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ChestCostsTest {
    private long cost(String dungeon,int floor,String chest,Map<String,Integer> items) {
        return ChestCosts.calculate(dungeon,floor,chest,items).orElseThrow();
    }
    @Test void allFloorsAndModesHaveTheirOwnBaseCosts() {
        for(String dungeon:List.of("catacombs","master_catacombs"))for(int floor=1;floor<=7;floor++) {
            var essence=Map.of("ESSENCE_UNDEAD",50,"ESSENCE_WITHER",25);
            assertEquals(0,cost(dungeon,floor,"wood",essence));
            assertEquals(floor==1?25000:floor==2?50000:100000,cost(dungeon,floor,"gold",essence));
            assertEquals(floor==1?50000:floor==2?100000:250000,cost(dungeon,floor,"diamond",essence));
            // The detailed Floor II loot table specifies 200k, unlike the overview's 250k.
            assertEquals(floor==1?100000:floor==2?200000:500000,cost(dungeon,floor,"emerald",essence));
            assertEquals(floor==1?250000:floor==2?500000:1000000,cost(dungeon,floor,"obsidian",essence));
            if(floor>=5)assertEquals(2000000,cost(dungeon,floor,"bedrock",essence));
            else assertTrue(ChestCosts.calculate(dungeon,floor,"bedrock",essence).isEmpty());
        }
    }
    @Test void rewardSurchargeDependsOnChestTier() {
        var tooth=Map.of("GIANT_TOOTH",1,"ESSENCE_UNDEAD",80);
        assertEquals(500000,cost("master_catacombs",6,"gold",tooth));
        assertEquals(500000,cost("master_catacombs",6,"diamond",tooth));
        assertEquals(500000,cost("master_catacombs",6,"emerald",tooth));
        assertEquals(1000000,cost("master_catacombs",6,"obsidian",tooth));
        assertEquals(2000000,cost("master_catacombs",6,"bedrock",tooth));
    }
    @Test void addsAllRewardSurchargesAndNeverChargesForEssence() {
        assertEquals(10000000,cost("master_catacombs",6,"obsidian",Map.of("RECOMBOBULATOR_3000",1,"SOULWEAVER_GLOVES",1,"ESSENCE_WITHER",90,"ESSENCE_UNDEAD",136)));
        assertEquals(25000000,cost("master_catacombs",6,"bedrock",Map.of("GIANTS_SWORD",1,"ENCHANTMENT_ULTIMATE_BANK_3",1)));
    }
    @Test void booksPetsAndMasterOnlyRewardsUseTheirSpecificTables() {
        assertEquals(500000,cost("catacombs",6,"gold",Map.of("ENCHANTMENT_ULTIMATE_SWARM_1",1)));
        assertEquals(8000000,cost("master_catacombs",6,"bedrock",Map.of("FOURTH_MASTER_STAR",1)));
        assertTrue(ChestCosts.calculate("catacombs",6,"bedrock",Map.of("FOURTH_MASTER_STAR",1)).isEmpty());
        assertEquals(15000000,cost("master_catacombs",4,"obsidian",Map.of("SPIRIT_MASK",1)));
        assertEquals(100000,cost("master_catacombs",1,"emerald",Map.of("SHARD_BONZO",1)));
        assertEquals(1000000,cost("catacombs",4,"diamond",Map.of("PET_SPIRIT_EPIC",1)));
        assertEquals(5000000,cost("catacombs",4,"obsidian",Map.of("PET_SPIRIT_LEGENDARY",1)));
    }
    @Test void shinyUsesSameChestSurcharge() {
        assertEquals(cost("master_catacombs",7,"bedrock",Map.of("NECRON_HANDLE",1)),cost("master_catacombs",7,"bedrock",Map.of("SHINY_NECRON_HANDLE",1)));
    }
    @Test void unrecognizedOrIncompleteLootCannotBecomeAFreeChest() {
        for(var items:List.of(Map.<String,Integer>of(),Map.of("UNKNOWN:new_drop",1),Map.of("GIANT_TOOTH",0),Map.of("ESSENCE_WITHER",-1)))
            assertTrue(ChestCosts.calculate("master_catacombs",6,"gold",items).isEmpty());
        assertTrue(ChestCosts.calculate("other",6,"gold",Map.of("ESSENCE_WITHER",1)).isEmpty());
        assertTrue(ChestCosts.calculate("catacombs",8,"gold",Map.of("ESSENCE_WITHER",1)).isEmpty());
        assertTrue(ChestCosts.calculate("catacombs",6,"new_chest",Map.of("ESSENCE_WITHER",1)).isEmpty());
    }
    private JsonElement fixture(String file) {
        return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/captures/"+file)),StandardCharsets.UTF_8));
    }
    @Test void agreesWithEveryCapturedRunChestCost() {
        var identity=new ItemIdentity();Set<String> unique=new HashSet<>();
        for(String file:List.of("first-session.json","purchase-session.json")) {
            var data=fixture(file);var menus=data.isJsonArray()?data.getAsJsonArray():data.getAsJsonObject().getAsJsonArray("menus");
            for(var element:menus) {
                var menu=element.getAsJsonObject();String title=menu.get("title").getAsString();
                if(MenuParser.kind(title)!=MenuParser.Kind.RUN_CHESTS)continue;
                String dungeon=title.startsWith("Master ")?"master_catacombs":"catacombs";
                int floor=List.of("","I","II","III","IV","V","VI","VII").indexOf(title.substring(title.lastIndexOf(' ')+1));
                for(var slotElement:menu.getAsJsonArray("slots")) {
                    var slot=slotElement.getAsJsonObject();String name=MenuParser.plain(slot.get("name").getAsString());
                    if(!MenuParser.chestName(name))continue;
                    var lore=slot.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList();
                    var actual=MenuParser.cost(lore);if(actual.isEmpty())continue;
                    Map<String,Integer> items=new TreeMap<>();
                    for(var loot:MenuParser.runChestLoot(lore)) {
                        var resolved=identity.fromLore(loot.name()+" x"+loot.quantity()).orElseThrow();
                        items.merge(resolved.key(),resolved.quantity(),Integer::sum);
                    }
                    String description=title+"/"+name+"/"+items;
                    assertEquals(actual.get().coins().longValueExact(),cost(dungeon,floor,name.toLowerCase(Locale.ROOT),items),description);
                    unique.add(description+"/"+actual.get().coins());
                }
            }
        }
        assertEquals(23,unique.size());
    }
    @Test void allThirtySixCachedApiChestsHaveCalculableCosts() {
        var runs=TreasureData.parse(fixture("api-treasures.json").getAsJsonObject(),new Catalog().ids(new Settings()));
        int count=0;
        for(var run:runs)for(var chest:run.chests()) {
            assertTrue(ChestCosts.calculate(run,chest).isPresent(),run.label()+"/"+chest.type()+"/"+chest.items());count++;
        }
        assertEquals(36,count);
    }
}
