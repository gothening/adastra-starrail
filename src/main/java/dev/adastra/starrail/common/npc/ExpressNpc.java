package dev.adastra.starrail.common.npc;

import dev.adastra.starrail.common.dialogue.DialogueService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ExpressNpc extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE=SynchedEntityData.defineId(ExpressNpc.class,EntityDataSerializers.INT);
    private Vec3 anchor;
    private float anchorYaw;
    public ExpressNpc(EntityType<? extends PathfinderMob> type,Level level) {super(type,level);setNoAi(true);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes() {return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,20).add(Attributes.MOVEMENT_SPEED,0).add(Attributes.KNOCKBACK_RESISTANCE,1);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {super.defineSynchedData(builder);builder.define(ROLE,0);}
    public int role() {return entityData.get(ROLE);}
    @Override public EntityDimensions getDefaultDimensions(Pose pose){return role()==4?EntityDimensions.scalable(.5f,1.5f):EntityDimensions.scalable(.65f,1.9f);}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor){super.onSyncedDataUpdated(accessor);if(accessor.equals(ROLE))refreshDimensions();}
    public void initialize(int role,Vec3 position,float yaw) {entityData.set(ROLE,role);anchor=position;anchorYaw=yaw;moveTo(position.x,position.y,position.z,yaw,0);}
    @Override public void addAdditionalSaveData(CompoundTag tag) {super.addAdditionalSaveData(tag);tag.putInt("Role",role());tag.putFloat("AnchorYaw",anchorYaw);if(anchor!=null){tag.putDouble("AnchorX",anchor.x);tag.putDouble("AnchorY",anchor.y);tag.putDouble("AnchorZ",anchor.z);}}
    @Override public void readAdditionalSaveData(CompoundTag tag) {super.readAdditionalSaveData(tag);entityData.set(ROLE,Math.max(0,Math.min(4,tag.getInt("Role"))));anchorYaw=tag.getFloat("AnchorYaw");anchor=tag.contains("AnchorX")?new Vec3(tag.getDouble("AnchorX"),tag.getDouble("AnchorY"),tag.getDouble("AnchorZ")):position();setNoAi(true);}
    @Override public void tick() {super.tick();if(!level().isClientSide && anchor!=null){setPos(anchor);setYRot(anchorYaw);yBodyRot=anchorYaw;yHeadRot=anchorYaw;setDeltaMovement(Vec3.ZERO);clearFire();}}
    @Override public boolean hurt(DamageSource source,float amount) {return false;}
    @Override public boolean isInvulnerableTo(DamageSource source) {return true;}
    @Override public boolean isPushable() {return false;}
    @Override public boolean canBeCollidedWith() {return true;}
    @Override public boolean removeWhenFarAway(double distance) {return false;}
    @Override protected InteractionResult mobInteract(Player player,InteractionHand hand) {
        if(player instanceof ServerPlayer server && hand==InteractionHand.MAIN_HAND) DialogueService.open(server,this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
}
