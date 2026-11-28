package dev.badmod.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** A click arms an immutable snapshot; only matching server rewards confirm it. */
public final class PurchaseMatcher {
    public record Intent(String id, String chest, String floor, Map<String,Integer> items,
                         BigDecimal coins, boolean requiresKey, Instant clickedAt) {
        public Intent {
            Objects.requireNonNull(id);Objects.requireNonNull(chest);Objects.requireNonNull(floor);
            Objects.requireNonNull(coins);Objects.requireNonNull(clickedAt);
            items=Map.copyOf(items);
            if(items.isEmpty() || items.values().stream().anyMatch(n->n<=0) || coins.signum()<0)
                throw new IllegalArgumentException("Incomplete purchase snapshot");
        }
    }
    public record Confirmed(Intent intent, Instant confirmedAt) {}
    private static final Pattern REWARDS=Pattern.compile("^(WOOD|WOODEN|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS$");
    private Intent pending;
    public void arm(Intent intent) { pending=Objects.requireNonNull(intent); }
    public void clear() { pending=null; }
    public Optional<Confirmed> onServerMessage(String message,Instant now) {
        if(pending==null)return Optional.empty();
        long age=java.time.Duration.between(pending.clickedAt(),now).toMillis();
        if(age<0 || age>15_000) { clear();return Optional.empty(); }
        var match=REWARDS.matcher(MenuParser.plain(message));
        if(!match.matches())return Optional.empty();
        if(!canonical(match.group(1)).equals(canonical(pending.chest())))return Optional.empty();
        Confirmed result=new Confirmed(pending,now);
        clear(); // Duplicate reward headers cannot count twice.
        return Optional.of(result);
    }
    private static String canonical(String name) {
        return MenuParser.plain(name).replaceFirst("(?i) Chest$","").toUpperCase(Locale.ROOT).replace("WOODEN","WOOD");
    }
}
