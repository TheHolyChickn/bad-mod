package dev.badmod.core;

import com.google.gson.JsonParser;
import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BookAndEssenceTest {
    @Test void suppliedInfiniteQuiverItemAndCroesusLoreResolveToTheSameProduct(){
        var data=JsonParser.parseString("""
            {"id":"ENCHANTED_BOOK","enchantments":{"infinite_quiver":6}}
            """).getAsJsonObject();
        var identity=new ItemIdentity();
        var book=identity.fromItem("Enchanted Book",1,data).orElseThrow();
        assertEquals("ENCHANTMENT_INFINITE_QUIVER_6",book.key());
        var lore=List.of("Contents","Enchanted Book (Infinite Quiver VI)",
            "Enchanted Book (Bank I)","Undead Essence x50","Wither Essence x29",
            "","Cost","FREE","","Click to open!");
        var catalog=new Catalog();var config=new Settings();Map<String,Integer> loot=new TreeMap<>();
        for(var item:MenuParser.runChestLoot(lore))
            loot.put(catalog.resolve(item.name(),config).orElseThrow(),item.quantity());
        assertEquals(Map.of(book.key(),1,"ENCHANTMENT_ULTIMATE_BANK_1",1,
            "ESSENCE_UNDEAD",50,"ESSENCE_WITHER",29),loot);
        assertEquals(0,MenuParser.cost(lore).orElseThrow().coins().signum());
    }

    @Test void booksUltsAndEssenceAreAvailableInTheirBazaarSectionsBeforePricesLoad(){
        var catalog=new Catalog();var config=new Settings();
        var rows=catalog.all(config);
        var books=rows.stream().filter(i->i.market().equals("BAZAAR")&&i.floor().equals("BOOKS")).toList();
        var ults=rows.stream().filter(i->i.market().equals("BAZAAR")&&i.floor().equals("ULTS")).toList();
        var misc=rows.stream().filter(i->i.market().equals("BAZAAR")&&i.floor().equals("MISC")).toList();
        assertTrue(books.stream().anyMatch(i->i.id().equals("ENCHANTMENT_INFINITE_QUIVER_6")));
        assertTrue(ults.stream().anyMatch(i->i.id().equals("ENCHANTMENT_ULTIMATE_BANK_1")));
        assertTrue(misc.stream().anyMatch(i->i.id().equals("ESSENCE_WITHER")));
        assertTrue(misc.stream().anyMatch(i->i.id().equals("ESSENCE_UNDEAD")));
        for(var row:rows) {
            if(row.id().startsWith("ENCHANTMENT_ULTIMATE_"))assertTrue(ults.contains(row),row.id());
            else if(row.id().startsWith("ENCHANTMENT_"))assertTrue(books.contains(row),row.id());
        }
    }

    @Test void suppliedBankBookUsesUltimateKeyIndependentOfDisplayFormatting(){
        var data=JsonParser.parseString("""
            {"id":"ENCHANTED_BOOK","enchantments":{"ultimate_bank":1}}
            """).getAsJsonObject();
        var identity=new ItemIdentity();
        var item=identity.fromItem("Enchanted Book",1,data).orElseThrow();
        assertEquals("ENCHANTMENT_ULTIMATE_BANK_1",item.key());
        assertEquals(item.key(),identity.fromLore("§fEnchanted Book (§d§lBank I§f)").orElseThrow().key());
        assertEquals("ULTS",new Catalog().get(item.key(),new Settings()).floor());
    }
}
