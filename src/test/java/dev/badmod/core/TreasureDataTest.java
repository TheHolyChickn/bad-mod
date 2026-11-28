package dev.badmod.core;
import com.google.gson.*;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class TreasureDataTest {
    @Test void parsesTheActualApiResponseWithoutLosingEssenceOrUltimateBooks(){
        var raw=JsonParser.parseReader(new InputStreamReader(getClass().getResourceAsStream("/captures/api-treasures.json"))).getAsJsonObject();
        var runs=TreasureData.parse(raw,new Catalog().ids(new Settings()));
        assertEquals(8,runs.size());assertEquals(36,runs.stream().mapToInt(r->r.chests().size()).sum());
        for(var run:runs)for(var chest:run.chests())assertTrue(chest.items().keySet().stream().noneMatch(id->id.startsWith("UNKNOWN:")),chest.items().toString());
        var wood=runs.stream().flatMap(r->r.chests().stream()).filter(c->c.id().equals("chest-0")).findFirst().orElseThrow();
        assertEquals(Map.of("ENCHANTMENT_FEATHER_FALLING_6",1,"ENCHANTMENT_INFINITE_QUIVER_6",1,"ESSENCE_UNDEAD",38,"ESSENCE_WITHER",32),wood.items());
        assertFalse(wood.paid());
        var gold=runs.stream().flatMap(r->r.chests().stream()).filter(c->c.id().equals("chest-1")).findFirst().orElseThrow();
        assertTrue(gold.paid());assertEquals(1,gold.items().get("ENCHANTMENT_ULTIMATE_BANK_1"));
    }
    @Test void unsupportedRewardNeverBecomesAFreeOrGuessedItem(){
        var known=new Catalog().ids(new Settings());
        assertEquals("UNKNOWN:future_reward",TreasureData.rewardId("future_reward",known));
        assertEquals("ENCHANTMENT_ULTIMATE_JERRY_3",TreasureData.rewardId("master_jerry_3",known));
        assertEquals("GIANT_TOOTH",TreasureData.rewardId("giant_tooth_1",known));
    }
    @Test void aliasesAndQuantifiedShardsNormalizeWithoutChangingOtherLoot(){
        var known=new Catalog().ids(new Settings());
        assertEquals("GIANTS_SWORD",TreasureData.rewardId("giant_sword",known));
        assertEquals("ENCHANTMENT_ULTIMATE_ONE_FOR_ALL_1",TreasureData.rewardId("ultimate_one_for_all",known));
        assertEquals("SHARD_WITHER",TreasureData.rewardId("wither_shard",known));
        assertEquals(new TreasureData.Reward("SHARD_APEX_DRAGON",3),TreasureData.reward("SHARD:APEX_DRAGON:3",known));
        var normalized=TreasureData.normalize(Map.of("UNKNOWN:SHARD:POWER_DRAGON:2",3,"SHARD_POWER_DRAGON",1,"ESSENCE_WITHER",75),known);
        assertEquals(Map.of("SHARD_POWER_DRAGON",7,"ESSENCE_WITHER",75),normalized);
        assertEquals(normalized,TreasureData.normalize(normalized,known));
        assertTrue(TreasureData.reward("SHARD:NEW_TYPE:1",known).id().startsWith("UNKNOWN:"));
        assertTrue(TreasureData.reward("SHARD:APEX_DRAGON:-1",known).id().startsWith("UNKNOWN:"));
    }
}
