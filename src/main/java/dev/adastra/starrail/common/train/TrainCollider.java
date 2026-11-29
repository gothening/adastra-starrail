package dev.adastra.starrail.common.train;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Collision slab for one 16-block section of the train body. {@link TrainHull} alone cannot do this:
 * an entity is registered in the section holding its position, so a single 49-block box only collides
 * for players standing in the anchor section. One slab per section keeps every part of the hull solid.
 *
 * <p>Every slab uses the same box relative to its own centre, so nothing has to be synced to clients.
 * Adjacent slabs overlap harmlessly — they are all solid, and the hull mesh is inside them.
 */
public final class TrainCollider extends Entity {
    private static final AABB BOX;
    static {
        AABB hull = TrainModel.hull();
        double cx = (hull.minX + hull.maxX) / 2.0, cy = (hull.minY + hull.maxY) / 2.0;
        BOX = new AABB(hull.minX - cx, hull.minY - cy, -8.0, hull.maxX - cx, hull.maxY - cy, 8.0);
    }

    /** Distance between neighbouring slab centres: one chunk section. */
    public static final double SECTION = 16.0;

    public TrainCollider(EntityType<? extends TrainCollider> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        noPhysics = false;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override public boolean isPickable() { return false; }

    @Override public boolean canBeCollidedWith() { return true; }

    @Override public boolean isPushable() { return false; }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }

    @Override protected AABB makeBoundingBox() { return BOX.move(position()); }

    @Override public void refreshDimensions() {}
}
