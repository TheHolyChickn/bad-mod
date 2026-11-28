package dev.badmod.client;
import dev.badmod.core.*;
import dev.badmod.data.*;
import java.nio.file.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

public final class Tracker {
    public record Entry(String id,String at,String chest,String floor,Map<String,Integer> items,double coins,boolean usedKey,Valuation.Result valuation) {}
    private final Path folder;
    private final java.util.function.Consumer<Entry> onPurchase;
    private final PurchaseMatcher matcher=new PurchaseMatcher();
    private Valuation.Result pendingValue;
    private final List<Entry> entries=new ArrayList<>();
    private final ExecutorService io=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"badmod-tracker-save");t.setDaemon(true);return t;});
    public volatile String error="";
    public Tracker(Path folder){this(folder,entry->{});}
    public Tracker(Path folder,java.util.function.Consumer<Entry> onPurchase){this.folder=folder;this.onPurchase=onPurchase;
        try {
            if(Files.exists(folder))try(var files=Files.list(folder)) {
                for(var path:files.filter(p->p.toString().endsWith(".json")).sorted().toList()) {
                    try{var entry=JsonFiles.read(path,Entry.class);if(entry!=null)entries.add(entry);}catch(Exception e){error="Some tracker files could not be read";BadModClient.LOG.warn("Unreadable tracker entry "+path,e);}
                }
            }
        }catch(Exception e){error="Tracker could not load";BadModClient.LOG.error(error,e);}
    }
    public List<Entry> entries(){return List.copyOf(entries);}
    public void clearPending(){matcher.clear();pendingValue=null;}
    public void arm(ChestView chest,Valuation.Result value) {
        if(chest.coins()==null||chest.state()!=MenuParser.ChestState.AVAILABLE)return;
        matcher.arm(new PurchaseMatcher.Intent(UUID.randomUUID().toString(),chest.name(),chest.floor(),chest.items(),BigDecimal.valueOf(chest.coins()),chest.key(),Instant.now()));
        pendingValue=value;
    }
    public void message(String text) {
        matcher.onServerMessage(text,Instant.now()).ifPresent(confirmation->{
            var intent=confirmation.intent();
            Entry entry=new Entry(intent.id(),confirmation.confirmedAt().toString(),intent.chest(),intent.floor(),intent.items(),intent.coins().doubleValue(),intent.requiresKey(),pendingValue);
            entries.add(entry);pendingValue=null;onPurchase.accept(entry);
            io.submit(()->{try{JsonFiles.write(folder.resolve(entry.id()+".json"),entry);}catch(Exception e){error="Tracker save failed; this session is still in memory";BadModClient.LOG.error(error,e);}});
            BadModClient.say(net.minecraft.network.chat.Component.literal("Tracked ").append(NameStyles.chest(entry.chest())).append(": "+(entry.valuation()!=null&&entry.valuation().complete()?BadModClient.money(entry.valuation().profit())+" net profit":"unpriced (missing market data)")));
        });
    }
}
