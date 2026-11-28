package dev.badmod.core;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class PurchaseCaptureTest {
    private JsonObject fixture() {
        return JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(getClass().getResourceAsStream("/captures/purchase-session.json")),StandardCharsets.UTF_8)).getAsJsonObject();
    }
    private JsonObject menu(int index) { return fixture().getAsJsonArray("menus").get(index-1).getAsJsonObject(); }
    private JsonObject slot(int menu,int slot) {
        return menu(menu).getAsJsonArray("slots").asList().stream().map(JsonElement::getAsJsonObject)
            .filter(s->s.get("slot").getAsInt()==slot).findFirst().orElseThrow();
    }
    private List<String> lore(JsonObject slot) {
        return slot.getAsJsonArray("lore").asList().stream().map(JsonElement::getAsString).toList();
    }
    private PurchaseMatcher.Intent intent(int index) {
        var menu=menu(index);var lore=lore(slot(index,31));
        assertEquals(MenuParser.ChestState.AVAILABLE,MenuParser.chestState(lore));
        Map<String,Integer> items=new TreeMap<>();var ids=new ItemIdentity();
        for(var loot:MenuParser.runChestLoot(lore)) {
            var identity=ids.fromLore(loot.name()+" x"+loot.quantity()).orElseThrow();
            items.merge(identity.key(),identity.quantity(),Integer::sum);
        }
        var cost=MenuParser.cost(lore).orElseThrow();
        return new PurchaseMatcher.Intent("test-"+index,menu.get("title").getAsString(),"Master Catacombs - Floor VI",items,cost.coins(),cost.requiresKey(),Instant.parse(menu.get("at").getAsString()));
    }
    @Test void actualRewardHeadersConfirmTheThreeUserReportedPurchases() {
        int[] previews={3,9,12};String[] chests={"Emerald","Wood","Gold"};
        BigDecimal[] costs={new BigDecimal("500000"),BigDecimal.ZERO,new BigDecimal("100000")};
        var matcher=new PurchaseMatcher();var messages=fixture().getAsJsonArray("messages");
        for(int i=0;i<previews.length;i++) {
            // The diagnostic did not log clicks. Arm the click the user reported,
            // then test against the actual captured server response and contents.
            matcher.arm(intent(previews[i]));
            var message=messages.get(i*3).getAsJsonObject();var at=Instant.parse(message.get("at").getAsString());
            var result=matcher.onServerMessage(message.get("message").getAsString(),at).orElseThrow();
            assertEquals(chests[i],result.intent().chest());
            assertEquals(costs[i],result.intent().coins());
            assertEquals(i==2,result.intent().requiresKey());
            assertTrue(matcher.onServerMessage(message.get("message").getAsString(),at).isEmpty());
        }
    }
    @Test void doesNotCountPreviewOrUnrelatedMessagesOrExpiredIntent() {
        var matcher=new PurchaseMatcher();var pending=intent(3);
        assertTrue(matcher.onServerMessage("EMERALD CHEST REWARDS",pending.clickedAt()).isEmpty());
        matcher.arm(pending);
        assertTrue(matcher.onServerMessage("Player: EMERALD CHEST REWARDS",pending.clickedAt()).isEmpty());
        assertTrue(matcher.onServerMessage("GOLD CHEST REWARDS",pending.clickedAt()).isEmpty());
        assertTrue(matcher.onServerMessage("EMERALD CHEST REWARDS",pending.clickedAt().plusSeconds(16)).isEmpty());
    }
    @Test void allThreeMainRunStatesArePresentInLiveData() {
        assertEquals(MenuParser.RunState.UNOPENED,MenuParser.runState(lore(slot(1,10))));
        assertEquals(MenuParser.RunState.ONE_OPENED,MenuParser.runState(lore(slot(10,10))));
        assertEquals(MenuParser.RunState.FULLY_OPENED,MenuParser.runState(lore(slot(13,10))));
    }
    @Test void openedAndBlockedChestsAreNotPurchaseCandidates() {
        assertEquals(MenuParser.ChestState.OPENED,MenuParser.chestState(lore(slot(14,11))));
        assertEquals(MenuParser.ChestState.OPENED,MenuParser.chestState(lore(slot(16,31))));
        assertEquals(MenuParser.ChestState.BLOCKED,MenuParser.chestState(lore(slot(14,15))));
        // A numeric coin cost is still shown on the blocked third chest.
        assertTrue(MenuParser.cost(lore(slot(14,15))).isPresent());
    }
    @Test void keyOnlyAndCoinPlusKeyCostsAreNotDoubleCharged() {
        var wood=MenuParser.cost(lore(slot(6,31))).orElseThrow();
        assertEquals(BigDecimal.ZERO,wood.coins());assertTrue(wood.requiresKey());
        var gold=MenuParser.cost(lore(slot(12,31))).orElseThrow();
        assertEquals(new BigDecimal("100000"),gold.coins());assertTrue(gold.requiresKey());
        assertEquals(49,intent(12).items().get("ESSENCE_UNDEAD"));
        assertEquals(42,intent(12).items().get("ESSENCE_WITHER"));
    }
    @Test void ignoresModifierAvailabilityOnFullyOpenedRun() {
        assertEquals(MenuParser.RunState.FULLY_OPENED,MenuParser.runState(List.of("Completed: 10 mins ago","No more chests to open!","Available Modifiers:","Dungeon Chest Key")));
    }
}
