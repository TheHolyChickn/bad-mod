package dev.badmod.core;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CapturedMenusTest {
    private JsonArray captures() {
        return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/captures/first-session.json")),StandardCharsets.UTF_8)).getAsJsonArray();
    }
    private List<String> lore(JsonObject slot) {
        return slot.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList();
    }
    @Test void recognizesAllSeventeenCapturedScreens() {
        var captures=captures();assertEquals(17,captures.size());
        for(var element:captures) {
            var menu=element.getAsJsonObject();
            assertNotEquals(MenuParser.Kind.UNKNOWN,MenuParser.kind(menu.get("title").getAsString()),menu.get("capture").getAsString());
        }
    }
    @Test void everyCapturedRunChestHasKnownCostAndResolvableLoot() {
        ItemIdentity resolver=new ItemIdentity();int chests=0;
        for(var element:captures()) {
            var menu=element.getAsJsonObject();
            if(MenuParser.kind(menu.get("title").getAsString())!=MenuParser.Kind.RUN_CHESTS)continue;
            for(var slotElement:menu.getAsJsonArray("slots")) {
                var slot=slotElement.getAsJsonObject();
                if(!MenuParser.chestName(slot.get("name").getAsString()))continue;
                chests++;
                assertTrue(MenuParser.cost(lore(slot)).isPresent());
                var loot=MenuParser.runChestLoot(lore(slot));assertFalse(loot.isEmpty());
                for(var item:loot)assertTrue(resolver.fromLore(item.name()+" x"+item.quantity()).isPresent(),item.name());
            }
        }
        assertTrue(chests>20);
    }
    @Test void singleChestItemsAgreeWithPurchaseButtonContents() {
        ItemIdentity resolver=new ItemIdentity();int menus=0;
        for(var element:captures()) {
            var menu=element.getAsJsonObject();
            if(MenuParser.kind(menu.get("title").getAsString())!=MenuParser.Kind.SINGLE_CHEST)continue;
            menus++;
            Map<String,Integer> items=new TreeMap<>(),summary=new TreeMap<>();
            for(var slotElement:menu.getAsJsonArray("slots")) {
                var slot=slotElement.getAsJsonObject();int index=slot.get("slot").getAsInt();
                if(index>=9 && index<=17 && !slot.get("name").getAsString().isBlank()) {
                    var resolved=resolver.fromItem(slot.get("name").getAsString(),slot.get("count").getAsInt(),slot.getAsJsonObject("customData")).orElseThrow();
                    items.merge(resolved.key(),resolved.quantity(),Integer::sum);
                }
                if(slot.get("name").getAsString().equals("Open Reward Chest")) {
                    assertTrue(MenuParser.cost(lore(slot)).isPresent());
                    for(var loot:MenuParser.runChestLoot(lore(slot))) {
                        var resolved=resolver.fromLore(loot.name()+" x"+loot.quantity()).orElseThrow();
                        summary.merge(resolved.key(),resolved.quantity(),Integer::sum);
                    }
                }
            }
            assertFalse(items.isEmpty());assertEquals(summary,items,menu.get("capture").getAsString());
        }
        assertEquals(5,menus);
    }
    @Test void capturedBedrockCostAndEssenceAreExact() {
        var menu=captures().asList().stream().map(JsonElement::getAsJsonObject)
            .filter(m->m.get("title").getAsString().equals("Bedrock")).findFirst().orElseThrow();
        var purchase=menu.getAsJsonArray("slots").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->s.get("slot").getAsInt()==31).findFirst().orElseThrow();
        assertEquals(new BigDecimal("4000000"),MenuParser.cost(lore(purchase)).orElseThrow().coins());
        assertTrue(MenuParser.runChestLoot(lore(purchase)).contains(new MenuParser.Loot("Wither Essence",95)));
        assertTrue(MenuParser.runChestLoot(lore(purchase)).contains(new MenuParser.Loot("Undead Essence",136)));
    }
    @Test void rejectsNonLootTooltipsAndAmbiguousBooks() {
        assertTrue(MenuParser.runChestLoot(List.of("Not contents","Random item","")).isEmpty());
        var resolver=new ItemIdentity();
        assertTrue(resolver.fromItem("Enchanted Book",1,JsonParser.parseString("{\"id\":\"ENCHANTED_BOOK\"}").getAsJsonObject()).isEmpty());
        assertTrue(resolver.fromItem("Spirit",1,JsonParser.parseString("{\"id\":\"PET\"}").getAsJsonObject()).isEmpty());
    }
}
