package dev.badmod.data;
import com.google.gson.*;
import dev.badmod.core.MenuParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
public final class Catalog {
    public record Item(String id,String name,String market,String floor,int color) {}
    private final Map<String,Item> items=new ConcurrentSkipListMap<>();
    private volatile Set<String> bazaarIds=Set.of();
    public Catalog() {
        try(var in=Catalog.class.getResourceAsStream("/badmod/item-catalog.json")) {
            var array=JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8)).getAsJsonArray();
            for(var row:array) {
                var o=row.getAsJsonObject();String id=o.get("id").getAsString();
                items.put(id,new Item(id,MenuParser.plain(o.get("name").getAsString()),o.get("market").getAsString(),o.get("floor").getAsString(),o.get("color").getAsInt()));
            }
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    public void discover(String id,String name,String market,int color) {
        items.putIfAbsent(id,new Item(id,MenuParser.plain(name),market,"MISC",color));
    }
    public Set<String> ids(Settings config) { Set<String> result=new HashSet<>(items.keySet());result.addAll(config.items.keySet());return Set.copyOf(result); }
    public void classifyBazaar(Set<String> ids) {
        bazaarIds=Set.copyOf(ids);
        items.replaceAll((id,item)->ids.contains(id)?new Item(id,item.name(),"BAZAAR",item.floor(),item.color()):item);
    }
    public Item get(String id,Settings config) {
        var base=items.getOrDefault(id,new Item(id,id,bazaarIds.contains(id)?"BAZAAR":"AUCTION","MISC",0xFFFFFF));
        var rule=config.items.get(id);
        if(rule==null)return base;
        return new Item(id,rule.name==null?base.name():rule.name,base.market(),rule.floor==null?base.floor():rule.floor,base.color());
    }
    public List<Item> all(Settings config) {
        Set<String> ids=new TreeSet<>(items.keySet());ids.addAll(config.items.keySet());
        return ids.stream().map(id->get(id,config)).sorted(Comparator.comparing(Item::name)).toList();
    }
    public Optional<String> resolve(String displayName,Settings config) {
        String name=MenuParser.plain(displayName);
        var matches=all(config).stream().filter(item->item.name().equals(name)).map(Item::id).toList();
        return matches.size()==1?Optional.of(matches.getFirst()):Optional.empty();
    }
}
