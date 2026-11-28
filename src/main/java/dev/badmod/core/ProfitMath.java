package dev.badmod.core;
import dev.badmod.data.Settings;
public final class ProfitMath {
    public record Sale(double gross,double fees,double net) {}
    public static Sale bazaar(double unitPrice,int quantity,Settings config) {
        Settings.nonnegative(unitPrice);if(quantity<=0)throw new IllegalArgumentException("Invalid quantity");
        double gross=unitPrice*quantity,fee=gross*.01125;
        return new Sale(gross,fee,gross-fee);
    }
    /** Each AH reward is assumed listed separately. Configurable duration cost is per item. */
    public static Sale auction(double unitPrice,int quantity,Settings config) {
        Settings.nonnegative(unitPrice);if(quantity<=0)throw new IllegalArgumentException("Invalid quantity");
        if(unitPrice==0)return new Sale(0,0,0);
        double rate=unitPrice>100_000_000?.025:unitPrice>=10_000_000?.02:.01;
        double claim=Math.min(unitPrice*.01,Math.max(0,unitPrice-1_000_000));
        double fee=(unitPrice*rate+claim+1200)*quantity;
        return new Sale(unitPrice*quantity,fee,unitPrice*quantity-fee);
    }
}
