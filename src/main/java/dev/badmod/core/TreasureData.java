package dev.badmod.core;

import com.google.gson.*;
import dev.badmod.data.*;
import java.util.*;

/** Reads only the authenticated profile's dungeon treasure section. */
public final class TreasureData {
    public record Chest(String id,String type,Map<String,Integer> items,boolean paid,int rerolls) {
        public String name(){return type.isBlank()?"Chest":Character.toUpperCase(type.charAt(0))+type.substring(1);}
    }
    public record Run(String id,long completed,String dungeon,int floor,List<Chest> chests,Set<String> participants) {
        public Run(String id,long completed,String dungeon,int floor,List<Chest> chests){this(id,completed,dungeon,floor,chests,Set.of());}
        public Set<String> players(){return participants==null?Set.of():participants;}
        public String label(){return (dungeon.equals("master_catacombs")?"M":"F")+floor;}
        public String menuTitle(){return (dungeon.equals("master_catacombs")?"Master ":"")+"Catacombs - Floor "+List.of("","I","II","III","IV","V","VI","VII").get(floor);}
    }
    private static final Map<String,String> ALIASES=Map.of(
        "giant_tooth_1","GIANT_TOOTH","necromancer_leggings","NECROMANCER_LORD_LEGGINGS",
        "necromancer_helmet","NECROMANCER_LORD_HELMET","necromancer_chestplate","NECROMANCER_LORD_CHESTPLATE",
        "necromancer_boots","NECROMANCER_LORD_BOOTS","giant_sword","GIANTS_SWORD",
        "ultimate_one_for_all","ENCHANTMENT_ULTIMATE_ONE_FOR_ALL_1","wither_shard","SHARD_WITHER");
    public record Reward(String id,int count) {}
    public static Reward reward(String token,Set<String> known) {
        if(token.startsWith("SHARD:")) {
            var parts=token.split(":");
            if(parts.length==3)try {
                int count=Integer.parseInt(parts[2]);String id="SHARD_"+parts[1];
                if(count>0&&known.contains(id))return new Reward(id,count);
            }catch(NumberFormatException ignored){}
            return new Reward("UNKNOWN:"+token,1);
        }
        return new Reward(rewardId(token,known),1);
    }
    /** Upgrade old cache identities without spending an authenticated request. */
    public static Map<String,Integer> normalize(Map<String,Integer> items,Set<String> known) {
        Map<String,Integer> result=new TreeMap<>();
        for(var item:items.entrySet()) {
            var reward=item.getKey().startsWith("UNKNOWN:")?reward(item.getKey().substring(8),known):new Reward(item.getKey(),1);
            result.merge(reward.id(),Math.multiplyExact(item.getValue(),reward.count()),Math::addExact);
        }
        return Map.copyOf(result);
    }
    public static List<Run> normalize(List<Run> runs,Set<String> known) {
        return runs.stream().map(r->new Run(r.id(),r.completed(),r.dungeon(),r.floor(),
            r.chests().stream().map(c->new Chest(c.id(),c.type(),normalize(c.items(),known),c.paid(),c.rerolls())).toList(),r.players())).toList();
    }
    public static List<Run> parse(JsonObject treasures,Set<String> known) {
        Map<String,List<Chest>> chests=new HashMap<>();
        if(treasures.has("chests"))for(var value:treasures.getAsJsonArray("chests")) {
            var c=value.getAsJsonObject();if(!str(c,"type").equals("DUNGEON"))continue;
            Map<String,Integer> items=new TreeMap<>();
            var rewards=c.getAsJsonObject("rewards").getAsJsonArray("rewards");
            for(var raw:rewards) {
                String token=raw.getAsString();String id;int count=1;
                if(token.startsWith("ESSENCE:")) {
                    var parts=token.split(":");
                    if(parts.length!=3)throw new IllegalArgumentException("Invalid essence reward");
                    id="ESSENCE_"+parts[1];count=Integer.parseInt(parts[2]);
                    if(count<=0)throw new IllegalArgumentException("Invalid essence quantity");
                } else {var reward=reward(token,known);id=reward.id();count=reward.count();}
                items.merge(id,count,Integer::sum);
            }
            var chest=new Chest(str(c,"chest_id"),str(c,"treasure_type"),Map.copyOf(items),c.has("paid")&&c.get("paid").getAsBoolean(),c.has("rerolls")?c.get("rerolls").getAsInt():0);
            chests.computeIfAbsent(str(c,"run_id"),id->new ArrayList<>()).add(chest);
        }
        List<Run> runs=new ArrayList<>();
        if(treasures.has("runs"))for(var value:treasures.getAsJsonArray("runs")) {
            var r=value.getAsJsonObject();String dungeon=str(r,"dungeon_type");
            if(!str(r,"type").equals("DUNGEON")||!Set.of("catacombs","master_catacombs").contains(dungeon))continue;
            int floor=r.get("dungeon_tier").getAsInt();if(floor<1||floor>7)continue;
            String id=str(r,"run_id");
            var loot=chests.getOrDefault(id,List.of()).stream().sorted(Comparator.comparingInt(c->List.of("wood","gold","diamond","emerald","obsidian","bedrock").indexOf(c.type()))).toList();
            Set<String> players=new HashSet<>();
            if(r.has("participants"))for(var participant:r.getAsJsonArray("participants")){
                String display=MenuParser.plain(str(participant.getAsJsonObject(),"display_name"));
                if(display.contains(":"))players.add(display.substring(0,display.indexOf(':')).strip().toLowerCase(Locale.ROOT));
            }
            runs.add(new Run(id,r.get("completion_ts").getAsLong(),dungeon,floor,loot,Set.copyOf(players)));
        }
        return runs.stream().sorted(Comparator.comparingLong(Run::completed).reversed()).toList();
    }
    public static String rewardId(String token,Set<String> known) {
        if(ALIASES.containsKey(token))return ALIASES.get(token);
        String upper=token.toUpperCase(Locale.ROOT);
        // The API calls Ultimate Jerry "master_jerry".
        if(upper.startsWith("MASTER_JERRY_"))upper="JERRY_"+upper.substring("MASTER_JERRY_".length());
        for(String candidate:List.of(upper,"ENCHANTMENT_"+upper,"ENCHANTMENT_ULTIMATE_"+upper))if(known.contains(candidate))return candidate;
        return "UNKNOWN:"+token;
    }
    private static String str(JsonObject object,String key){return object.has(key)?object.get(key).getAsString():"";}
}
