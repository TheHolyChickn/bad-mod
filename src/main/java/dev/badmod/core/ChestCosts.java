package dev.badmod.core;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Offline floor/chest-specific costs. Actual GUI observations always take priority. */
public final class ChestCosts {
    private record Table(long base, Map<String,Long> added) {}
    private static final Map<String,Map<String,Table>> TABLES=load();
    private static Map<String,Map<String,Table>> load() {
        try(var in=ChestCosts.class.getResourceAsStream("/badmod/chest-costs.json")) {
            var floors=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("floors");
            Map<String,Map<String,Table>> result=new HashMap<>();
            for(var floor:floors.entrySet()) {
                Map<String,Table> chests=new HashMap<>();
                for(var entry:floor.getValue().getAsJsonObject().getAsJsonObject("chests").entrySet()) {
                    var value=entry.getValue().getAsJsonObject();Map<String,Long> added=new HashMap<>();
                    for(var item:value.getAsJsonObject("added").entrySet())added.put(item.getKey(),item.getValue().getAsLong());
                    chests.put(entry.getKey(),new Table(value.get("base").getAsLong(),Map.copyOf(added)));
                }
                result.put(floor.getKey(),Map.copyOf(chests));
            }
            return Map.copyOf(result);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static OptionalLong calculate(TreasureData.Run run,TreasureData.Chest chest) {
        return calculate(run.dungeon(),run.floor(),chest.type(),chest.items());
    }
    public static OptionalLong calculate(String dungeon,int floor,String type,Map<String,Integer> items) {
        if(!Set.of("catacombs","master_catacombs").contains(dungeon)||items.isEmpty())return OptionalLong.empty();
        var tables=TABLES.get((dungeon.equals("master_catacombs")?"M":"F")+floor);
        if(tables==null)return OptionalLong.empty();
        var table=tables.get(type);
        if(table==null)return OptionalLong.empty();
        long coins=table.base();
        try {
            for(var item:items.entrySet()) {
                // Shiny changes sale value, not the reward's chest surcharge.
                String id=item.getKey().startsWith("SHINY_")?item.getKey().substring(6):item.getKey();
                Long added=table.added().get(id);
                if(added==null||item.getValue()<=0)return OptionalLong.empty();
                coins=Math.addExact(coins,Math.multiplyExact(added,item.getValue().longValue()));
            }
        }catch(ArithmeticException e){return OptionalLong.empty();}
        return OptionalLong.of(coins);
    }
}
