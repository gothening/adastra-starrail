package dev.adastra.starrail.common.npc;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.structure.*;
import dev.adastra.starrail.common.travel.ExpressData;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.*;

public final class TrainScene {
    public static final BlockPos ORIGIN=new BlockPos(0,64,0);
    public static final Vec3 SAFE=new Vec3(8.5,65,3.5);
    public static final AABB INSIDE=new AABB(1,65,1,16,70,56);
    public static final String[] IDS={"himeko","welt","march_7th","dan_heng","pom_pom"};
    public static final String[] NAMES={"姬子","瓦尔特","三月七","丹恒","帕姆"};
    private static final Vec3[] ANCHORS={new Vec3(4.5,65,13.5),new Vec3(12.5,65,14.5),new Vec3(4.5,65,27.5),new Vec3(12.5,65,40.5),new Vec3(8.5,65,7.5)};
    private static final Map<MinecraftServer,Long> LOADED_AT=new WeakHashMap<>();
    private static final Map<MinecraftServer,Long> NPC_CHECK=new WeakHashMap<>();
    private static final Map<MinecraftServer,Long> RETRY_AT=new WeakHashMap<>();
    public static void clear(MinecraftServer server){LOADED_AT.remove(server);NPC_CHECK.remove(server);RETRY_AT.remove(server);}
    public static boolean ensure(MinecraftServer server) {
        ServerLevel level=server.getLevel(StarRail.TRAIN);if(level==null)return false;
        long now=level.getGameTime();
        if(now<RETRY_AT.getOrDefault(server,0L))return false;
        ExpressData data=ExpressData.get(server);
        if(!LOADED_AT.containsKey(server)){
            for(int cx=0;cx<=1;cx++)for(int cz=0;cz<=3;cz++){level.setChunkForced(cx,cz,true);level.getChunk(cx,cz);}
            LOADED_AT.put(server,now);
        }
        if(!data.instances.contains("shared_train_v1")) {
            try {StructureService.place(level,null,"train",ORIGIN,Rotation.NONE,"shared_train_v1",false);}
            catch(RuntimeException error){RETRY_AT.put(server,now+200);StarRail.LOG.error("Shared train generation failed; original world preserved",error);return false;}
        }
        // Allow persistent entities in forced chunks to finish loading before checking deterministic UUIDs.
        if(now<LOADED_AT.get(server)+20 || now<NPC_CHECK.getOrDefault(server,0L))return true;
        NPC_CHECK.put(server,now+1200);
        for(int i=0;i<IDS.length;i++) {
            UUID uuid=UUID.nameUUIDFromBytes((StarRail.ID+":"+IDS[i]).getBytes(StandardCharsets.UTF_8));
            if(level.getEntity(uuid)!=null)continue;
            ExpressNpc npc=ModContent.NPC.get().create(level);if(npc==null)continue;
            npc.setUUID(uuid);npc.initialize(i,ANCHORS[i],i%2==0?-90:90);npc.setCustomName(Component.literal(NAMES[i]));npc.setCustomNameVisible(true);level.addFreshEntity(npc);
        }
        return true;
    }
}
