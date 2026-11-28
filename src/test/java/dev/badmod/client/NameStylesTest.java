package dev.badmod.client;

import dev.badmod.data.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class NameStylesTest {
    @Test void itemColorsSurvivePricingOverridesAndMarketClassification(){
        var catalog=new Catalog();var settings=new Settings();
        var rule=new Settings.ItemRule();rule.customPrice=1.0;rule.name="My tooth";rule.distinguished=true;
        settings.items.put("GIANT_TOOTH",rule);catalog.classifyBazaar(Set.of("GIANT_TOOTH"));
        var item=NameStyles.item(catalog.get("GIANT_TOOTH",settings));
        assertEquals("My tooth",item.getString());assertEquals(0xAA00AA,item.getStyle().getColor().getValue());
        assertEquals(0x5555FF,NameStyles.item(catalog.get("ENCHANTMENT_INFINITE_QUIVER_6",settings)).getStyle().getColor().getValue());
        var bank=NameStyles.item(catalog.get("ENCHANTMENT_ULTIMATE_BANK_1",settings));
        assertEquals(0xFF55FF,bank.getStyle().getColor().getValue());assertTrue(bank.getStyle().isBold());
        assertEquals(catalog.get("NECRON_HANDLE",settings).color(),catalog.get("SHINY_NECRON_HANDLE",settings).color());
        assertTrue(catalog.all(settings).stream().allMatch(i->i.color()>0&&i.color()<=0xFFFFFF));
    }
    @Test void historicalChestLabelsMatchCapturedChestColors(){
        var colors=Map.of("Wood",0xFFFFFF,"Gold",0xFFAA00,"Diamond",0x55FFFF,
            "Emerald",0x00AA00,"Obsidian",0xAA00AA,"Bedrock",0x555555);
        colors.forEach((name,color)->{
            assertEquals(color.intValue(),NameStyles.chest(name).getStyle().getColor().getValue());
            assertEquals(color.intValue(),NameStyles.chest(name+" Chest").getStyle().getColor().getValue());
        });
    }
}
