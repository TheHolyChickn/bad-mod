package dev.badmod.client;

import dev.badmod.core.*;
import dev.badmod.client.mixin.ContainerScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import java.util.*;

/** Local joins and valuations only: drawing never starts an API request. */
public final class MainCroesusOverlay {
    private record Anchor(String signature,long observedAt) {}
    private record Row(int slot,int x,int y,MenuParser.RunState state,SavedRuns.Summary summary) {}
    private static AbstractContainerScreen<?> current;
    private static final Map<Integer,Anchor> anchors=new HashMap<>();
    private static List<MenuRunMatcher.Entry> previous=List.of();
    private static List<Row> rows=List.of();
    private static long revision=-1;
    private static Object prices,auctions,settings;
    public static void update(AbstractContainerScreen<?> screen){
        if(MenuParser.kind(screen.getTitle().getString())!=MenuParser.Kind.MAIN_CROESUS)return;
        if(screen!=current){current=screen;anchors.clear();previous=List.of();rows=List.of();revision=-1;}
        var entries=new ArrayList<MenuRunMatcher.Entry>();
        for(var slot:screen.getMenu().slots){
            if(slot.container instanceof Inventory||slot.getItem().isEmpty())continue;
            var name=slot.getItem().getHoverName().getString();var lore=MenuSnapshot.lore(slot.getItem());
            String signature=name+"\n"+String.join("\n",lore);
            var anchor=anchors.get(slot.index);
            if(anchor==null||!anchor.signature().equals(signature)){anchor=new Anchor(signature,System.currentTimeMillis());anchors.put(slot.index,anchor);}
            MenuRunMatcher.parse(slot.index,name,lore,anchor.observedAt()).ifPresent(entries::add);
        }
        if(entries.equals(previous)&&revision==BadMod.savedRuns.revision&&prices==BadMod.prices.bazaar&&auctions==BadMod.prices.auctions&&settings==BadMod.settings)return;
        previous=List.copyOf(entries);revision=BadMod.savedRuns.revision;prices=BadMod.prices.bazaar;auctions=BadMod.prices.auctions;settings=BadMod.settings;
        var matches=MenuRunMatcher.match(entries,BadMod.savedRuns.runs);var result=new ArrayList<Row>();
        for(var entry:entries){
            var slot=screen.getMenu().slots.get(entry.slot());var run=matches.get(entry.slot());
            var summary=run==null?null:BadMod.savedRuns.summary(run,entry.state(),entry.opened(),BadMod.valuation,BadMod.settings);
            result.add(new Row(entry.slot(),slot.x,slot.y,entry.state(),summary));
        }
        rows=List.copyOf(result);
    }
    public static int highlight(MenuParser.RunState state,SavedRuns.Summary summary){
        if(state==MenuParser.RunState.FULLY_OPENED)return 0xDC08090C;
        if(summary!=null&&summary.distinguished())return 0xA08B42C6;
        if(state==MenuParser.RunState.UNOPENED)return 0xA033BB55;
        if(state==MenuParser.RunState.ONE_OPENED&&summary!=null&&summary.keyWorthwhile())return 0xA0808080;
        return 0;
    }
    public static void background(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g){
        if(!BadMod.settings.overlays||screen!=current)return;
        var pos=(ContainerScreenAccessor)screen;
        for(var row:rows){int color=highlight(row.state(),row.summary());
            if(color!=0){int x=pos.badmod$left()+row.x(),y=pos.badmod$top()+row.y();g.fill(x-1,y-1,x+17,y+17,color);}
        }
    }
    public static void foreground(AbstractContainerScreen<?> screen,GuiGraphicsExtractor g,int mx,int my){
        if(!BadMod.settings.overlays||screen!=current||rows.isEmpty())return;
        var pos=(ContainerScreenAccessor)screen;var font=Minecraft.getInstance().font;
        Row hovered=null;
        for(var row:rows){int x=pos.badmod$left()+row.x(),y=pos.badmod$top()+row.y();if(mx>=x&&mx<x+16&&my>=y&&my<y+16){hovered=row;break;}}
        String value;int color=0xFFBBBBBB;
        if(hovered!=null){
            var summary=hovered.summary();
            if(hovered.state()==MenuParser.RunState.FULLY_OPENED)value="Opened";
            else if(summary==null||summary.profit()==null)value="Unknown";
            else {value=(summary.estimated()?"~":"")+BadModClient.money(summary.profit())+(hovered.state()==MenuParser.RunState.ONE_OPENED?" +key":"");color=summary.worthwhile()?0xFF63E68A:0xFFFF6B7C;}
        }else{
            double total=0;boolean unknown=false,estimated=false;
            for(var row:rows){
                if(row.state()==MenuParser.RunState.FULLY_OPENED)continue;
                var summary=row.summary();if(summary==null||summary.profit()==null){unknown=true;continue;}
                if(summary.worthwhile()){total+=summary.profit();estimated|=summary.estimated();}
            }
            value=unknown?"Unknown":(estimated?"~":"")+BadModClient.money(total);
            if(!unknown)color=total>0?0xFF63E68A:0xFFBBBBBB;
        }
        int x=pos.badmod$left(),y=Math.max(3,pos.badmod$top()-34);
        g.fill(x,y,x+176,y+29,0xBB101010);
        g.text(font,hovered==null?"Estimated profit (page)":"Estimated profit",x+5,y+4,0xFFE0E0E0);
        g.text(font,value,x+5,y+17,color);
    }
}
