package dev.badmod.client;
import dev.badmod.data.*;
import dev.badmod.core.TreasureData;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class BadModScreen extends Screen {
    private enum Page { HOME,MARKET,FLOORS,ITEMS,EDIT,TRACKER,SAVED_RUNS,SAVED_RUN,SAVED_CHEST }
    private Page page=Page.HOME;
    private String market="BAZAAR",floor="MISC",itemId="",notice="",query="";
    private int offset;
    private String selectedRun="",selectedChest="",seenStatus="";
    private boolean specialOnly,remainingOnly;
    private long seenRevision=-1;
    private Object seenBazaar,seenAuction;
    private EditBox searchBox;
    private Runnable searchAction;
    private static final List<String> CATEGORIES=List.of("FLOOR_1","FLOOR_2","FLOOR_3","FLOOR_4","FLOOR_5","FLOOR_6","FLOOR_7","MISC","BOOKS","ULTS");
    private record Pending(long when,Runnable action) {}
    private final Map<EditBox,Pending> edits=new LinkedHashMap<>();
    private void autosave(EditBox box,Runnable action){box.setResponder(value->edits.put(box,new Pending(System.currentTimeMillis(),action)));}
    private boolean commit(EditBox box){var edit=edits.remove(box);if(edit==null)return true;try{edit.action().run();notice="";return true;}catch(Exception e){notice="Invalid value";return false;}}
    private boolean flush(){boolean ok=true;for(var box:List.copyOf(edits.keySet()))ok=commit(box)&&ok;return ok;}
    @Override public void tick(){
        for(var e:List.copyOf(edits.entrySet()))if(!e.getKey().isFocused()||System.currentTimeMillis()-e.getValue().when()>=400)commit(e.getKey());
        if(apiPage()&&(seenRevision!=BadMod.savedRuns.revision||!seenStatus.equals(BadMod.savedRuns.status)||seenBazaar!=BadMod.prices.bazaar||seenAuction!=BadMod.prices.auctions))rebuildWidgets();
    }
    private boolean apiPage(){return page==Page.SAVED_RUNS||page==Page.SAVED_RUN||page==Page.SAVED_CHEST;}
    public static BadModScreen savedRuns(){var screen=new BadModScreen();screen.page=Page.SAVED_RUNS;BadMod.refreshSavedRuns();return screen;}
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){
        if((event.key()==257||event.key()==335)&&getFocused() instanceof EditBox){if(getFocused()==searchBox&&searchAction!=null)searchAction.run();else flush();return true;}
        return super.keyPressed(event);
    }
    @Override public void onClose(){if(flush())super.onClose();}
    @Override public void removed(){flush();super.removed();}
    private void change(java.util.function.Consumer<Settings> edit){var next=BadMod.copy();edit.accept(next);try{BadMod.save(next);notice="";}catch(Exception e){throw new IllegalStateException(e.getMessage(),e);}}
    private void rule(java.util.function.Consumer<Settings.ItemRule> edit){change(config->{var r=config.items.computeIfAbsent(itemId,id->new Settings.ItemRule());edit.accept(r);});}
    private String formatted(double value){return java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();}
    private boolean lootTab;
    private final List<Label> labels=new ArrayList<>();
    private record Label(Component text,int x,int y,int color) {}
    private int left,contentWidth,top,footerY;
    private void layout(int bodyHeight){top=Math.max(42,(height-bodyHeight+28)/2);footerY=top+bodyHeight-20;}
    public BadModScreen(){super(Component.literal("Bad Mod"));}
    private void go(Page next){if(!flush())return;page=next;notice="";offset=0;if(next==Page.SAVED_RUNS)BadMod.refreshSavedRuns();rebuildWidgets();}
    private void button(String text,int x,int y,int w,Runnable run){button(Component.literal(text),x,y,w,run);}
    private void button(Component text,int x,int y,int w,Runnable run){addRenderableWidget(new DarkButton(x,y,w,20,text,b->{try{run.run();}catch(Exception e){notice=e.getMessage();}}));}
    private EditBox field(String label,String value,int x,int y,int w){
        labels.add(new Label(Component.literal(label),x,y-12,0xFFBBBBBB));
        EditBox box=new EditBox(font,x,y,w,20,Component.literal(label));box.setMaxLength(140);box.setValue(value);addRenderableWidget(box);return box;
    }
    private void label(String text,int x,int y){label(Component.literal(text),x,y);}
    private void label(Component text,int x,int y){labels.add(new Label(text,x,y,0xFFE0E0E0));}
    private void store(Settings draft,Runnable after){try{BadMod.save(draft);after.run();notice="";}catch(Exception e){notice=e.getMessage();}}
    private double number(EditBox box){String value=box.getValue().trim().toLowerCase(Locale.ROOT).replace(",","");double factor=1;
        if(value.endsWith("k")){factor=1000;value=value.substring(0,value.length()-1);}else if(value.endsWith("m")){factor=1_000_000;value=value.substring(0,value.length()-1);}else if(value.endsWith("b")){factor=1_000_000_000;value=value.substring(0,value.length()-1);}
        double result=Double.parseDouble(value)*factor;Settings.nonnegative(result);return result;
    }
    @Override protected void init(){
        flush();labels.clear();seenRevision=BadMod.savedRuns.revision;seenStatus=BadMod.savedRuns.status;seenBazaar=BadMod.prices.bazaar;seenAuction=BadMod.prices.auctions;searchBox=null;searchAction=null;contentWidth=Math.min(300,width-24);left=(width-contentWidth)/2;
        switch(page){
            case HOME->home();case MARKET->markets();case FLOORS->floors();case ITEMS->items();case EDIT->edit();case TRACKER->tracker();case SAVED_RUNS->savedList();case SAVED_RUN->savedRun();case SAVED_CHEST->savedChest();
        }
        if(page!=Page.HOME)button("Back",left,footerY,70,()->go(switch(page){case FLOORS->Page.MARKET;case ITEMS->Page.FLOORS;case EDIT->Page.ITEMS;case SAVED_RUN->Page.SAVED_RUNS;case SAVED_CHEST->Page.SAVED_RUN;default->Page.HOME;}));
    }
    private void home(){
        layout(196);
        int w=Math.min(160,contentWidth),x=(width-w)/2;
        button("Pricing",x,top,w,()->go(Page.MARKET));
        button("Loot tracker",x,top+24,w,()->go(Page.TRACKER));
        button("Overlays: "+(BadMod.settings.overlays?"On":"Off"),x,top+48,w,()->{var c=BadMod.copy();c.overlays=!c.overlays;store(c,this::rebuildWidgets);});
        button("Drop sound: "+(BadMod.settings.distinguishedSound?"On":"Off"),x,top+72,w,()->{var c=BadMod.copy();c.distinguishedSound=!c.distinguishedSound;store(c,this::rebuildWidgets);});
        button("Saved runs",x,top+96,w,()->go(Page.SAVED_RUNS));
        var min=field("Minimum profit",formatted(BadMod.settings.minimumProfit),x,top+140,w);
        autosave(min,()->change(c->c.minimumProfit=number(min)));
        button("Done",x,footerY,w,this::onClose);
    }
    private void updateButton(String prefix,String text){for(var widget:children())if(widget instanceof Button b&&b.getMessage().getString().startsWith(prefix))b.setMessage(Component.literal(text));}
    private void markets(){layout(58);int w=(contentWidth-16)/2;button("Auction house",left,top,w,()->{market="AUCTION";go(Page.FLOORS);});button("Bazaar",left+w+16,top,w,()->{market="BAZAAR";go(Page.FLOORS);});}
    private static String categoryName(String category){return category.startsWith("FLOOR_")?"Floor "+category.substring(6):switch(category){case "BOOKS"->"Books";case "ULTS"->"Ults";default->"Misc";};}
    private void floors(){
        layout(152);
        int w=(contentWidth-12)/2;
        for(int i=0;i<CATEGORIES.size();i++) {
            final String category=CATEGORIES.get(i);
            button(categoryName(category),left+(i%2)*(w+12),top+(i/2)*24,w,()->{floor=category;query="";go(Page.ITEMS);});
        }
    }
    private void items(){
        var rows=BadMod.catalog.all(BadMod.settings).stream().filter(item->item.market().equals(market)&&item.floor().equals(floor))
            .filter(item->query.isBlank()||item.name().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))||item.id().toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))).toList();
        int count=Math.max(1,Math.min(10,(height-150)/24));offset=Math.min(offset,Math.max(0,rows.size()-1));
        int visible=Math.max(1,Math.min(count,rows.size()-offset));layout(70+visible*24);
        searchBox=field("Search",query,left,top+12,contentWidth-66);
        searchAction=()->{query=searchBox.getValue();offset=0;rebuildWidgets();};
        button("Search",left+contentWidth-60,top+12,60,searchAction);
        for(int i=offset;i<Math.min(rows.size(),offset+count);i++) {
            var item=rows.get(i);
            button(NameStyles.item(item),left,top+40+(i-offset)*24,contentWidth,()->{itemId=item.id();go(Page.EDIT);});
        }
        button("<",left+80,footerY,28,()->{offset=Math.max(0,offset-count);rebuildWidgets();});
        button(">",left+112,footerY,28,()->{if(offset+count<rows.size())offset+=count;rebuildWidgets();});
    }
    private void edit(){
        var item=BadMod.catalog.get(itemId,BadMod.settings);var current=BadMod.settings.items.get(itemId);
        layout(item.market().equals("BAZAAR")?168:142);
        int w=Math.min(180,contentWidth),x=(width-w)/2;
        label(NameStyles.item(item),left,top);
        var price=field("Price",current==null||current.customPrice==null?"":formatted(current.customPrice),x,top+32,w);
        price.setHint(Component.literal("Live"));
        autosave(price,()->rule(r->r.customPrice=price.getValue().isBlank()?null:number(price)));
        button("Distinguished: "+(current!=null&&current.distinguished?"Yes":"No"),x,top+58,w,()->{
            rule(r->r.distinguished=!r.distinguished);
            updateButton("Distinguished:","Distinguished: "+(BadMod.settings.items.get(itemId).distinguished?"Yes":"No"));
        });
        int categoryY=top+84;
        if(item.market().equals("BAZAAR")) {
            button("Mode: "+mode(current==null?null:current.mode),x,top+84,w,()->{
                rule(r->r.mode=r.mode==Settings.Mode.SELL_OFFER?Settings.Mode.INSTA_SELL:Settings.Mode.SELL_OFFER);
                updateButton("Mode:","Mode: "+mode(BadMod.settings.items.get(itemId).mode));
            });
            categoryY=top+110;
        }
        button("Category: "+categoryName(item.floor()),x,categoryY,w,()->{
            String f=BadMod.catalog.get(itemId,BadMod.settings).floor();
            rule(r->r.floor=CATEGORIES.get((CATEGORIES.indexOf(f)+1)%CATEGORIES.size()));
            updateButton("Category:","Category: "+categoryName(BadMod.settings.items.get(itemId).floor));
        });
    }
    private void tracker(){
        var entries=BadMod.tracker.entries();int rows=Math.max(1,Math.min(8,(height-200)/24));
        List<Component> lines=new ArrayList<>();
        if(lootTab){Map<String,Integer> totals=new TreeMap<>();entries.forEach(e->e.items().forEach((key,count)->totals.merge(key,count,Integer::sum)));
            totals.entrySet().stream().sorted(Comparator.<Map.Entry<String,Integer>>comparingInt(Map.Entry::getValue).reversed()).forEach(e->lines.add(Component.empty().append(NameStyles.item(BadMod.catalog.get(e.getKey(),BadMod.settings))).append("  ×"+e.getValue())));
        }else entries.stream().sorted(Comparator.comparing(Tracker.Entry::at).reversed()).forEach(e->lines.add(Component.empty().append(NameStyles.chest(e.chest())).append("  |  "+e.floor().replace("Master Catacombs - Floor ","Master floor ").replace("Catacombs - Floor ","Floor ")+"  |  "+(e.valuation()!=null&&e.valuation().complete()?BadModClient.money(e.valuation().profit()):"—")+(e.usedKey()?"  [key]":""))));
        offset=Math.min(offset,Math.max(0,lines.size()-1));
        layout(116+Math.max(1,Math.min(rows,lines.size()-offset))*24);
        button(lootTab?"Show purchases":"Show loot totals",left,top+52,170,()->{lootTab=!lootTab;offset=0;rebuildWidgets();});
        for(int i=offset;i<Math.min(lines.size(),offset+rows);i++)label(lines.get(i),left+8,top+86+(i-offset)*24);
        if(lines.isEmpty())label("No purchases",left+8,top+86);
        button("<",left+80,footerY,28,()->{offset=Math.max(0,offset-rows);rebuildWidgets();});button(">",left+112,footerY,28,()->{if(offset+rows<lines.size())offset+=rows;rebuildWidgets();});
    }
    private Optional<TreasureData.Run> selectedRun(){return BadMod.savedRuns.runs.stream().filter(r->r.id().equals(selectedRun)).findFirst();}
    private static String runTime(TreasureData.Run run){return java.time.format.DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(run.completed()));}
    private Component amount(SavedRuns.Estimate estimate){
        String text=estimate.value().complete()?(estimate.estimated()?"~":"")+BadModClient.money(estimate.value().profit()):"Unknown";
        int color=!estimate.value().complete()?0xBBBBBB:estimate.value().profit()>=BadMod.settings.minimumProfit?0x63E68A:0xFF6B7C;
        return Component.literal(text).withStyle(style->style.withColor(color));
    }
    private Component runProfit(TreasureData.Run run){
        var service=BadMod.savedRuns;
        if(service.paidCount(run)>=2)return Component.literal("Complete");
        var choice=service.choice(run,BadMod.valuation,BadMod.settings);
        if(choice.first()==null)return Component.literal(run.chests().stream().anyMatch(c->!service.paid(c)&&!service.estimate(run,c,service.paidCount(run)>0,BadMod.valuation,BadMod.settings).value().complete())?"Unknown":"Below minimum");
        var first=service.estimate(run,run.chests().get(choice.first()),service.paidCount(run)>0,BadMod.valuation,BadMod.settings);
        double profit=first.value().profit();boolean estimated=first.estimated();
        if(choice.second()!=null){var second=service.estimate(run,run.chests().get(choice.second()),true,BadMod.valuation,BadMod.settings);profit+=second.value().profit();estimated|=second.estimated();}
        return Component.literal((estimated?"~":"")+BadModClient.money(profit)).withStyle(style->style.withColor(0x63E68A));
    }
    private void savedList(){
        var service=BadMod.savedRuns;
        var rows=service.runs.stream().filter(r->!remainingOnly||(service.paidCount(r)<2&&r.chests().stream().anyMatch(c->!service.paid(c))))
            .filter(r->!specialOnly||r.chests().stream().anyMatch(c->!service.paid(c)&&service.distinguished(c,BadMod.settings))).toList();
        int count=Math.max(1,Math.min(8,(height-170)/24));offset=Math.min(offset,Math.max(0,rows.size()-1));
        layout(72+Math.max(1,Math.min(count,rows.size()-offset))*24);
        int w=(contentWidth-8)/2;
        button("Remaining: "+(remainingOnly?"Only":"All"),left,top,w,()->{remainingOnly=!remainingOnly;offset=0;rebuildWidgets();});
        button("Distinguished: "+(specialOnly?"Only":"All"),left+w+8,top,w,()->{specialOnly=!specialOnly;offset=0;rebuildWidgets();});
        for(int i=offset;i<Math.min(rows.size(),offset+count);i++){
            var run=rows.get(i);var text=Component.empty();
            if(run.chests().stream().anyMatch(c->!service.paid(c)&&service.distinguished(c,BadMod.settings)))text.append(Component.literal("* ").withStyle(style->style.withColor(0xBE85FF)));
            text.append(run.label()+" | "+runTime(run)+" | ").append(runProfit(run));
            button(text,left,top+30+(i-offset)*24,contentWidth,()->{selectedRun=run.id();go(Page.SAVED_RUN);});
        }
        if(rows.isEmpty())label("No saved runs",left,top+34);
        label(service.status,left,footerY-14);
        button("<",left+80,footerY,28,()->{offset=Math.max(0,offset-count);rebuildWidgets();});
        button(">",left+112,footerY,28,()->{if(offset+count<rows.size())offset+=count;rebuildWidgets();});
    }
    private void savedRun(){
        var selected=selectedRun();if(selected.isEmpty()){layout(70);label("Run unavailable",left,top);return;}
        var run=selected.get();var service=BadMod.savedRuns;var choice=service.choice(run,BadMod.valuation,BadMod.settings);
        layout(54+run.chests().size()*24);label(run.label()+" | "+runTime(run),left,top);
        for(int i=0;i<run.chests().size();i++){
            var chest=run.chests().get(i);boolean second=choice.first()!=null&&i!=choice.first()&&service.paidCount(run)==0;
            var estimate=service.estimate(run,chest,service.paidCount(run)>0||second,BadMod.valuation,BadMod.settings);
            var text=Component.empty();if(estimate.distinguished())text.append(Component.literal("* ").withStyle(style->style.withColor(0xBE85FF)));
            text.append(NameStyles.chest(chest.name())).append(" | ");
            if(service.paid(chest))text.append("Opened");else if(!estimate.available())text.append("Unavailable");else{
                text.append(amount(estimate));if(service.paidCount(run)>0||second)text.append(" +key");
                if(Objects.equals(choice.first(),i))text.append(" | Best");else if(Objects.equals(choice.second(),i))text.append(" | Second");
            }
            button(text,left,top+22+i*24,contentWidth,()->{selectedChest=chest.id();go(Page.SAVED_CHEST);});
        }
    }
    private void savedChest(){
        var run=selectedRun();if(run.isEmpty()){layout(70);label("Run unavailable",left,top);return;}
        var chest=run.get().chests().stream().filter(c->c.id().equals(selectedChest)).findFirst();
        if(chest.isEmpty()){layout(70);label("Chest unavailable",left,top);return;}
        var service=BadMod.savedRuns;var choice=service.choice(run.get(),BadMod.valuation,BadMod.settings);
        boolean second=choice.first()!=null&&!run.get().chests().get(choice.first()).id().equals(selectedChest)&&service.paidCount(run.get())==0;
        var estimate=service.estimate(run.get(),chest.get(),service.paidCount(run.get())>0||second,BadMod.valuation,BadMod.settings);
        var loot=chest.get().items().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList();
        layout(102+loot.size()*16);label(NameStyles.chest(chest.get().name()),left,top);
        int y=top+20;for(var entry:loot){label(Component.empty().append(NameStyles.item(BadMod.catalog.get(entry.getKey(),BadMod.settings))).append(" ×"+entry.getValue()),left,y);y+=16;}
        label("Cost: "+(Double.isFinite(estimate.value().coins())?(estimate.estimated()?"~":"")+BadModClient.money(estimate.value().coins()):"Unknown"),left,y+4);
        label(Component.literal("Profit: ").append(amount(estimate)),left,y+20);
        if(service.paidCount(run.get())>0||second)label("Key: "+BadModClient.money(estimate.value().keyCost()),left,y+36);
    }
    private static String mode(Settings.Mode mode){return mode==Settings.Mode.SELL_OFFER?"Sell offer":"Insta-sell";}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xAA101010);
        g.text(font,"bad mod",(width-font.width("bad mod"))/2,top-28,0xFFEEEEEE);
        if(page==Page.TRACKER){var entries=BadMod.tracker.entries();double net=entries.stream().filter(e->e.valuation()!=null&&e.valuation().complete()).mapToDouble(e->e.valuation().profit()).sum();
            int w=(contentWidth-16)/3;String[] titles={"Profit","Chests","Keys"};String[] values={BadModClient.money(net),String.valueOf(entries.size()),String.valueOf(entries.stream().filter(Tracker.Entry::usedKey).count())};
            for(int i=0;i<3;i++){int x=left+i*(w+8);g.fill(x,top,x+w,top+41,0x80181818);g.text(font,titles[i],x+7,top+7,0xFFBBBBBB);g.text(font,values[i],x+7,top+24,i==0?0xFF72E5A4:0xFFE4E9F4);}
        }
        for(var label:labels)g.text(font,net.minecraft.locale.Language.getInstance().getVisualOrder(font.substrByWidth(label.text(),contentWidth)),label.x(),label.y(),label.color());
        super.extractRenderState(g,mx,my,delta);
        String message=!notice.isEmpty()?notice:!BadMod.configError.isEmpty()?BadMod.configError:BadMod.tracker.error;
        if(!message.isEmpty())g.text(font,font.plainSubstrByWidth(message,contentWidth),left,height-42,0xFFFFCE82);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float delta){}
    @Override public boolean isPauseScreen(){return false;}
}
