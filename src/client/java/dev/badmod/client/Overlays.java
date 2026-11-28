package dev.badmod.client;
import dev.badmod.core.MenuParser;
import dev.badmod.client.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import java.util.*;

public final class Overlays {
    private static final int GREEN=0xFF63E68A,RED=0xFFFF6B7C,PURPLE=0xFFBE85FF,MUTED=0xFFBBBBBB;
    public static void draw(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g,int mx,int my) {
        if(!BadMod.settings.overlays||BadMod.current!=screen||BadMod.chests.isEmpty())return;
        var mc=Minecraft.getInstance();var font=mc.font;var pos=(ContainerScreenAccessor)screen;
        boolean single=MenuParser.kind(screen.getTitle().getString())==MenuParser.Kind.SINGLE_CHEST;
        var chests=BadMod.chests;Map<ChestView,Valuation.Result> values=new HashMap<>();
        for(var c:chests)if(c.coins()!=null)values.put(c,BadMod.valuation.chest(c.items(),c.coins(),c.key(),BadMod.settings));
        var candidates=chests.stream().filter(c->c.state()==MenuParser.ChestState.AVAILABLE&&values.containsKey(c)).toList();
        var recommendations=new ArrayList<dev.badmod.core.Recommendations.Candidate>();
        for(var c:candidates) {
            var keyValue=BadMod.valuation.chest(c.items(),c.coins(),true,BadMod.settings);
            recommendations.add(new dev.badmod.core.Recommendations.Candidate(c.slot(),values.get(c).profit(),keyValue.profit(),c.key()));
        }
        var choice=dev.badmod.core.Recommendations.choose(recommendations,BadMod.settings.minimumProfit);
        ChestView first=chests.stream().filter(c->java.util.Objects.equals(c.slot(),choice.first())).findFirst().orElse(null);
        ChestView second=chests.stream().filter(c->java.util.Objects.equals(c.slot(),choice.second())).findFirst().orElse(null);
        if(single) {
            var c=chests.getFirst();var v=values.get(c);
            int x=pos.badmod$left(),y=pos.badmod$top()-12;
            String text;c=chests.getFirst();int color=MUTED;
            if(c.state()!=MenuParser.ChestState.AVAILABLE)text=c.state()==MenuParser.ChestState.OPENED?"Already opened":"Chest unavailable";
            else if(v==null||!v.complete())text="Unknown";
            else {text=BadModClient.money(v.profit());color=v.profit()>=BadMod.settings.minimumProfit?GREEN:RED;}
            g.text(font,text,x,y,color);
            for(int index:c.distinguishedSlots()) {
                var slot=screen.getMenu().slots.get(index);int sx=pos.badmod$left()+slot.x,sy=pos.badmod$top()+slot.y;
                g.fill(sx,sy,sx+16,sy+16,0x704E168E);g.outline(sx-1,sy-1,18,18,PURPLE);
            }
            if(v!=null&&!v.complete()&&mx>=x&&mx<x+font.width(text)&&my>=y&&my<y+font.lineHeight)
                g.setTooltipForNextFrame(missingNames(v.missing()),mx,my);
            return;
        }
        for(var c:chests){int color=0;
            if(c==first&&values.get(c).profit()>=BadMod.settings.minimumProfit)color=c.key()?0xA0227744:0xA033CC66;
            if(c==second)color=0xA0227744;
            if(c.distinguished())color=0xA08B42C6;
            if(color!=0){int x=pos.badmod$left()+c.x(),y=pos.badmod$top()+c.y();g.fill(x,y,x+16,y+16,color);g.outline(x-1,y-1,18,18,c.distinguished()?PURPLE:GREEN);}
        }
        int w=174,x=pos.badmod$left()+182,y=Math.max(24,pos.badmod$top());
        // Prefer the right, then left, then below when GUI scale leaves no side margin.
        if(x+w>screen.width-3)x=pos.badmod$left()-w-6;
        if(x<3){x=Math.max(3,screen.width-w-3);y=Math.min(screen.height-(chests.size()*15+28),pos.badmod$top()+110);}
        y=Math.max(24,y);panel(g,x,y,w,chests.size()*15+28);
        g.text(font,"Profit",x+7,y+7,0xFFE0E0E0);
        int row=y+24;
        for(var c:chests){var v=values.get(c);String text;int color=MUTED;
            if(c.state()==MenuParser.ChestState.OPENED)text="opened";
            else if(c.state()==MenuParser.ChestState.BLOCKED)text="unavailable";
            else {
                boolean extraKey=first!=null&&!first.key()&&c!=first;
                if(extraKey&&c.coins()!=null)v=BadMod.valuation.chest(c.items(),c.coins(),true,BadMod.settings);
                text=v==null||!v.complete()?"unknown":BadModClient.money(v.profit());
                if(v!=null&&v.complete())color=v.profit()>=BadMod.settings.minimumProfit?GREEN:RED;
                if(c.key()||extraKey)text+=" +key";
            }
            g.text(font,screen.getMenu().slots.get(c.slot()).getItem().getHoverName(),x+7,row,0xFFFFFFFF);
            g.text(font,text,x+w-7-font.width(text),row,color);row+=15;
        }
    }
    private static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h){g.fill(x,y,x+w,y+h,0xBB101010);g.outline(x,y,w,h,0x70696969);}
    private static net.minecraft.network.chat.Component missingNames(List<String> names) {
        var text=net.minecraft.network.chat.Component.literal("Missing/stale: ");
        for(int i=0;i<names.size();i++) {
            if(i>0)text.append(", ");
            String name=names.get(i);
            var id=BadMod.catalog.resolve(name,BadMod.settings);
            text.append(id.isPresent()?NameStyles.item(BadMod.catalog.get(id.get(),BadMod.settings)):
                net.minecraft.network.chat.Component.literal(name));
        }
        return text;
    }
}
