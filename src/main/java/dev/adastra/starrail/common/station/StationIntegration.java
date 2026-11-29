package dev.adastra.starrail.common.station;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.structure.StructureService;
import dev.adastra.starrail.common.travel.ExpressData;
import earth.terrarium.adastra.common.handlers.SpaceStationHandler;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;

public final class StationIntegration {
    private record Pending(UUID player,ResourceKey<Level> dimension,ChunkPos station,BlockPos nativeOrigin,int width,int length,long queued) {}
    private static final java.util.Queue<Pending> PENDING=new java.util.concurrent.ConcurrentLinkedQueue<>();
    public static void nativePlacementSucceeded(ServerPlayer p,ServerLevel level,BlockPos origin,Vec3i size) {
        if(!level.dimension().location().toString().equals("ad_astra:earth_orbit"))return;
        if(!size.equals(new Vec3i(31,32,31))){StarRail.LOG.warn("Dock skipped: unrecognized native template dimensions {}",size);return;}
        PENDING.add(new Pending(p.getUUID(),level.dimension(),p.chunkPosition(),origin.immutable(),size.getX(),size.getZ(),level.getGameTime()));
    }
    public static void clear(){PENDING.clear();}
    public static int pendingCount(){return PENDING.size();}
    public static void tick(MinecraftServer server) {
        int count=PENDING.size();
        for(int i=0;i<count;i++) {
            Pending task=PENDING.poll();if(task==null)break;
            ServerLevel level=server.getLevel(task.dimension);if(level==null)continue;
            if(level.getGameTime()<=task.queued){PENDING.add(task);continue;}
            try{process(server,level,task);}
            catch(RuntimeException error){StarRail.LOG.error("Dock processing failed; native station remains untouched for {}",task.player,error);}
        }
    }
    private static void process(MinecraftServer server,ServerLevel level,Pending task){
            if(SpaceStationHandler.getOwnedSpaceStations(task.player,level).stream().noneMatch(s->s.position().equals(task.station)))return;
            ExpressData data=ExpressData.get(server);String key=task.player+"|"+task.dimension.location()+"|"+task.station.toLong();
            if(data.stations.contains(key))return;
            data.stations.putString(key,"attempted");data.flush(server);
            ServerPlayer player=server.getPlayerList().getPlayer(task.player);
            // A fixed edge attachment; never search a second position or replace station blocks.
            BlockPos dock=task.nativeOrigin.offset(task.width-2,19,task.length/2-3);
            try {
                if(player==null){data.stations.putString(key,"aborted:player_offline");data.flush(server);return;}
                var blueprint=dev.adastra.starrail.common.structure.Blueprint.load("dock");
                for(int cx=dock.getX()>>4;cx<=(dock.getX()+blueprint.x()-1)>>4;cx++)for(int cz=dock.getZ()>>4;cz<=(dock.getZ()+blueprint.z()-1)>>4;cz++)level.getChunk(cx,cz);
                StructureService.place(level,player,"dock",dock,Rotation.NONE,"dock:"+key,false);
                dev.adastra.starrail.common.train.TrainRig.place(level,dev.adastra.starrail.common.train.TrainRig.anchorFor(dock));
                data.stations.putString(key,"placed");data.flush(server);
                if(player!=null)ModContent.message(player,"空间站列车停靠区已生成");
            } catch(RuntimeException error) {
                data.stations.putString(key,"aborted");data.flush(server);
                if(player!=null)ModContent.message(player,"停靠区生成中止，原空间站已保留："+error.getMessage());
                StarRail.LOG.warn("Dock aborted for {}",key,error);
            }
    }
}
