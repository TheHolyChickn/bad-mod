package dev.badmod.core;

import com.google.gson.JsonObject;
import java.io.IOException;

/** Public auction pages can straddle adjacent one-minute API updates. */
public final class AuctionPages {
    public static final long MAX_SKEW=120_000,MAX_AGE=900_000;
    private final int pages;
    private long oldest=Long.MAX_VALUE,newest=Long.MIN_VALUE;
    private final java.util.BitSet seen=new java.util.BitSet();
    public AuctionPages(int pages) throws IOException {
        if(pages<1||pages>200)throw new IOException("Unexpected auction page count");
        this.pages=pages;
    }
    public long accept(JsonObject data,int expected,long now) throws IOException {
        if(expected<0||expected>=pages||data.get("page").getAsInt()!=expected||data.get("totalPages").getAsInt()!=pages)
            throw new IOException("Auction page set changed");
        long epoch=data.get("lastUpdated").getAsLong();
        if(epoch<=0||epoch<now-MAX_AGE||epoch>now+60_000)throw new IOException("Auction page timestamp is stale or invalid");
        long low=Math.min(oldest,epoch),high=Math.max(newest,epoch);
        if(high-low>MAX_SKEW)throw new IOException("Auction pages are too far apart");
        if(!data.has("auctions")||!data.get("auctions").isJsonArray())throw new IOException("Missing auction page contents");
        oldest=low;newest=high;seen.set(expected);return epoch;
    }
    public boolean complete(){return seen.cardinality()==pages;}
    public long oldest(){return oldest;}
}
