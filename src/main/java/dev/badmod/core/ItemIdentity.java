package dev.badmod.core;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Pricing identities, not per-instance UUIDs. Ambiguous pet/shiny variants stay unresolved. */
public final class ItemIdentity {
    public record Resolved(String key, int quantity, String source) {}
    private final Map<String,List<String>> byName=new HashMap<>();
    public ItemIdentity() {
        try (var stream=ItemIdentity.class.getResourceAsStream("/badmod/item-catalog.json")) {
            if (stream==null) throw new IllegalStateException("Missing item catalog");
            var items=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonArray();
            for (var element:items) {
                var item=element.getAsJsonObject();
                byName.computeIfAbsent(MenuParser.plain(item.get("name").getAsString()),key->new ArrayList<>())
                    .add(item.get("id").getAsString());
            }
        } catch(IOException e) { throw new UncheckedIOException(e); }
    }
    public Optional<Resolved> fromLore(String line) {
        var loot=MenuParser.lootLine(line);
        var keys=byName.get(loot.name());
        if (keys==null || keys.size()!=1) return Optional.empty();
        return Optional.of(new Resolved(keys.getFirst(),loot.quantity(),"catalog"));
    }
    public Optional<Resolved> fromItem(String name,int count,JsonObject customData) {
        if (count<=0) return Optional.empty();
        if (customData!=null && customData.has("id")) {
            String id=customData.get("id").getAsString();
            if(id.equals("PET")) {
                try {
                    var pet=JsonParser.parseString(customData.get("petInfo").getAsString()).getAsJsonObject();
                    if(pet.has("exp")&&pet.get("exp").getAsDouble()>0)return Optional.empty();
                    return Optional.of(new Resolved("PET_"+pet.get("type").getAsString()+"_"+pet.get("tier").getAsString(),count,"custom_data"));
                }catch(RuntimeException e){return Optional.empty();}
            }
            boolean shiny=false;
            if(customData.has("is_shiny")) {
                var flag=customData.get("is_shiny");
                shiny=flag.isJsonPrimitive()&&(flag.getAsJsonPrimitive().isBoolean()?flag.getAsBoolean():flag.getAsString().equals("1"));
            }
            if(shiny || MenuParser.plain(name).startsWith("Shiny "))id="SHINY_"+id;
            if (id.equals("ENCHANTED_BOOK")) {
                if (!customData.has("enchantments") || !customData.get("enchantments").isJsonObject()) return Optional.empty();
                var enchants=customData.getAsJsonObject("enchantments");
                if (enchants.size()!=1) return Optional.empty();
                var enchant=enchants.entrySet().iterator().next();
                int level;
                try { level=enchant.getValue().getAsBigDecimal().intValueExact(); }
                catch(RuntimeException e) { return Optional.empty(); }
                if (level<=0) return Optional.empty();
                return Optional.of(new Resolved("ENCHANTMENT_"+enchant.getKey().toUpperCase(Locale.ROOT)+"_"+level,count,"custom_data"));
            }
            if (!id.isBlank()) return Optional.of(new Resolved(id,count,"custom_data"));
        }
        // Essence uses a display quantity but stack size 1. Do not multiply twice.
        var resolved=fromLore(name);
        return resolved.map(r -> new Resolved(r.key(),r.quantity()==1 ? count : r.quantity(),r.source()));
    }
}
