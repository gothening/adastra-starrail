package dev.adastra.starrail.client;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.client.render.*;
import dev.adastra.starrail.client.screen.ExpressDialogueScreen;
import dev.adastra.starrail.common.dialogue.DialogueNetwork;
import dev.adastra.starrail.common.registry.ModContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value=StarRail.ID,dist=Dist.CLIENT)
public final class ClientSetup {
    public ClientSetup(IEventBus bus) {
        DialogueNetwork.clientHandler=ExpressDialogueScreen::show;
        bus.addListener((EntityRenderersEvent.RegisterRenderers event)->event.registerEntityRenderer(ModContent.NPC.get(),NpcRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event)->event.registerEntityRenderer(ModContent.HULL.get(),TrainHullRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterRenderers event)->event.registerEntityRenderer(ModContent.COLLIDER.get(),net.minecraft.client.renderer.entity.NoopRenderer::new));
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions event)->{for(int role=0;role<5;role++){int variant=role;event.registerLayerDefinition(NpcModel.layer(role),()->NpcModel.geometry(variant));}});
        bus.addListener((RegisterDimensionSpecialEffectsEvent event)->event.register(StarRail.id("astral_express"),new SpaceSky()));
        NeoForge.EVENT_BUS.addListener(SpaceSky::render);
    }
}
