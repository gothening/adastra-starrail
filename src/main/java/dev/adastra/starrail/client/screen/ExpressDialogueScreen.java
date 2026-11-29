package dev.adastra.starrail.client.screen;

import dev.adastra.starrail.common.dialogue.DialogueNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import top.yourzi.dialog.DialogManager;
import top.yourzi.dialog.model.*;
import top.yourzi.dialog.ui.OptionButton;

/** Reuses VNDialog's parsed models and native option widget; all progression is server-owned. */
public final class ExpressDialogueScreen extends Screen {
    private final DialogueNetwork.Open packet;
    private final DialogEntry entry;
    private boolean sent;
    private static final WidgetSprites SPRITES=new WidgetSprites(ResourceLocation.fromNamespaceAndPath("dialog","widget/button"),ResourceLocation.fromNamespaceAndPath("dialog","widget/button_disabled"),ResourceLocation.fromNamespaceAndPath("dialog","widget/button_highlighted"));
    private ExpressDialogueScreen(DialogueNetwork.Open packet) {
        super(Component.literal("星穹列车"));this.packet=packet;
        entry=DialogManager.GSON.fromJson(packet.json(),DialogSequence.class).findEntryById(packet.entry());
    }
    public static void show(DialogueNetwork.Open packet) {
        if(packet.json().isEmpty()){if(Minecraft.getInstance().screen instanceof ExpressDialogueScreen)Minecraft.getInstance().setScreen(null);return;}
        Minecraft.getInstance().setScreen(new ExpressDialogueScreen(packet));
    }
    @Override protected void init() {
        if(entry==null){onClose();return;}
        int buttonWidth=Math.min(340,width-40),x=(width-buttonWidth)/2;
        DialogOption[] options=entry.getOptions();
        int count=entry.hasOptions()?options.length:1;
        for(int i=0;i<count;i++) {
            int option=i;
            Component text=entry.hasOptions()?options[i].getText(minecraft.level.registryAccess(),minecraft.player.getName().getString()):Component.literal("继续");
            addRenderableWidget(new OptionButton(x,height-75-(count-i-1)*26,buttonWidth,22,SPRITES,b->choose(option),text));
        }
    }
    private void choose(int option) {
        if(sent)return;sent=true;children().forEach(child->{if(child instanceof net.minecraft.client.gui.components.AbstractWidget widget)widget.active=false;});
        PacketDistributor.sendToServer(new DialogueNetwork.Choice(packet.token(),packet.npc(),packet.entry(),option));
    }
    @Override public void onClose(){if(!sent)choose(-1);super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int mouseX,int mouseY,float partialTick) {
        super.renderBackground(g,mouseX,mouseY,partialTick);
        g.fillGradient(0,0,width,height,0x10060812,0xc00a101d);
        int top=Math.max(20,height-240);
        g.fill(20,top,width-20,height-25,0xe6101725);g.fill(20,top,width-20,top+2,0xffd7ba78);
        if(entry!=null && minecraft.level!=null && minecraft.player!=null) {
            var registries=minecraft.level.registryAccess();String name=minecraft.player.getName().getString();
            g.drawString(font,entry.getSpeaker(registries,name),36,top+14,0xffedca83,false);
            int y=top+35;
            for(var line:font.split(entry.getText(registries,name),width-80)){g.drawString(font,line,36,y,0xfff2eee4,false);y+=12;}
        }
    }
}
