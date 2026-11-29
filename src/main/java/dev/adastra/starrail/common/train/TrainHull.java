package dev.adastra.starrail.common.train;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * The render anchor for the baked train mesh. Collision lives on the {@link TrainCollider} slabs: this
 * entity spans 49 blocks, so as a collider it would only be found in the section it is anchored in.
 */
public final class TrainHull extends Entity {
    public TrainHull(EntityType<? extends TrainHull> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setInvulnerable(true);
        noPhysics = false;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    /** Right-click must reach the door proxy behind it, never this box. */
    @Override public boolean isPickable() { return false; }

    @Override public boolean canBeCollidedWith() { return false; }

    @Override public boolean isPushable() { return false; }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }

    /** The model is longer than it is wide, which EntityDimensions cannot express. */
    @Override protected AABB makeBoundingBox() { return TrainModel.hull().move(position()); }

    @Override public void refreshDimensions() {}
}
