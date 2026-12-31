package com.stormlab.tornado.client;

import com.stormlab.tornado.Tornado;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.Locale;

/** A lightweight storm map opened by the Storm Map item. */
public class StormMapScreen extends Screen {
    public StormMapScreen() { super(Component.translatable("screen.tornadomod.storm_map")); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        int size = Math.min(width - 24, height - 74), left=(width-size)/2, top=(height-size)/2+10;
        g.fill(0,0,width,height,0xD90A1017);
        g.fill(left-5,top-5,left+size+5,top+size+5,0xFF18232A);
        g.fill(left,top,left+size,top+size,0xFF6D8581);
        int cell=Math.max(8,size/16);
        for(int x=0;x<=size;x+=cell) g.fill(left+x,top,left+x+1,top+size,0x22344B4B);
        for(int y=0;y<=size;y+=cell) g.fill(left,top+y,left+size,top+y+1,0x22344B4B);
        int cx=left+size/2, cy=top+size/2;
        for(int r=size/6;r<size/2;r+=size/6) { g.fill(cx-r,cy-1,cx+r+1,cy+1,0x6638E4D1); g.fill(cx-1,cy-r,cx+1,cy+r+1,0x6638E4D1); }
        for(Tornado t:ClientState.list) {
            double dx=t.x-mc.player.getX(), dz=t.z-mc.player.getZ(), scale=size/1000.0;
            int x=(int)(cx+dx*scale), y=(int)(cy+dz*scale);
            if(x<left+5||x>left+size-5||y<top+5||y>top+size-5) continue;
            int s=3+t.ef;
            g.fill(x-s,y-s,x+s+1,y+s+1,0xB0000000);
            g.fill(x-s+1,y-s+1,x+s,y+s, t.rain ? 0xFFFF5D72 : 0xFFFFC857);
            g.fill(x-1,y-1,x+2,y+2,0xFFFFFFFF);
        }
        g.fill(cx-3,cy-3,cx+4,cy+4,0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.tornadomod.storm_map"), width/2, top-22, 0xFFE8F6FF);
        g.drawCenteredString(font, Component.translatable("screen.tornadomod.close"), width/2, top+size+13, 0xFFB7C9D4);
        g.drawString(font, Component.translatable("screen.tornadomod.map_range"), left+8, top+8, 0xFFD9EEEE, true);
    }
}
