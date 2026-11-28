package dev.badmod.client;
import com.google.gson.*;
import dev.badmod.data.*;
import dev.badmod.core.AuctionPages;
import net.minecraft.nbt.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import java.nio.file.*;
import java.util.zip.GZIPInputStream;

/** Public Hypixel endpoints only. Never blocks the render/game thread. */
public final class Prices {
    public record Quote(double instantSell,double sellOffer,double lowestBin,long updated) {}
    private record CachedBin(double price,long updated) {}
    private record AuctionCache(Map<String,CachedBin> items) {}
    public volatile Map<String,Quote> bazaar=Map.of(),auctions=Map.of();
    public volatile String bazaarStatus="Not loaded",auctionStatus="Not loaded";
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).build();
    private final ExecutorService worker=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r,"badmod-prices");t.setDaemon(true);return t;});
    private volatile boolean bzBusy,ahBusy;
    private volatile long nextBazaar,nextAuction;
    private final Catalog catalog;
    private final java.util.function.Supplier<Settings> settings;
    private final Path cacheFile;
    public Prices(Catalog catalog){this(catalog,Settings::new);}
    public Prices(Catalog catalog,java.util.function.Supplier<Settings> settings){this(catalog,settings,null);}
    public Prices(Catalog catalog,java.util.function.Supplier<Settings> settings,Path cacheFile){
        this.catalog=catalog;this.settings=settings;this.cacheFile=cacheFile;
    }
    public void loadCache(){
        if(cacheFile==null||!Files.isRegularFile(cacheFile))return;
        try{
            var cached=JsonFiles.read(cacheFile,AuctionCache.class);Map<String,Quote> loaded=new HashMap<>();
            var wanted=catalog.ids(settings.get());long now=System.currentTimeMillis();
            cached.items().forEach((id,q)->{if(wanted.contains(id)&&Double.isFinite(q.price())&&q.price()>0&&q.updated()>=now-AuctionPages.MAX_AGE&&q.updated()<=now+60_000)
                loaded.put(id,new Quote(Double.NaN,Double.NaN,q.price(),q.updated()));});
            auctions=Map.copyOf(loaded);if(!loaded.isEmpty())auctionStatus="Cached";
        }catch(Exception ignored){/* A corrupt price cache must not prevent fresh prices from loading. */}
    }
    void saveCache() throws IOException {
        if(cacheFile==null)return;
        Map<String,CachedBin> items=new TreeMap<>();auctions.forEach((id,q)->{if(Double.isFinite(q.lowestBin())&&q.lowestBin()>0)items.put(id,new CachedBin(q.lowestBin(),q.updated()));});
        JsonFiles.write(cacheFile,new AuctionCache(Map.copyOf(items)));
    }
    public void tick(){long now=System.currentTimeMillis();if(now>=nextBazaar){nextBazaar=now+60_000;refreshBazaar();}if(now>=nextAuction){nextAuction=now+300_000;refreshAuction();}}
    public void refresh(){nextBazaar=System.currentTimeMillis()+60_000;nextAuction=System.currentTimeMillis()+300_000;refreshBazaar();refreshAuction();}
    private JsonObject get(String path)throws Exception {
        var request=HttpRequest.newBuilder(URI.create("https://api.hypixel.net/v2/skyblock/"+path)).timeout(Duration.ofSeconds(25)).header("User-Agent","BadMod/1.1.4").GET().build();
        var response=http.send(request,HttpResponse.BodyHandlers.ofInputStream());
        try(var in=response.body()) {
            if(response.statusCode()!=200)throw new IOException("HTTP "+response.statusCode());
            byte[] bytes=in.readNBytes(12_000_001);if(bytes.length>12_000_000)throw new IOException("Response too large");
            var data=JsonParser.parseString(new String(bytes,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            if(!data.has("success")||!data.get("success").getAsBoolean())throw new IOException("API unsuccessful");
            return data;
        }
    }
    public static double top(JsonObject product,String side) {
        var orders=product.getAsJsonArray(side);
        if(orders==null)return Double.NaN;
        // Hypixel's sell_summary is the buy orders available to an instant seller.
        if(orders.isEmpty())return side.equals("sell_summary")?0:Double.NaN;
        double value=orders.get(0).getAsJsonObject().get("pricePerUnit").getAsDouble();
        return Double.isFinite(value)&&value>=0?value:Double.NaN;
    }
    private synchronized void refreshBazaar(){if(bzBusy)return;bzBusy=true;baz();}
    private void baz(){worker.submit(()->{try{
        bazaarStatus="Loading...";var data=get("bazaar");long time=data.get("lastUpdated").getAsLong();
        Map<String,Quote> prices=new HashMap<>();Set<String> wanted=catalog.ids(settings.get());
        for(var entry:data.getAsJsonObject("products").entrySet()) {
            if(!wanted.contains(entry.getKey()))continue;
            var product=entry.getValue().getAsJsonObject();
            prices.put(entry.getKey(),new Quote(top(product,"sell_summary"),top(product,"buy_summary"),Double.NaN,time));
        }
        bazaar=Map.copyOf(prices);catalog.classifyBazaar(data.getAsJsonObject("products").keySet());bazaarStatus="Live: "+prices.size()+" items";
    }catch(Exception e){bazaarStatus="Unavailable: "+e.getMessage();BadModClient.LOG.warn("Bazaar refresh failed",e);}finally{bzBusy=false;}});}
    private synchronized void refreshAuction(){if(ahBusy)return;ahBusy=true;worker.submit(()->{try{
        auctionStatus="Loading page 1...";var first=get("auctions?page=0");
        int pages=first.get("totalPages").getAsInt();var snapshot=new AuctionPages(pages);
        Map<String,Quote> prices=new HashMap<>();
        Set<String> wanted=catalog.ids(settings.get());
        var wantedNames=catalog.all(settings.get()).stream().map(item->item.name().replaceAll("^\\[Lvl \\d+\\] ","").toLowerCase(Locale.ROOT)).toList();
        try(var fetch=Executors.newFixedThreadPool(4)) {
        List<Future<JsonObject>> pending=new ArrayList<>();
        for(int page=1;page<pages;page++){final int p=page;pending.add(fetch.submit(()->get("auctions?page="+p)));}
        try {
        for(int page=0;page<pages;page++) {
            var data=page==0?first:pending.get(page-1).get();
            long epoch=snapshot.accept(data,page,System.currentTimeMillis());
            auctionStatus="Loading page "+(page+1)+"/"+pages;
            for(var row:data.getAsJsonArray("auctions")) {
                var a=row.getAsJsonObject();
                if(!a.has("bin")||!a.get("bin").getAsBoolean()||a.get("end").getAsLong()<=System.currentTimeMillis())continue;
                if(a.has("claimed")&&a.get("claimed").getAsBoolean())continue;
                String display=dev.badmod.core.MenuParser.plain(a.get("item_name").getAsString()).toLowerCase(Locale.ROOT);
                if(wantedNames.stream().noneMatch(display::contains))continue;
                try {
                    var itemBytes=a.get("item_bytes");
                    byte[] bytes=Base64.getDecoder().decode(itemBytes.isJsonObject()?itemBytes.getAsJsonObject().get("data").getAsString():itemBytes.getAsString());
                    // Standard API item_bytes contains old-format item NBT, not a modern ItemStack codec.
                    var nbt=NbtIo.readCompressed(new ByteArrayInputStream(bytes),NbtAccounter.create(2_000_000));
                    var stack=nbt.getListOrEmpty("i").getCompoundOrEmpty(0);
                    var extra=stack.getCompoundOrEmpty("tag").getCompoundOrEmpty("ExtraAttributes");
                    String key=extra.getStringOr("id","");if(key.isBlank())continue;
                    if(key.equals("PET")) {
                        var pet=JsonParser.parseString(extra.getStringOr("petInfo","{}")).getAsJsonObject();
                        if(!pet.has("type")||!pet.has("tier"))continue;
                        // Chest Spirit pets are level 1; don't compare leveled pets.
                        if(pet.has("exp")&&pet.get("exp").getAsDouble()>0)continue;
                        key="PET_"+pet.get("type").getAsString()+"_"+pet.get("tier").getAsString();
                    } else if(extra.getByteOr("is_shiny",(byte)0)!=0 || a.get("item_name").getAsString().startsWith("Shiny "))key="SHINY_"+key;
                    if(!wanted.contains(key))continue;
                    int count=Math.max(1,Byte.toUnsignedInt(stack.getByteOr("Count",(byte)1)));
                    double price=a.get("starting_bid").getAsDouble()/count;
                    if(!Double.isFinite(price)||price<=0)continue;
                    var previous=prices.get(key);if(previous==null||price<previous.lowestBin())prices.put(key,new Quote(Double.NaN,Double.NaN,price,epoch));
                }catch(Exception ignored){/* A malformed auction cannot invalidate unrelated items. */}
            }
        }
        } finally { for(var task:pending)task.cancel(true); }
        }
        if(!snapshot.complete()||prices.isEmpty())throw new IOException("Incomplete auction scan");
        // Preserve the oldest contributing timestamp; a newer page must not renew older quotes.
        prices.replaceAll((id,q)->new Quote(q.instantSell(),q.sellOffer(),q.lowestBin(),snapshot.oldest()));
        auctions=Map.copyOf(prices);auctionStatus="Live: "+prices.size()+" BIN items";
        try{saveCache();}catch(IOException e){BadModClient.LOG.warn("AH price cache save failed",e);}
    }catch(Exception e){nextAuction=System.currentTimeMillis()+60_000;auctionStatus="Unavailable: "+e.getMessage();BadModClient.LOG.warn("AH refresh failed",e);}finally{ahBusy=false;}});}
}
