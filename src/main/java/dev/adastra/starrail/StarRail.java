package dev.adastra.starrail;

import com.mojang.logging.LogUtils;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.protection.TrainRules;
import dev.adastra.starrail.common.station.StationIntegration;
import dev.adastra.starrail.common.dialogue.DialogueService;
import dev.adastra.starrail.common.dialogue.DialogueNetwork;
import dev.adastra.starrail.common.travel.TravelService;
import dev.adastra.starrail.common.structure.StructureService;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

@Mod(StarRail.ID)
public final class StarRail {
    public static final String ID = "adastra_starrail";
    public static final Logger LOG = LogUtils.getLogger();
    public static final ResourceKey<Level> TRAIN = ResourceKey.create(Registries.DIMENSION, id("astral_express"));
    public StarRail(IEventBus bus) {
        ModContent.register(bus);
        bus.addListener(DialogueNetwork::register);
        NeoForge.EVENT_BUS.register(TrainRules.class);
        NeoForge.EVENT_BUS.register(TravelService.class);
        NeoForge.EVENT_BUS.register(dev.adastra.starrail.common.train.TrainRig.class);
        NeoForge.EVENT_BUS.register(ModContent.class);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> StructureService.recover(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            StationIntegration.tick(event.getServer());
            DialogueService.tick(event.getServer());
            dev.adastra.starrail.testing.ServerChecks.tick(event.getServer());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            StationIntegration.clear(); DialogueService.clear(); TravelService.clear(); dev.adastra.starrail.common.npc.TrainScene.clear(event.getServer());
            dev.adastra.starrail.testing.ServerChecks.clear();
        });
    }
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }
}
