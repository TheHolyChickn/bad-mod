package dev.badmod.client;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class ValuationTest {
    private Prices prices(){var p=new Prices(new Catalog());p.bazaar=Map.of(
        "ESSENCE_WITHER",new Prices.Quote(1000,1200,Double.NaN,System.currentTimeMillis()),
        "DUNGEON_CHEST_KEY",new Prices.Quote(200000,250000,Double.NaN,System.currentTimeMillis()));return p;}
    @Test void modesAndOverridesStayGrossUntilTaxed(){
        var c=new Settings();var v=new Valuation(new Catalog(),prices());
        assertEquals(988.75,v.sale("ESSENCE_WITHER",1,c).orElseThrow().net());
        var rule=new Settings.ItemRule();rule.mode=Settings.Mode.SELL_OFFER;c.items.put("ESSENCE_WITHER",rule);
        assertEquals(1186.5,v.sale("ESSENCE_WITHER",1,c).orElseThrow().net());
        rule.mode=Settings.Mode.INSTA_SELL;
        assertEquals(988.75,v.sale("ESSENCE_WITHER",1,c).orElseThrow().net());
        rule.customPrice=2000.0;assertEquals(1977.5,v.sale("ESSENCE_WITHER",1,c).orElseThrow().net());
    }
    @Test void keyUsesSelectedSellModeAndSubtractsOnce(){
        var c=new Settings();var v=new Valuation(new Catalog(),prices());
        var result=v.chest(Map.of("ESSENCE_WITHER",300),10000,true,c);
        assertEquals(197750,result.keyCost());assertEquals(88875,result.profit());
        var key=new Settings.ItemRule();key.mode=Settings.Mode.SELL_OFFER;c.items.put("DUNGEON_CHEST_KEY",key);
        result=v.chest(Map.of("ESSENCE_WITHER",300),10000,true,c);
        assertEquals(247187.5,result.keyCost());assertEquals(39437.5,result.profit());
        var essence=new Settings.ItemRule();essence.mode=Settings.Mode.SELL_OFFER;c.items.put("ESSENCE_WITHER",essence);
        result=v.chest(Map.of("ESSENCE_WITHER",300),10000,true,c);
        assertEquals(247187.5,result.keyCost());assertEquals(98762.5,result.profit());
    }
    @Test void missingAndStaleNeverBecomeZero(){
        var c=new Settings();var p=prices();var v=new Valuation(new Catalog(),p);
        assertNull(v.chest(Map.of("UNKNOWN",1),100,false,c).profit());
        p.bazaar=Map.of("ESSENCE_WITHER",new Prices.Quote(1,2,Double.NaN,1));
        assertNull(v.chest(Map.of("ESSENCE_WITHER",1),100,false,c).profit());
    }
    @Test void keyFailureDoesNotInvalidateFirstChest(){
        var c=new Settings();var p=prices();p.bazaar=Map.of("ESSENCE_WITHER",p.bazaar.get("ESSENCE_WITHER"));
        var v=new Valuation(new Catalog(),p);assertTrue(v.chest(Map.of("ESSENCE_WITHER",1),0,false,c).complete());
        assertFalse(v.chest(Map.of("ESSENCE_WITHER",1),0,true,c).complete());
    }
    @Test void bazaarOrderBookSidesAreExplicit(){
        var json=com.google.gson.JsonParser.parseString("{\"sell_summary\":[{\"pricePerUnit\":100}],\"buy_summary\":[{\"pricePerUnit\":120}]}").getAsJsonObject();
        assertEquals(100,Prices.top(json,"sell_summary"));assertEquals(120,Prices.top(json,"buy_summary"));
    }
    @Test void emptyBuyOrdersValueLootAtZeroWithoutBlockingChestProfit(){
        var json=com.google.gson.JsonParser.parseString("{\"sell_summary\":[],\"buy_summary\":[{\"pricePerUnit\":120}]}").getAsJsonObject();
        var p=prices();var quotes=new HashMap<>(p.bazaar);
        quotes.put("ENCHANTMENT_ULTIMATE_BANK_1",new Prices.Quote(Prices.top(json,"sell_summary"),Prices.top(json,"buy_summary"),Double.NaN,System.currentTimeMillis()));
        p.bazaar=Map.copyOf(quotes);var c=new Settings();var v=new Valuation(new Catalog(),p);
        assertEquals(0,v.sale("ENCHANTMENT_ULTIMATE_BANK_1",1,c).orElseThrow().net());
        var result=v.chest(Map.of("ENCHANTMENT_ULTIMATE_BANK_1",1,"ESSENCE_WITHER",1),100,false,c);
        assertTrue(result.complete());assertEquals(888.75,result.profit());
        var mode=new Settings.ItemRule();mode.mode=Settings.Mode.SELL_OFFER;c.items.put("ENCHANTMENT_ULTIMATE_BANK_1",mode);
        assertEquals(118.65,v.sale("ENCHANTMENT_ULTIMATE_BANK_1",1,c).orElseThrow().net(),0.0001);
        var rule=new Settings.ItemRule();rule.customPrice=1000.0;c.items.put("ENCHANTMENT_ULTIMATE_BANK_1",rule);
        assertEquals(988.75,v.sale("ENCHANTMENT_ULTIMATE_BANK_1",1,c).orElseThrow().net());
    }
    @Test void absentOrderBooksAreUnknownAndEmptySellOffersDoNotBecomeZero(){
        var json=com.google.gson.JsonParser.parseString("{\"buy_summary\":[]}").getAsJsonObject();
        assertTrue(Double.isNaN(Prices.top(json,"sell_summary")));
        assertTrue(Double.isNaN(Prices.top(json,"buy_summary")));
    }
    @Test void removedGlobalModeIsIgnoredAndPerItemChoiceIsPreserved(){
        var c=JsonFiles.GSON.fromJson("""
            {"bazaarMode":"SELL_OFFER","items":{"DUNGEON_CHEST_KEY":{"mode":"SELL_OFFER"}}}
            """,Settings.class);
        c.validate();var v=new Valuation(new Catalog(),prices());
        assertEquals(988.75,v.sale("ESSENCE_WITHER",1,c).orElseThrow().net());
        assertEquals(247187.5,v.sale("DUNGEON_CHEST_KEY",1,c).orElseThrow().net());
        assertFalse(JsonFiles.GSON.toJson(c).contains("bazaarMode"));
    }

}
