package dev.badmod.client;
import dev.badmod.data.Catalog;
public final class MarketSmoke {
    public static void main(String[] args)throws Exception {
        var prices=new Prices(new Catalog());prices.refresh();
        for(int i=0;i<90;i++) {
            if(i%10==0)System.out.println("BZ="+prices.bazaarStatus+"; AH="+prices.auctionStatus);
            if(!prices.bazaar.isEmpty()&&!prices.auctions.isEmpty()) {
                System.out.println("SUCCESS: Bazaar "+prices.bazaar.size()+", AH "+prices.auctions.size());
                var wanted=new Catalog().ids(new dev.badmod.data.Settings());
                if(!wanted.containsAll(prices.bazaar.keySet())||!wanted.containsAll(prices.auctions.keySet()))throw new AssertionError("Unrelated prices retained");
                System.out.println("Wither essence: "+prices.bazaar.get("ESSENCE_WITHER"));
                System.out.println("Necromancer Lord Leggings: "+prices.auctions.get("NECROMANCER_LORD_LEGGINGS"));
                if(prices.auctions.get("NECROMANCER_LORD_LEGGINGS")==null)throw new AssertionError("Missing sample AH item");
                var catalog=new Catalog();var settings=new dev.badmod.data.Settings();var valuation=new Valuation(catalog,prices);
                var captured=com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(MarketSmoke.class.getResourceAsStream("/captures/unknown-prices-session.json"))).getAsJsonObject();
                var capturedIds=new java.util.TreeSet<String>();var missing=new java.util.TreeSet<String>();
                for(var preview:captured.getAsJsonArray("previews"))for(var slot:preview.getAsJsonObject().getAsJsonArray("slots")){
                    var lore=slot.getAsJsonObject().getAsJsonArray("lore").asList().stream().map(com.google.gson.JsonElement::getAsString).toList();
                    for(var item:dev.badmod.core.MenuParser.runChestLoot(lore))capturedIds.add(catalog.resolve(item.name(),settings).orElseThrow());
                }
                for(String id:capturedIds)if(valuation.sale(id,1,settings).isEmpty())missing.add(id);
                System.out.println("Capture ...683 live quote coverage: "+(capturedIds.size()-missing.size())+"/"+capturedIds.size()+"; missing: "+missing);
                return;
            }
            if(prices.bazaarStatus.startsWith("Unavailable")||prices.auctionStatus.startsWith("Unavailable"))throw new AssertionError(prices.bazaarStatus+" | "+prices.auctionStatus);
            Thread.sleep(1000);
        }
        throw new AssertionError("Timeout: "+prices.bazaarStatus+" | "+prices.auctionStatus);
    }
}
