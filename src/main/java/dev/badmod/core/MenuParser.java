package dev.badmod.core;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Initial grammar derived from Good Mod; no unknown value is treated as zero. */
public final class MenuParser {
    public enum Kind { MAIN_CROESUS, RUN_CHESTS, SINGLE_CHEST, UNKNOWN }
    public enum ChestState { AVAILABLE, OPENED, BLOCKED, UNKNOWN }
    public enum RunState { UNOPENED, ONE_OPENED, FULLY_OPENED, UNKNOWN }
    public record Cost(BigDecimal coins, boolean requiresKey) {}
    public record Loot(String name, int quantity) {}
    private static final Pattern CHEST = Pattern.compile("(?:Wood|Wooden|Gold|Diamond|Emerald|Obsidian|Bedrock)(?: Chest)?");
    private static final Pattern CROESUS = Pattern.compile("(?:\\([1-9][0-9]*/[1-9][0-9]*\\) )?Croesus");
    private static final Pattern RUN = Pattern.compile("(?:Master )?Catacombs - Floor (?:VII|VI|IV|V|III|II|I)");
    private static final Pattern COINS = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]+)?) Coins?", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANTITY = Pattern.compile("^(.*?) [x×]([0-9][0-9,]*)$");

    public static String plain(String text) { return text.replaceAll("§[0-9A-FK-ORa-fk-or]", "").strip(); }
    public static Kind kind(String title) {
        title = plain(title);
        if (CROESUS.matcher(title).matches()) return Kind.MAIN_CROESUS;
        if (RUN.matcher(title).matches()) return Kind.RUN_CHESTS;
        if (CHEST.matcher(title).matches()) return Kind.SINGLE_CHEST;
        return Kind.UNKNOWN;
    }
    public static boolean chestName(String name) { return CHEST.matcher(plain(name)).matches(); }
    public static RunState runState(List<String> lore) {
        List<String> lines = lore.stream().map(MenuParser::plain).toList();
        if (lines.stream().noneMatch(s -> s.startsWith("Completed:"))) return RunState.UNKNOWN;
        if (lines.contains("No more chests to open!")) return RunState.FULLY_OPENED;
        if (lines.contains("No chests opened yet!")) return RunState.UNOPENED;
        if (lines.stream().anyMatch(s -> s.startsWith("Opened Chest:"))) return RunState.ONE_OPENED;
        return RunState.UNKNOWN;
    }
    public static ChestState chestState(List<String> lore) {
        var lines=lore.stream().map(MenuParser::plain).toList();
        if(lines.contains("Already opened!") || lines.contains("Chest already opened!"))return ChestState.OPENED;
        if(lines.contains("Can't open another chest!"))return ChestState.BLOCKED;
        if(lines.contains("Click to open!") && cost(lore).isPresent())return ChestState.AVAILABLE;
        return ChestState.UNKNOWN;
    }
    public static Optional<Cost> cost(List<String> lore) {
        List<String> lines = lore.stream().map(MenuParser::plain).toList();
        int index = -1;
        for (int i=0; i<lines.size(); i++) if (lines.get(i).matches("Cost:?") ) { index=i; break; }
        if (index<0) return Optional.empty();
        BigDecimal coins=null;
        boolean key=false;
        for (int i=index+1; i<lines.size(); i++) {
            String line=lines.get(i);
            if (line.isEmpty()) break;
            if (line.equals("Dungeon Chest Key")) { key=true; continue; }
            if (line.equalsIgnoreCase("FREE")) { coins=BigDecimal.ZERO; continue; }
            var match=COINS.matcher(line);
            if (match.matches()) { coins=new BigDecimal(match.group(1).replace(",", "")); continue; }
            // An unfamiliar cost line must never become a free chest.
            return Optional.empty();
        }
        if (coins==null && !key) return Optional.empty();
        return Optional.of(new Cost(coins==null ? BigDecimal.ZERO : coins, key));
    }
    public static Loot lootLine(String line) {
        String name=plain(line);
        int quantity=1;
        var match=QUANTITY.matcher(name);
        if (match.matches()) {
            name=match.group(1);
            quantity=Integer.parseInt(match.group(2).replace(",", ""));
            if (quantity<=0) throw new IllegalArgumentException("Non-positive loot quantity");
        }
        if (name.startsWith("Enchanted Book (") && name.endsWith(")"))
            name=name.substring("Enchanted Book (".length(), name.length()-1);
        return new Loot(name, quantity);
    }
    public static List<Loot> runChestLoot(List<String> lore) {
        List<String> lines=lore.stream().map(MenuParser::plain).toList();
        // Capture-verified header; an unrelated tooltip is never treated as chest loot.
        int start=lines.indexOf("Contents");
        if (start<0) return List.of();
        List<Loot> result=new ArrayList<>();
        for (int i=start+1; i<lines.size(); i++) {
            String line=lines.get(i);
            if (line.isEmpty() || line.matches("Cost:?")) break;
            result.add(lootLine(line));
        }
        return List.copyOf(result);
    }
}
