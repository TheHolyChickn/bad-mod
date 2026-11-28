package dev.badmod.client;
import dev.badmod.core.*;
import dev.badmod.data.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import com.mojang.serialization.JsonOps;
import com.google.gson.*;
import java.util.*;

public record ChestView(String name,String floor,int slot,int x,int y,Map<String,Integer> items,
                        Double coins,boolean key,MenuParser.ChestState state,List<Integer> distinguishedSlots,boolean distinguished) {
    public static List<ChestView> read(AbstractContainerScreen<?> screen,Catalog catalog,Settings settings) {
        var kind=MenuParser.kind(screen.getTitle().getString());List<ChestView> result=new ArrayList<>();
        if(kind!=MenuParser.Kind.RUN_CHESTS && kind!=MenuParser.Kind.SINGLE_CHEST)return result;
        for(var slot:screen.getMenu().slots) {
            var stack=slot.getItem();if(stack.isEmpty())continue;String name=stack.getHoverName().getString();
            boolean single=kind==MenuParser.Kind.SINGLE_CHEST;
            if(single?!name.equals("Open Reward Chest"):!MenuParser.chestName(name))continue;
            var lore=MenuSnapshot.lore(stack);var state=MenuParser.chestState(lore);var cost=MenuParser.cost(lore);
            Map<String,Integer> loot=new TreeMap<>();List<Integer> distinguishedSlots=new ArrayList<>();
            for(var item:MenuParser.runChestLoot(lore)) {
                String key=catalog.resolve(item.name(),settings).orElse("UNKNOWN:"+item.name());
                if(key.startsWith("UNKNOWN:")&&item.name().contains("Spirit")) {
                    var styled=stack.get(DataComponents.LORE);
                    if(styled!=null)for(var line:styled.lines()) {
                        if(!line.getString().contains("Spirit"))continue;
                        var rarity=line.<String>visit((style,text)->{
                            if(!text.contains("Spirit")||style.getColor()==null)return Optional.empty();
                            int rgb=style.getColor().getValue();
                            return rgb==0xFFAA00?Optional.of("LEGENDARY"):rgb==0xAA00AA?Optional.of("EPIC"):Optional.empty();
                        },net.minecraft.network.chat.Style.EMPTY);
                        if(rarity.isPresent()){key="PET_SPIRIT_"+rarity.get();break;}
                    }
                }
                loot.merge(key,item.quantity(),Integer::sum);
            }
            String floor=single?"Unknown floor":screen.getTitle().getString();
            if(single) {
                ItemIdentity ids=new ItemIdentity();Map<String,Integer> actual=new TreeMap<>();
                for(var reward:screen.getMenu().slots) {
                    if(reward.index>=9&&reward.index<=17&&!reward.getItem().isEmpty()) {
                        var item=reward.getItem();String display=item.getHoverName().getString();
                        if(display.isBlank())continue;
                        JsonObject data=null;var custom=item.get(DataComponents.CUSTOM_DATA);
                        if(custom!=null) {
                            var json=net.minecraft.world.item.component.CustomData.CODEC.encodeStart(JsonOps.INSTANCE,custom).result();
                            if(json.isPresent()&&json.get().isJsonObject())data=json.get().getAsJsonObject();
                        }
                        var id=ids.fromItem(display,item.getCount(),data);
                        String key;int count;
                        if(id.isPresent()){key=id.get().key();count=id.get().quantity();}
                        else {var parsed=MenuParser.lootLine(display);key=catalog.resolve(parsed.name(),settings).orElse("UNKNOWN:"+parsed.name());count=parsed.quantity()==1?item.getCount():parsed.quantity();}
                        if(!key.startsWith("UNKNOWN:")&&!key.startsWith("ENCHANTMENT_"))
                            catalog.discover(key,MenuParser.lootLine(display).name(),BadMod.prices.bazaar.containsKey(key)?"BAZAAR":"AUCTION",NameStyles.color(item.getHoverName()));
                        actual.merge(key,count,Integer::sum);
                        if(distinguished(key,settings))distinguishedSlots.add(reward.index);
                    }
                    if(reward.getItem().getHoverName().getString().equals("Go Back"))for(String line:MenuSnapshot.lore(reward.getItem()))
                        if(line.startsWith("To ")&&line.contains("Catacombs"))floor=line.substring(3);
                }
                if(!actual.isEmpty())loot=actual;
            }
            if(loot.isEmpty())continue;
            boolean special=loot.keySet().stream().anyMatch(key->distinguished(key,settings));
            result.add(new ChestView(single?screen.getTitle().getString():name,floor,slot.index,slot.x,slot.y,Map.copyOf(loot),cost.map(c->c.coins().doubleValue()).orElse(null),cost.map(MenuParser.Cost::requiresKey).orElse(false),state,List.copyOf(distinguishedSlots),special));
        }
        return result;
    }
    private static boolean distinguished(String key,Settings settings){var rule=settings.items.get(key);return rule!=null&&rule.distinguished;}
}
