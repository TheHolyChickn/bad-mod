package dev.badmod.core;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class MenuParserTest {
    @Test void recognizesOnlyIntendedMenus() {
        assertEquals(MenuParser.Kind.MAIN_CROESUS,MenuParser.kind("§aCroesus"));
        assertEquals(MenuParser.Kind.RUN_CHESTS,MenuParser.kind("Master Catacombs - Floor VII"));
        assertEquals(MenuParser.Kind.SINGLE_CHEST,MenuParser.kind("Bedrock Chest"));
        assertEquals(MenuParser.Kind.UNKNOWN,MenuParser.kind("Large Chest"));
        assertEquals(MenuParser.Kind.UNKNOWN,MenuParser.kind("Catacombs - Floor VIII"));
    }
    @Test void readsRunStatesWithoutAssumingLineOffsets() {
        assertEquals(MenuParser.RunState.UNOPENED,MenuParser.runState(List.of("Completed: 1 hour ago","","No chests opened yet!")));
        assertEquals(MenuParser.RunState.ONE_OPENED,MenuParser.runState(List.of("Completed: today","Opened Chest: Bedrock")));
        assertEquals(MenuParser.RunState.FULLY_OPENED,MenuParser.runState(List.of("Completed: today","No more chests to open!","Opened Chest: Bedrock")));
        assertEquals(MenuParser.RunState.UNKNOWN,MenuParser.runState(List.of("No chests opened yet!")));
    }
    @Test void recognizesPaginatedCroesusTitlesWithoutAcceptingUnrelatedMenus() {
        for(String title:List.of("(1/2) Croesus","(2/2) Croesus","§8(2/2) §aCroesus","(10/12) Croesus"))
            assertEquals(MenuParser.Kind.MAIN_CROESUS,MenuParser.kind(title),title);
        for(String title:List.of("(1/2) Storage","(1/2) Croesus settings","(0/2) Croesus","(1/0) Croesus","Croesus rewards"))
            assertEquals(MenuParser.Kind.UNKNOWN,MenuParser.kind(title),title);
    }
    @Test void parsesCoinCostAndKeySeparately() {
        var cost=MenuParser.cost(List.of("§7Cost","§61,000,000 Coins","§9Dungeon Chest Key","","Click to open!")).orElseThrow();
        assertEquals(new BigDecimal("1000000"),cost.coins());assertTrue(cost.requiresKey());
    }
    @Test void supportsFreeAndKeyOnlyChests() {
        assertEquals(BigDecimal.ZERO,MenuParser.cost(List.of("Cost","FREE","")).orElseThrow().coins());
        var cost=MenuParser.cost(List.of("Cost","Dungeon Chest Key","")).orElseThrow();
        assertEquals(BigDecimal.ZERO,cost.coins());assertTrue(cost.requiresKey());
    }
    @Test void unknownCostIsNeverFreeOrPurchased() {
        assertTrue(MenuParser.cost(List.of("Cost","??? Coins","")).isEmpty());
        assertTrue(MenuParser.cost(List.of("Cost","1,000 Coins","Unknown Fee","")).isEmpty());
        assertTrue(MenuParser.cost(List.of("Already opened!")).isEmpty());
        assertTrue(MenuParser.cost(List.of("Cost")).isEmpty());
    }
    @Test void parsesEssenceAndEnchantmentQuantities() {
        assertEquals(new MenuParser.Loot("Wither Essence",125),MenuParser.lootLine("§dWither Essence §8x125"));
        assertEquals(new MenuParser.Loot("Legion I",1),MenuParser.lootLine("Enchanted Book (Legion I)"));
        assertEquals(new MenuParser.Loot("Thorn Shard",2),MenuParser.lootLine("Thorn Shard x2"));
    }
    @Test void stopsLootBeforeCosts() {
        assertEquals(List.of(new MenuParser.Loot("Wither Essence",125),new MenuParser.Loot("Legion I",1)),
            MenuParser.runChestLoot(List.of("Contents","Wither Essence x125","Enchanted Book (Legion I)","","Cost","500,000 Coins")));
    }
}
