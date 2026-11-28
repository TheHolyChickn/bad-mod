package dev.badmod.client;
import dev.badmod.core.ProfitMath;
import dev.badmod.data.*;
import java.util.*;
public final class Valuation {
    public record Result(double gross,double fees,double net,double coins,double keyCost,Double profit,List<String> missing) {
        public boolean complete(){return profit!=null;}
    }
    private final Catalog catalog;private final Prices prices;
    public Valuation(Catalog c,Prices p){catalog=c;prices=p;}
    public Optional<ProfitMath.Sale> sale(String id,int quantity,Settings config) {
        var rule=config.items.get(id);var item=catalog.get(id,config);
        boolean bz=prices.bazaar.containsKey(id)||item.market().equals("BAZAAR");
        Double value=rule==null?null:rule.customPrice;
        if(value==null) {
            var q=(bz?prices.bazaar:prices.auctions).get(id);
            if(q==null||System.currentTimeMillis()-q.updated()>900_000)return Optional.empty();
            var mode=rule!=null&&rule.mode!=null?rule.mode:Settings.Mode.INSTA_SELL;
            value=bz?(mode==Settings.Mode.INSTA_SELL?q.instantSell():q.sellOffer()):q.lowestBin();
        }
        if(!Double.isFinite(value)||value<0)return Optional.empty();
        return Optional.of(bz?ProfitMath.bazaar(value,quantity,config):ProfitMath.auction(value,quantity,config));
    }
    public Result chest(Map<String,Integer> loot,double coins,boolean key,Settings config) {
        double gross=0,fees=0,net=0,keyCost=0;List<String> missing=new ArrayList<>();
        for(var item:loot.entrySet()) {
            var sale=sale(item.getKey(),item.getValue(),config);
            if(sale.isEmpty())missing.add(catalog.get(item.getKey(),config).name());
            else {gross+=sale.get().gross();fees+=sale.get().fees();net+=sale.get().net();}
        }
        if(key){var sale=sale("DUNGEON_CHEST_KEY",1,config);if(sale.isEmpty())missing.add("Dungeon Chest Key");else keyCost=sale.get().net();}
        return new Result(gross,fees,net,coins,keyCost,missing.isEmpty()?net-coins-keyCost:null,List.copyOf(missing));
    }
}
