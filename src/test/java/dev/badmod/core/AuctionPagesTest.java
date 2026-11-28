package dev.badmod.core;
import com.google.gson.*;
import org.junit.jupiter.api.Test;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;
class AuctionPagesTest {
    private final long now=1_795_831_100_000L;
    private JsonObject page(int page,int total,long epoch){
        var data=new JsonObject();data.addProperty("page",page);data.addProperty("totalPages",total);data.addProperty("lastUpdated",epoch);data.add("auctions",new JsonArray());return data;
    }
    @Test void adjacentPublicApiUpdatesCanCompleteOneScan() throws Exception {
        var pages=new AuctionPages(2);
        // Epochs from the two public pages inspected while investigating capture ...683.
        pages.accept(page(0,2,1_795_830_999_640L),0,now);
        assertFalse(pages.complete());
        pages.accept(page(1,2,1_795_831_059_640L),1,now);
        assertTrue(pages.complete());assertEquals(1_795_830_999_640L,pages.oldest());
    }
    @Test void wrongMissingOrInconsistentPagesCannotPublishACompleteScan() throws Exception {
        var pages=new AuctionPages(2);pages.accept(page(0,2,now),0,now);
        assertThrows(IOException.class,()->pages.accept(page(0,2,now),1,now));
        assertThrows(IOException.class,()->pages.accept(page(1,3,now),1,now));
        pages.accept(page(0,2,now),0,now);assertFalse(pages.complete());
    }
    @Test void excessiveSkewAndStaleDataAreStillRejected() throws Exception {
        var pages=new AuctionPages(2);pages.accept(page(0,2,now),0,now);
        assertThrows(IOException.class,()->pages.accept(page(1,2,now-120_001),1,now));
        assertThrows(IOException.class,()->new AuctionPages(1).accept(page(0,1,now-900_001),0,now));
        assertThrows(IOException.class,()->new AuctionPages(1).accept(page(0,1,now+60_001),0,now));
    }
}
