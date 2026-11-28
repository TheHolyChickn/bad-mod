package dev.badmod.core;
import java.util.*;
import java.util.regex.Pattern;

/** Match rounded menu ages by time windows and chronological order, never by raw slot number. */
public final class MenuRunMatcher {
    public record Entry(int slot,String dungeon,int floor,long earliest,long latest,Set<String> players,
                        MenuParser.RunState state,Set<String> opened) {}
    private static final Pattern AGE=Pattern.compile("(\\d+)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|days?|d)\\b",Pattern.CASE_INSENSITIVE);
    public static Optional<Entry> parse(int slot,String name,List<String> lore,long observedAt){
        name=MenuParser.plain(name);if(!name.contains("Catacombs")||name.contains("Kuudra"))return Optional.empty();
        String dungeon=name.contains("Master")?"master_catacombs":"catacombs";
        int floor=0;String age="";Set<String> players=new HashSet<>(),opened=new HashSet<>();boolean party=false;
        for(String raw:lore){String line=MenuParser.plain(raw);
            if(line.startsWith("Floor "))floor=List.of("","I","II","III","IV","V","VI","VII").indexOf(line.substring(6));
            if(line.startsWith("Completed:"))age=line.substring(10).strip().toLowerCase(Locale.ROOT);
            if(line.startsWith("Opened Chest:"))opened.add(line.substring(13).strip().replace(" Chest","").replace("Wooden","Wood"));
            if(line.equals("Players:")){party=true;continue;}
            if(party){if(line.isBlank())party=false;else if(line.contains(":"))players.add(line.substring(0,line.indexOf(':')).strip().toLowerCase(Locale.ROOT));}
        }
        if(floor<1||floor>7||age.isEmpty())return Optional.empty();
        var unmatched=Optional.of(new Entry(slot,dungeon,floor,1,0,Set.copyOf(players),MenuParser.runState(lore),Set.copyOf(opened)));
        long duration=0,precision=Long.MAX_VALUE;String remaining=age.replace("ago","").strip();
        var matcher=AGE.matcher(remaining);int last=0;boolean found=false;
        while(matcher.find()){
            if(!remaining.substring(last,matcher.start()).replace(",","").isBlank())return unmatched;
            long amount=Long.parseLong(matcher.group(1));if(amount>100000)return unmatched;
            long unit=switch(matcher.group(2).toLowerCase(Locale.ROOT).charAt(0)){case 'd'->86400000;case 'h'->3600000;case 'm'->60000;default->1000;};
            duration+=amount*unit;precision=Math.min(precision,unit);found=true;last=matcher.end();
        }
        if(!found||!remaining.substring(last).isBlank())return unmatched;
        return Optional.of(new Entry(slot,dungeon,floor,observedAt-duration-precision-5000,observedAt-duration+5000,
            Set.copyOf(players),MenuParser.runState(lore),Set.copyOf(opened)));
    }
    public static Map<Integer,TreasureData.Run> match(List<Entry> entries,List<TreasureData.Run> input){
        var runs=input.stream().sorted(Comparator.comparingLong(TreasureData.Run::completed).reversed()).toList();
        int n=entries.size(),m=runs.size();boolean[][] compatible=new boolean[n][m];
        for(int i=0;i<n;i++)for(int j=0;j<m;j++){
            var e=entries.get(i);var r=runs.get(j);
            compatible[i][j]=e.floor()==r.floor()&&e.dungeon().equals(r.dungeon())&&r.completed()>=e.earliest()&&r.completed()<=e.latest()
                &&(r.players().isEmpty()||r.players().containsAll(e.players()))&&purchasesCompatible(e,r);
        }
        int[][] before=new int[n+1][m+1],after=new int[n+1][m+1];
        for(int i=0;i<n;i++)for(int j=0;j<m;j++)before[i+1][j+1]=Math.max(Math.max(before[i][j+1],before[i+1][j]),before[i][j]+(compatible[i][j]?1:0));
        for(int i=n-1;i>=0;i--)for(int j=m-1;j>=0;j--)after[i][j]=Math.max(Math.max(after[i+1][j],after[i][j+1]),after[i+1][j+1]+(compatible[i][j]?1:0));
        int best=before[n][m];Map<Integer,TreasureData.Run> result=new HashMap<>();
        for(int i=0;i<n;i++){
            boolean mayBeUnmatched=false;for(int j=0;j<=m;j++)if(before[i][j]+after[i+1][j]==best){mayBeUnmatched=true;break;}
            if(mayBeUnmatched)continue;
            int match=-1,count=0;
            for(int j=0;j<m;j++)if(compatible[i][j]&&before[i][j]+1+after[i+1][j+1]==best){match=j;count++;}
            if(count==1)result.put(entries.get(i).slot(),runs.get(match));
        }
        return Map.copyOf(result);
    }
    private static boolean purchasesCompatible(Entry entry,TreasureData.Run run){
        var paid=run.chests().stream().filter(TreasureData.Chest::paid).toList();
        // Purchases are irreversible. An API snapshot may lag the menu, but it cannot
        // already contain a different purchase from the one the menu reports.
        if(entry.state()==MenuParser.RunState.UNOPENED)return paid.isEmpty();
        if(entry.state()==MenuParser.RunState.ONE_OPENED)
            return paid.size()<=1&&paid.stream().allMatch(c->entry.opened().contains(c.name()));
        return true;
    }
}
