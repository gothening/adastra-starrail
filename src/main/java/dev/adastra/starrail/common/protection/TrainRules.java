package dev.adastra.starrail.common.protection;

import dev.adastra.starrail.common.npc.ExpressNpc;
import dev.adastra.starrail.common.travel.TravelService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.CommandEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

public final class TrainRules {
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void damage(LivingIncomingDamageEvent event) {
        if (TravelService.inTrain(event.getEntity()) || event.getEntity() instanceof ExpressNpc) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(LivingDeathEvent event) {
        if (TravelService.inTrain(event.getEntity()) || event.getEntity() instanceof ExpressNpc) {event.setCanceled(true);event.getEntity().setHealth(event.getEntity().getMaxHealth());}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void breaking(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level && level.dimension().equals(dev.adastra.starrail.StarRail.TRAIN)) event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void placing(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level && level.dimension().equals(dev.adastra.starrail.StarRail.TRAIN)) event.setCanceled(true);
    }
    @SubscribeEvent public static void fluid(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof net.minecraft.world.level.Level level && level.dimension().equals(dev.adastra.starrail.StarRail.TRAIN)) event.setCanceled(true);
    }
    @SubscribeEvent public static void explosion(ExplosionEvent.Start event) {
        if (event.getLevel().dimension().equals(dev.adastra.starrail.StarRail.TRAIN)) event.setCanceled(true);
    }
    @SubscribeEvent public static void explosionEntities(ExplosionEvent.Detonate event) {
        if (event.getLevel().dimension().equals(dev.adastra.starrail.StarRail.TRAIN)) {event.getAffectedBlocks().clear();event.getAffectedEntities().clear();}
    }
    @SubscribeEvent public static void griefing(net.neoforged.neoforge.event.entity.EntityMobGriefingEvent event) {
        if (TravelService.inTrain(event.getEntity())) event.setCanGrief(false);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void blockInteraction(PlayerInteractEvent.RightClickBlock event) {
        if (!TravelService.inTrain(event.getEntity())) return;
        var block=event.getLevel().getBlockState(event.getPos());
        boolean nativeWaystone=net.neoforged.fml.ModList.get().isLoaded("waystones") && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString().equals("waystones:waystone");
        if (!nativeWaystone && !block.is(dev.adastra.starrail.common.registry.ModContent.DOOR.get()) && !block.is(dev.adastra.starrail.common.registry.ModContent.SOFA.get())) event.setCanceled(true);
    }
    @SubscribeEvent public static void itemUse(PlayerInteractEvent.RightClickItem event) {
        if (TravelService.inTrain(event.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void seats(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ArmorStand stand && !stand.level().isClientSide && stand.getTags().contains("express_seat")
            && stand.tickCount>5 && (!stand.isVehicle() || !stand.level().getBlockState(stand.blockPosition()).is(dev.adastra.starrail.common.registry.ModContent.SOFA.get()))) stand.discard();
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void command(CommandEvent event) {
        var source=event.getParseResults().getContext().getSource();
        ServerPlayer player=source.getPlayer();
        // Guard the pinned VNDialog 1.0.6 command path through a public NeoForge event.
        // The packet elevates CommandSourceStack permissions, but does not change real player permissions.
        if (player!=null && !player.hasPermissions(2) && StackWalker.getInstance().walk(frames->frames.anyMatch(frame->
            frame.getClassName().equals("top.yourzi.dialog.network.ExecuteServerCommandPacket")))) {
            event.setCanceled(true);
        }
    }
}
