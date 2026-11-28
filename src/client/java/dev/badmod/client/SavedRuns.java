package dev.badmod.client;

import com.google.gson.*;
import dev.badmod.core.*;
import dev.badmod.data.*;
import java.nio.file.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** One authenticated profile request per five minutes, only on a user opening Croesus/saved runs. */
public final class SavedRuns implements AutoCloseable {
    public record Observation(Map<String,Integer> items,int rerolls,double coins) {}
    private record Cache(String profile,long updated,List<TreasureData.Run> runs,Map<String,Observation> costs,Set<String> opened) {}
    public record Estimate(TreasureData.Chest chest,Valuation.Result value,boolean estimated,boolean available,boolean distinguished) {}
    private final Path folder,cacheFile,rateFile;
    private final Catalog catalog;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(r->{var t=new Thread(r,"badmod-profile");t.setDaemon(true);return t;});
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
    private final ApiRequestGate gate;
    private final Map<String,Observation> costs=new ConcurrentHashMap<>();
    private final Set<String> opened=ConcurrentHashMap.newKeySet();
    public volatile List<TreasureData.Run> runs=List.of();
    public volatile String status="Open Croesus to load",profile="";
    public volatile long updated,revision;
    public SavedRuns(Path folder,String account,Catalog catalog){
        this.folder=folder;this.catalog=catalog;cacheFile=folder.resolve("saved-runs-"+account+".json");rateFile=folder.resolve("profile-api-cooldown.json");
        long next=0;
        try{if(Files.exists(rateFile))next=JsonFiles.read(rateFile,Long.class);}catch(Exception e){next=System.currentTimeMillis()+ApiRequestGate.INTERVAL;}
        gate=new ApiRequestGate(next);
        try{if(Files.exists(cacheFile)){
            var cache=JsonFiles.read(cacheFile,Cache.class);profile=cache.profile();updated=cache.updated();
            var known=catalog.ids(new Settings());runs=TreasureData.normalize(cache.runs(),known);
            if(cache.costs()!=null)cache.costs().forEach((id,c)->costs.put(id,new Observation(TreasureData.normalize(c.items(),known),c.rerolls(),c.coins())));
            if(cache.opened()!=null)opened.addAll(cache.opened());status="Cached";
        }}catch(Exception e){status="Cache unavailable";}
    }
    public void refresh(String account){
        Path keyPath=folder.resolve("hypixel-api-key.txt");
        if(!Files.isRegularFile(keyPath)){status="API key not configured";return;}
        if(!gate.begin(System.currentTimeMillis()))return;
        status="Loading...";
        worker.submit(()->{try{
            // Fail closed if the cooldown cannot be persisted; restarting must not bypass it.
            JsonFiles.write(rateFile,gate.nextAllowed());
            String key=Files.readString(keyPath).strip();if(key.isBlank()){status="API key is empty";return;}
            var request=HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/skyblock/profiles?uuid="+account.replace("-","")))
                .timeout(Duration.ofSeconds(25)).header("API-Key",key).header("User-Agent","BadMod/1.1.4").GET().build();
            var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
            try(var body=response.body()){
                if(response.statusCode()!=200){
                    long delay=response.statusCode()==429?900_000:response.statusCode()==403?1_800_000:ApiRequestGate.INTERVAL;
                    if(response.statusCode()==429)try{delay=Math.max(delay,Math.min(86_400,Long.parseLong(response.headers().firstValue("Retry-After").orElse("0")))*1000);}catch(NumberFormatException ignored){}
                    gate.backoff(System.currentTimeMillis(),delay);JsonFiles.write(rateFile,gate.nextAllowed());
                    status=response.statusCode()==429?"Rate limited; waiting":response.statusCode()==403?"API key rejected":"API unavailable";return;
                }
                byte[] data=body.readNBytes(8_000_001);if(data.length>8_000_000)throw new IllegalStateException();
                var root=JsonParser.parseString(new String(data,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                if(!root.has("success")||!root.get("success").getAsBoolean())throw new IllegalStateException();
                JsonObject selected=null;
                if(root.has("profiles")&&!root.get("profiles").isJsonNull())for(var p:root.getAsJsonArray("profiles")){
                    var value=p.getAsJsonObject();if(value.has("selected")&&value.get("selected").getAsBoolean()){
                        if(selected!=null)throw new IllegalStateException();selected=value;
                    }
                }
                if(selected==null){runs=List.of();status="No selected profile";return;}
                var member=selected.getAsJsonObject("members").getAsJsonObject(account.replace("-",""));
                var dungeons=member.getAsJsonObject("dungeons");
                JsonObject treasures=dungeons!=null&&dungeons.has("treasures")?dungeons.getAsJsonObject("treasures"):new JsonObject();
                var parsed=TreasureData.parse(treasures,catalog.ids(new Settings()));String nextProfile=selected.get("profile_id").getAsString();
                synchronized(this){
                    if(!profile.equals(nextProfile)){costs.clear();opened.clear();}
                    profile=nextProfile;runs=parsed;updated=System.currentTimeMillis();status="Updated";
                    var ids=new HashSet<String>();parsed.forEach(r->r.chests().forEach(c->ids.add(c.id())));
                    costs.keySet().retainAll(ids);opened.retainAll(ids);save();revision++;
                }
            }
        }catch(Exception e){status="API unavailable; using cache";}finally{gate.complete();}});
    }
    private synchronized void save() throws Exception {JsonFiles.write(cacheFile,new Cache(profile,updated,runs,Map.copyOf(costs),Set.copyOf(opened)));}
    public boolean paid(TreasureData.Chest chest){return chest.paid()||opened.contains(chest.id());}
    public long paidCount(TreasureData.Run run){return run.chests().stream().filter(this::paid).count();}
    public boolean distinguished(TreasureData.Chest chest,Settings settings){return chest.items().keySet().stream().anyMatch(id->settings.items.containsKey(id)&&settings.items.get(id).distinguished);}
    public Estimate estimate(TreasureData.Run run,TreasureData.Chest chest,boolean key,Valuation valuation,Settings settings){
        var observation=costs.get(chest.id());
        boolean observed=observation!=null&&observation.rerolls()==chest.rerolls()&&observation.items().equals(chest.items());
        var calculated=ChestCosts.calculate(run,chest);
        boolean known=observed||calculated.isPresent();
        double coins=observed?observation.coins():calculated.isPresent()?calculated.getAsLong():Double.NaN;
        var value=valuation.chest(chest.items(),known?coins:0,key,settings);
        if(!known){
            var missing=new ArrayList<>(value.missing());missing.add("Chest cost");
            value=new Valuation.Result(value.gross(),value.fees(),value.net(),Double.NaN,value.keyCost(),null,List.copyOf(missing));
        }
        return new Estimate(chest,value,!observed,
            !paid(chest)&&paidCount(run)<2,distinguished(chest,settings));
    }
    public Recommendations.Choice choice(TreasureData.Run run,Valuation valuation,Settings settings){
        var candidates=new ArrayList<Recommendations.Candidate>();boolean key=paidCount(run)>0;
        for(int i=0;i<run.chests().size();i++){
            var c=run.chests().get(i);var first=estimate(run,c,key,valuation,settings);
            if(first.available())candidates.add(new Recommendations.Candidate(i,first.value().profit(),estimate(run,c,true,valuation,settings).value().profit(),key));
        }
        return Recommendations.choose(candidates,settings.minimumProfit);
    }
    public record Summary(Double profit,boolean estimated,boolean worthwhile,boolean keyWorthwhile,boolean distinguished) {}
    public Summary summary(TreasureData.Run run,MenuParser.RunState state,Set<String> claimed,Valuation valuation,Settings settings){
        if(state==MenuParser.RunState.FULLY_OPENED)return new Summary(0.0,false,false,false,false);
        if(state==MenuParser.RunState.UNKNOWN)return new Summary(null,false,false,false,false);
        boolean key=state==MenuParser.RunState.ONE_OPENED;
        if((!key&&paidCount(run)>0)||(key&&paidCount(run)>=2))return new Summary(null,false,false,false,false);
        if(key&&claimed.isEmpty())return new Summary(null,false,false,false,false);
        if(key&&run.chests().stream().anyMatch(c->paid(c)&&!claimed.contains(c.name())))return new Summary(null,false,false,false,false);
        var remaining=run.chests().stream().filter(c->!paid(c)&&!claimed.contains(c.name())).toList();
        boolean distinguished=remaining.stream().anyMatch(c->distinguished(c,settings));
        var values=remaining.stream().map(c->estimate(run,c,key,valuation,settings)).toList();
        if(values.isEmpty()||values.stream().anyMatch(e->!e.value().complete()))return new Summary(null,false,false,false,distinguished);
        var best=values.stream().max(Comparator.comparingDouble(e->e.value().profit())).orElseThrow();
        double profit=best.value().profit();boolean estimated=best.estimated(),worthwhile=profit>=settings.minimumProfit;
        if(!key&&worthwhile){
            var second=remaining.stream().filter(c->!c.id().equals(best.chest().id())).map(c->estimate(run,c,true,valuation,settings))
                .filter(e->e.value().complete()).max(Comparator.comparingDouble(e->e.value().profit()));
            if(second.isPresent()&&second.get().value().profit()>=settings.minimumProfit){profit+=second.get().value().profit();estimated|=second.get().estimated();}
        }
        return new Summary(profit,estimated,worthwhile,key&&worthwhile,distinguished);
    }
    /** Attach observed costs only when the complete visible reward set identifies a unique API run. */
    public synchronized void observe(List<ChestView> visible){
        if(visible.isEmpty()||runs.isEmpty())return;
        var matches=runs.stream().filter(r->r.menuTitle().equals(visible.getFirst().floor()))
            .filter(r->visible.stream().allMatch(v->r.chests().stream().anyMatch(c->same(c,v)))).toList();
        if(matches.size()!=1)return;
        boolean changed=false;
        for(var v:visible)for(var c:matches.getFirst().chests())if(same(c,v)){
            if(v.coins()!=null){var observation=new Observation(c.items(),c.rerolls(),v.coins());if(!observation.equals(costs.put(c.id(),observation)))changed=true;}
            if(v.state()==MenuParser.ChestState.OPENED)changed|=opened.add(c.id());
        }
        if(changed){revision++;worker.submit(()->{try{save();}catch(Exception e){status="Cache save failed";}});}
    }
    public void confirmedPurchase(Tracker.Entry entry){
        observe(List.of(new ChestView(entry.chest(),entry.floor(),0,0,0,entry.items(),entry.coins(),entry.usedKey(),MenuParser.ChestState.OPENED,List.of(),false)));
    }
    private static boolean same(TreasureData.Chest c,ChestView v){return c.name().equals(v.name().replace(" Chest","").replace("Wooden","Wood"))&&c.items().equals(v.items());}
    @Override public void close(){
        worker.shutdown();
        try{if(!worker.awaitTermination(2,TimeUnit.SECONDS))worker.shutdownNow();}
        catch(InterruptedException e){worker.shutdownNow();Thread.currentThread().interrupt();}
    }
}
