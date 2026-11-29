package dev.adastra.starrail.common.travel;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.npc.TrainScene;
import earth.terrarium.adastra.common.handlers.SpaceStationHandler;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class TravelService {
    private static final Map<UUID,Long> COOLDOWN=new HashMap<>();
    private static final Set<UUID> AUTHORIZED=new HashSet<>();
    private static final ResourceKey<Level> EARTH_ORBIT=ResourceKey.create(Registries.DIMENSION,ResourceLocation.fromNamespaceAndPath("ad_astra","earth_orbit"));
    public static boolean inTrain(net.minecraft.world.entity.Entity player) { return player.level().dimension().equals(StarRail.TRAIN); }
    public static void clear() { COOLDOWN.clear(); AUTHORIZED.clear(); }
    private static boolean lock(ServerPlayer player) {
        long now=player.server.overworld().getGameTime(); Long last=COOLDOWN.put(player.getUUID(),now);
        return last==null || now-last>=10;
    }
    public static void useDoor(ServerPlayer player,BlockPos position) {
        if (!player.level().getBlockState(position).is(ModContent.DOOR.get()) || player.distanceToSqr(position.getCenter())>64) return;
        useDoor(player);
    }
    /** Shared door transition: every door path (block or interaction proxy) ends up here. */
    public static void useDoor(ServerPlayer player) {
        if (!lock(player)) return;
        if (inTrain(player)) leave(player); else enter(player);
    }
    public static void enter(ServerPlayer player) {
        if (inTrain(player)) return;
        if (!TrainScene.ensure(player.server)) { ModContent.message(player,"列车场景尚未就绪，未改变你的状态"); return; }
        ExpressData data=ExpressData.get(player.server);
        String key=player.getUUID().toString();
        if (data.players.contains(key)) { ModContent.message(player,"存在待恢复的返回记录，请先使用管理员返回命令"); return; }
        CompoundTag snapshot=snapshot(player); data.players.put(key,snapshot); data.flush(player.server);
        try {
            player.stopRiding();
            if (!teleport(player,player.server.getLevel(StarRail.TRAIN),TrainScene.SAFE,180,0)) throw new IllegalStateException("传送失败");
            player.setGameMode(GameType.ADVENTURE);
        } catch (RuntimeException failure) {
            // A failed call may have moved the player; never discard its recovery snapshot in that case.
            if (!inTrain(player)) { data.players.remove(key); data.flush(player.server); }
            ModContent.message(player,"进入列车失败，来源记录已按实际位置保留"); StarRail.LOG.error("Train entry failed",failure);
        }
    }
    public static CompoundTag snapshot(ServerPlayer player) {
        CompoundTag tag=new CompoundTag(); tag.putInt("version",1); tag.putString("dimension",player.level().dimension().location().toString());
        tag.putDouble("x",player.getX());tag.putDouble("y",player.getY());tag.putDouble("z",player.getZ());
        tag.putFloat("yaw",player.getYRot());tag.putFloat("pitch",player.getXRot());tag.putInt("mode",player.gameMode.getGameModeForPlayer().getId());
        if (player.level().dimension().equals(EARTH_ORBIT)) {
            SpaceStationHandler.getOwnedSpaceStations(player.getUUID(),player.serverLevel()).stream()
                .filter(station->station.position().getChessboardDistance(player.chunkPosition())<=2).findFirst().ifPresent(station->{
                    tag.putLong("station",station.position().toLong()); tag.putString("owner",player.getUUID().toString());
                });
        }
        return tag;
    }
    public static void leave(ServerPlayer player) {
        ExpressData data=ExpressData.get(player.server); String key=player.getUUID().toString(); CompoundTag tag=data.players.getCompound(key);
        ServerLevel target=null; Vec3 position=null;
        if (!tag.isEmpty()) {
            ResourceLocation destination=ResourceLocation.tryParse(tag.getString("dimension"));
            target=destination==null?null:player.server.getLevel(ResourceKey.create(Registries.DIMENSION,destination));
            if (target!=null && !target.dimension().equals(StarRail.TRAIN)) {
                Vec3 original=new Vec3(tag.getDouble("x"),tag.getDouble("y"),tag.getDouble("z"));
                if (safe(target,original)) position=original;
                if (position==null && tag.contains("station") && player.getUUID().toString().equals(tag.getString("owner"))) {
                    long station=tag.getLong("station");
                    boolean owned=SpaceStationHandler.getOwnedSpaceStations(player.getUUID(),target).stream().anyMatch(s->s.position().toLong()==station);
                    if (owned) {
                        ChunkPos chunk=new ChunkPos(station);
                        // Fixed docking safe anchor; no scan into another player's station.
                        Vec3 anchor=new Vec3(chunk.getMiddleBlockX()+24,121,chunk.getMiddleBlockZ());
                        if (safe(target,anchor)) position=anchor;
                    }
                }
            }
        }
        if (position==null) { target=player.server.overworld(); position=fallback(target); }
        if (position==null) { ModContent.message(player,"没有找到安全返回点，保留来源记录，请联系管理员"); return; }
        GameType mode=tag.isEmpty()?GameType.SURVIVAL:GameType.byId(tag.getInt("mode"));
        try {
            player.stopRiding();
            if (!teleport(player,target,position,tag.getFloat("yaw"),tag.getFloat("pitch"))) throw new IllegalStateException("返回传送失败");
            player.setGameMode(mode); data.players.remove(key); data.flush(player.server);
        } catch (RuntimeException failure) { ModContent.message(player,"返回失败，已保留恢复记录");StarRail.LOG.error("Train return failed",failure); }
    }
    public static boolean safe(ServerLevel level,Vec3 position) {
        if (!Double.isFinite(position.x)||!Double.isFinite(position.y)||!Double.isFinite(position.z)) return false;
        BlockPos pos=BlockPos.containing(position);
        if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos) || level.isOutsideBuildHeight(pos.above())) return false;
        level.getChunkAt(pos);
        AABB box=new AABB(position.x-.3,position.y,position.z-.3,position.x+.3,position.y+1.8,position.z+.3);
        if (!level.noCollision(box) || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty()) return false;
        return level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
            && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
            && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
            && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
            && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.CACTUS);
    }
    private static Vec3 fallback(ServerLevel world) {
        BlockPos spawn=world.getSharedSpawnPos();
        for (int radius=0;radius<=16;radius++) for (int dx=-radius;dx<=radius;dx++) for (int dz=-radius;dz<=radius;dz++) {
            if (Math.max(Math.abs(dx),Math.abs(dz))!=radius) continue;
            world.getChunkAt(spawn.offset(dx,0,dz));
            BlockPos pos=world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,spawn.offset(dx,0,dz));
            Vec3 candidate=Vec3.atBottomCenterOf(pos);
            if (safe(world,candidate)) return candidate;
        }
        return null;
    }
    private static boolean teleport(ServerPlayer p,ServerLevel world,Vec3 pos,float yaw,float pitch) {
        if (world==null) return false;
        AUTHORIZED.add(p.getUUID());
        try { p.teleportTo(world,pos.x,pos.y,pos.z,yaw,pitch);p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;return p.level()==world; }
        finally { AUTHORIZED.remove(p.getUUID()); }
    }
    @SubscribeEvent public static void travel(EntityTravelToDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || AUTHORIZED.contains(p.getUUID())) return;
        if (inTrain(p) && !p.hasPermissions(2)) { event.setCanceled(true); return; }
        if (event.getDimension().equals(StarRail.TRAIN) && !inTrain(p)) {
            if (!TrainScene.ensure(p.server)) {event.setCanceled(true);return;}
            ExpressData data=ExpressData.get(p.server);String key=p.getUUID().toString();
            if (!data.players.contains(key)) {data.players.put(key,snapshot(p));data.flush(p.server);}
        }
    }
    @SubscribeEvent public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || AUTHORIZED.contains(p.getUUID())) return;
        if (event.getFrom().equals(StarRail.TRAIN) && !inTrain(p)) {
            if (!p.hasPermissions(2)) { teleport(p,p.server.getLevel(StarRail.TRAIN),TrainScene.SAFE,180,0); return; }
            restoreAfterExternalExit(p);
        }
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !inTrain(p)) restoreAfterExternalExit(p);
    }
    private static void restoreAfterExternalExit(ServerPlayer p) {
        ExpressData data=ExpressData.get(p.server);String key=p.getUUID().toString();
        if (data.players.contains(key)) {p.setGameMode(GameType.byId(data.players.getCompound(key).getInt("mode")));data.players.remove(key);data.flush(p.server);}
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !inTrain(p)) return;
        if (!TrainScene.ensure(p.server)) {leave(p);return;}
        ExpressData data=ExpressData.get(p.server);String key=p.getUUID().toString();
        if (!data.players.contains(key)) {
            CompoundTag recovery=new CompoundTag();recovery.putInt("version",1);recovery.putInt("mode",p.gameMode.getGameModeForPlayer().getId());recovery.putString("dimension","minecraft:overworld");
            BlockPos spawn=p.server.overworld().getSharedSpawnPos();recovery.putDouble("x",spawn.getX()+.5);recovery.putDouble("y",spawn.getY());recovery.putDouble("z",spawn.getZ()+.5);
            data.players.put(key,recovery);data.flush(p.server);
        }
        if (p.gameMode.getGameModeForPlayer()!=GameType.ADVENTURE) p.setGameMode(GameType.ADVENTURE);
        if (!TrainScene.INSIDE.contains(p.getBoundingBox().minX,p.getBoundingBox().minY,p.getBoundingBox().minZ)
            || !TrainScene.INSIDE.contains(p.getBoundingBox().maxX,p.getBoundingBox().maxY,p.getBoundingBox().maxZ)) {
            p.stopRiding();teleport(p,p.serverLevel(),TrainScene.SAFE,180,0);
        }
        p.fallDistance=0;p.clearFire();p.setAirSupply(p.getMaxAirSupply());
    }
}
