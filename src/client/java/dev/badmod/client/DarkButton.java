package dev.badmod.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
public final class DarkButton extends Button {
    public DarkButton(int x,int y,int width,int height,Component text,OnPress onPress){super(x,y,width,height,text,onPress,DEFAULT_NARRATION);}
    @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta){
        int x=getX(),y=getY(),w=getWidth(),h=getHeight();
        g.fill(x,y,x+w,y+h,isHoveredOrFocused()?0xCC404040:0xA0202020);
        g.outline(x,y,w,h,isHoveredOrFocused()?0xFF999999:0x60555555);
        extractDefaultLabel(g.textRendererForWidget(this,GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }
}
