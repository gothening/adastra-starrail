package dev.adastra.starrail.common.train;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.travel.TravelService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Spawns the train hull + its door proxy once per dock and routes the door click to travel. */
public final class TrainRig {
    /** Public so tests can assert the proxy exists without duplicating the literal. */
    public static final String DOOR_TAG = "adastra_starrail_train_door";
    /** Reach is checked again on the server; the client's ray result is not trusted. */
    private static final double DOOR_REACH_SQR = 16.0;

    /** Dock-local point the hull is anchored on: the boarding pad edge of dock.json v5. */
    public static Vec3 anchorFor(net.minecraft.core.BlockPos dock) {
        return new Vec3(dock.getX() + TrainModel.ANCHOR_X, dock.getY() + TrainModel.ANCHOR_Y,
                dock.getZ() + TrainModel.ANCHOR_Z);
    }

    /** Drops the hull, the door proxy and every collider slab so a dock rebuild starts clean. */
    public static void clear(ServerLevel level, Vec3 anchor) {
        AABB hull = TrainModel.hull();
        double centreX = anchor.x + (hull.minX + hull.maxX) / 2.0;
        double centreY = anchor.y + (hull.minY + hull.maxY) / 2.0;
        int firstSection = (int) Math.floor(anchor.z + hull.minZ) >> 4;
        int lastSection = (int) Math.floor(anchor.z + hull.maxZ - 1.0E-4) >> 4;
        for (int section = firstSection; section <= lastSection; section++) {
            net.minecraft.world.entity.Entity collider =
                    level.getEntity(id(level, new Vec3(centreX, centreY, (section << 4) + 8.0), "collider"));
            if (collider != null) collider.discard();
        }
        for (String kind : new String[]{"hull", "door"}) {
            net.minecraft.world.entity.Entity entity = level.getEntity(id(level, anchor, kind));
            if (entity != null) entity.discard();
        }
    }

    public static void place(ServerLevel level, Vec3 anchor) {
        UUID hullId = id(level, anchor, "hull");
        if (level.getEntity(hullId) == null) {
            TrainHull hull = ModContent.HULL.get().create(level);
            if (hull != null) {
                hull.setUUID(hullId);
                hull.moveTo(anchor.x, anchor.y, anchor.z, 0.0F, 0.0F);
                level.addFreshEntity(hull);
            }
        }
        UUID doorId = id(level, anchor, "door");
        if (level.getEntity(doorId) == null) {
            Interaction door = (Interaction) EntityType.INTERACTION.create(level);
            if (door != null) {
                door.setUUID(doorId);
                // private fields on Interaction: width/height/response only come in through NBT.
                CompoundTag data = new CompoundTag();
                data.putFloat("width", (float) TrainModel.doorWidth());
                data.putFloat("height", (float) TrainModel.doorHeight());
                data.putBoolean("response", true);
                door.load(data);
                AABB box = TrainModel.door();
                door.moveTo(anchor.x + (box.minX + box.maxX) / 2.0, anchor.y + box.minY,
                        anchor.z + (box.minZ + box.maxZ) / 2.0, 0.0F, 0.0F);
                door.setNoGravity(true);
                door.setInvulnerable(true);
                door.addTag(DOOR_TAG);
                level.addFreshEntity(door);
            }
        }
        // One collider per chunk section the body spans: an entity is only looked up in the section that
        // holds its position, so a single long box left everything past the anchor section walk-through.
        AABB hull = TrainModel.hull();
        double centreX = anchor.x + (hull.minX + hull.maxX) / 2.0;
        double centreY = anchor.y + (hull.minY + hull.maxY) / 2.0;
        int firstSection = (int) Math.floor(anchor.z + hull.minZ) >> 4;
        int lastSection = (int) Math.floor(anchor.z + hull.maxZ - 1.0E-4) >> 4;
        for (int section = firstSection; section <= lastSection; section++) {
            Vec3 centre = new Vec3(centreX, centreY, (section << 4) + 8.0);
            UUID colliderId = id(level, centre, "collider");
            if (level.getEntity(colliderId) != null) continue;
            TrainCollider collider = ModContent.COLLIDER.get().create(level);
            if (collider == null) continue;
            collider.setUUID(colliderId);
            collider.moveTo(centre.x, centre.y, centre.z, 0.0F, 0.0F);
            level.addFreshEntity(collider);
        }
    }

    private static UUID id(ServerLevel level, Vec3 anchor, String kind) {        String key = StarRail.ID + ":train:" + kind + ":" + level.dimension().location() + ":"
                + anchor.x + ":" + anchor.y + ":" + anchor.z;
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Interaction door) || !door.getTags().contains(DOOR_TAG)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.distanceToSqr(door) > DOOR_REACH_SQR) return;
        TravelService.useDoor(player);
    }
}
