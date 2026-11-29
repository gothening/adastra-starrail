package dev.adastra.starrail.testing;

import com.mojang.authlib.GameProfile;
import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.npc.*;
import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.structure.*;
import dev.adastra.starrail.common.travel.*;
import earth.terrarium.adastra.api.systems.GravityApi;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import top.yourzi.dialog.DialogManager;
import top.yourzi.dialog.model.DialogSequence;
import top.yourzi.dialog.network.ExecuteServerCommandPacket;

/** Opt-in server smoke checks. NEVER runs unless -Dadastra_starrail.testMode=true. */
public final class ServerChecks {
    private static long started=-1;
    private static boolean ran;
    private static boolean finished;
    private static int passed,failed;
    private static int testOffset;
    private record NativeFixture(FakePlayer player,net.minecraft.world.level.ChunkPos chunk,BlockPos origin,boolean conflict,boolean old){}
    private static final List<NativeFixture> FIXTURES=new ArrayList<>();
    public static void clear(){started=-1;ran=finished=false;passed=failed=0;FIXTURES.clear();}
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    private static void test(String name,Runnable body){
        try{body.run();passed++;StarRail.LOG.info("SERVER_TEST PASS {}",name);}
        catch(Throwable failure){failed++;StarRail.LOG.error("SERVER_TEST FAIL "+name,failure);}
    }
    public static void tick(MinecraftServer server){
        if(!Boolean.getBoolean("adastra_starrail.testMode")||finished)return;
        long now=server.overworld().getGameTime();if(started<0)started=now;
        if(ran){if(now-started>=100){finishNative(server);finished=true;StarRail.LOG.info("SERVER_TEST RESULT passed={} failed={} waystones={}",passed,failed,net.neoforged.fml.ModList.get().isLoaded("waystones"));if(Boolean.getBoolean("adastra_starrail.stopAfterTests"))server.halt(false);}return;}
        if(now-started==20)TrainScene.ensure(server);
        if(now-started<60)return;
        ran=true;run(server);
    }
    private static void run(MinecraftServer server){
        ExpressData runData=ExpressData.get(server);
        int runs=Math.max(runData.stations.contains("test:restart_marker")?1:0,runData.stations.getInt("test:runs"));testOffset=runs*4096;
        runData.stations.putInt("test:runs",runs+1);runData.flush(server);
        ServerLevel train=server.getLevel(StarRail.TRAIN);
        test("dimension and shared structure",()->{check(train!=null,"missing dimension");check(TrainScene.ensure(server),"scene generation failed");check(train.getBlockState(new BlockPos(8,65,0)).is(ModContent.DOOR.get()),"missing same-door return");});
        if(train==null)return;
        test("normal Ad Astra gravity",()->check(Math.abs(GravityApi.API.getGravity(train)-1f)<.0001,"incorrect gravity"));
        test("five fixed NPCs with stable UUIDs and no duplicates",()->{
            check(TrainScene.ensure(server),"scene unavailable");check(TrainScene.ensure(server),"idempotence failed");
            var npcs=train.getEntitiesOfClass(ExpressNpc.class,TrainScene.INSIDE.inflate(2));
            check(npcs.size()==5,"NPC count: "+npcs.size());Set<Integer> roles=new HashSet<>();for(var npc:npcs){roles.add(npc.role());check(npc.canBeCollidedWith(),"no collision");float hp=npc.getHealth();check(!npc.hurt(train.damageSources().fellOutOfWorld(),Float.MAX_VALUE)&&npc.getHealth()==hp,"NPC took damage");}check(roles.size()==5,"duplicate role");
        });
        test("train damage immunity including bypass damage; overworld unchanged",()->{
            Cow cow=new Cow(EntityType.COW,train);cow.setPos(TrainScene.SAFE);float hp=cow.getHealth();
            for(var damage:List.of(train.damageSources().fellOutOfWorld(),train.damageSources().genericKill(),train.damageSources().fall(),train.damageSources().lava(),train.damageSources().inWall())){cow.hurt(damage,1000);check(cow.getHealth()==hp&&cow.isAlive(),"damage escaped protection");}
            Cow outside=new Cow(EntityType.COW,server.overworld());float original=outside.getHealth();outside.hurt(server.overworld().damageSources().generic(),1);check(outside.getHealth()<original,"protection leaked outside train");
        });
        test("Adventure correction and server boundary recovery (FakePlayer)",()->{
            FakePlayer fake=new FakePlayer(train,new GameProfile(UUID.randomUUID(),"BoundaryProbe"));
            attachConnection(fake);
            fake.setGameMode(GameType.CREATIVE);fake.setPos(10000,200,10000);
            TravelService.tick(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(fake));
            check(fake.gameMode.getGameModeForPlayer()==GameType.ADVENTURE,"mode not locked");check(fake.position().distanceTo(TrainScene.SAFE)<1,"boundary not recovered");
            ExpressData data=ExpressData.get(server);data.players.remove(fake.getUUID().toString());data.flush(server);
        });
        test("VNDialog actual parser and branch lookup, five graphs",()->{
            for(String id:TrainScene.IDS){
                try(var input=Objects.requireNonNull(ServerChecks.class.getResourceAsStream("/data/dialog/dialogs/express_"+id+".json"));var reader=new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)){
                    DialogSequence sequence=DialogManager.GSON.fromJson(reader,DialogSequence.class);
                    check(sequence.getFirstEntry().getOptions().length==4,"wrong option schema");
                    for(var option:sequence.getFirstEntry().getOptions())check(sequence.findEntryById(option.getTargetId())!=null,"invalid target");
                }catch(java.io.IOException error){throw new RuntimeException(error);}
            }
        });
        test("VNDialog native command packet cannot elevate a non-operator",()->{
            FakePlayer fake=new FakePlayer(server.overworld(),new GameProfile(UUID.randomUUID(),"PermissionProbe"));
            check(!fake.hasPermissions(2),"test identity unexpectedly operator");
            long time=server.overworld().getDayTime();
            IPayloadContext context=(IPayloadContext)Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),new Class<?>[]{IPayloadContext.class},(proxy,method,args)->{
                if(method.getName().equals("player"))return fake;
                if(method.getName().equals("enqueueWork")){((Runnable)args[0]).run();return CompletableFuture.completedFuture(null);}
                throw new UnsupportedOperationException(method.getName());
            });
            ExecuteServerCommandPacket.handleServer(new ExecuteServerCommandPacket("time set "+((time+6000)%24000)),context);
            check(server.overworld().getDayTime()==time,"native packet executed elevated command");
        });
        test("two isolated dialogue sessions reject forged IDs, options and replay",()->{
            var npc=train.getEntitiesOfClass(ExpressNpc.class,TrainScene.INSIDE).stream().filter(n->n.role()==0).findFirst().orElseThrow();
            FakePlayer a=new FakePlayer(train,new GameProfile(UUID.randomUUID(),"DialogProbeA"));FakePlayer b=new FakePlayer(train,new GameProfile(UUID.randomUUID(),"DialogProbeB"));
            a.setPos(npc.position().add(2,0,0));b.setPos(npc.position().add(3,0,0));
            try{
                dev.adastra.starrail.common.dialogue.DialogueService.open(a,npc);dev.adastra.starrail.common.dialogue.DialogueService.open(b,npc);
                var sessions=dialogueSessions();Object original=sessions.get(a.getUUID()),other=sessions.get(b.getUUID());
                check(original!=null&&other!=null&&original!=other,"sessions shared or failed to open");
                UUID token=token(original);
                var service=dev.adastra.starrail.common.dialogue.DialogueService.class;
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,new dev.adastra.starrail.common.dialogue.DialogueNetwork.Choice(token(other),npc.getUUID(),"start",0));
                check(sessions.get(a.getUUID())==original,"another player's token accepted");
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,new dev.adastra.starrail.common.dialogue.DialogueNetwork.Choice(token,npc.getUUID(),"start",999));
                check(sessions.get(a.getUUID())==original,"invalid option consumed session");
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,new dev.adastra.starrail.common.dialogue.DialogueNetwork.Choice(token,UUID.randomUUID(),"start",0));
                check(sessions.get(a.getUUID())==original,"forged NPC accepted");
                var choice=new dev.adastra.starrail.common.dialogue.DialogueNetwork.Choice(token,npc.getUUID(),"start",0);
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,choice);Object advanced=sessions.get(a.getUUID());check(advanced!=original&&advanced!=null,"valid branch did not advance");
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,choice);check(sessions.get(a.getUUID())==advanced,"replayed token advanced again");check(sessions.get(b.getUUID())==other,"other player advanced");
                a.setPos(npc.position().add(30,0,0));
                dev.adastra.starrail.common.dialogue.DialogueService.choose(a,new dev.adastra.starrail.common.dialogue.DialogueNetwork.Choice(token(advanced),npc.getUUID(),"topic_0",0));
                check(!sessions.containsKey(a.getUUID())&&sessions.get(b.getUUID())==other,"distance failure was not isolated");
            }finally{dev.adastra.starrail.common.dialogue.DialogueService.clear();}
        });
        test("exact Ad Astra Mixin target transformed",()->{
            try{Class<?> type=Class.forName("earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket$Type");check(Arrays.stream(type.getDeclaredMethods()).anyMatch(m->m.getName().contains("capturePlacement")),"redirect not merged");}
            catch(ClassNotFoundException error){throw new RuntimeException(error);}
        });
        Blueprint bp=Blueprint.load("train");
        for(Rotation rotation:Rotation.values())test("real world full template rotation "+rotation,()->{
            BlockPos origin=new BlockPos(testOffset+1024+rotation.ordinal()*160,306,1024);ServerLevel world=server.overworld();
            load(world,bp,origin,rotation);
            String key="test:rotation:"+rotation+":"+server.overworld().getGameTime();
            StructureService.place(world,null,"train",origin,rotation,key,false);
            BlockPos door=bp.world(origin,new BlockPos(8,1,0),rotation);check(world.getBlockState(door).is(ModContent.DOOR.get()),"door rotation incorrect");
            check(!world.getBlockState(bp.world(origin,new BlockPos(4,1,11),rotation)).getCollisionShape(world,origin).isEmpty(),"sofa missing collision");
        });
        test("two server player travel snapshots and original modes restore independently",()->{
            FakePlayer a=travelProbe(server,"TravelProbeA"),b=travelProbe(server,"TravelProbeB");
            a.setPos(testOffset+1032.5,307,1027.5);b.setPos(testOffset+1033.5,307,1027.5);
            a.setGameMode(GameType.CREATIVE);b.setGameMode(GameType.SURVIVAL);Vec3 sourceA=a.position(),sourceB=b.position();
            try{
                TravelService.enter(a);TravelService.enter(b);
                check(TravelService.inTrain(a)&&TravelService.inTrain(b),"travel failed");
                ExpressData data=ExpressData.get(server);check(data.players.contains(a.getUUID().toString())&&data.players.contains(b.getUUID().toString()),"per-player snapshots missing");
                check(a.gameMode.getGameModeForPlayer()==GameType.ADVENTURE&&b.gameMode.getGameModeForPlayer()==GameType.ADVENTURE,"entry mode incorrect");
                TravelService.leave(a);check(a.level()==server.overworld()&&a.position().distanceTo(sourceA)<.01&&a.gameMode.getGameModeForPlayer()==GameType.CREATIVE,"A not restored");
                check(TravelService.inTrain(b)&&data.players.contains(b.getUUID().toString()),"B snapshot was overwritten");
                TravelService.leave(b);check(b.level()==server.overworld()&&b.position().distanceTo(sourceB)<.01&&b.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"B not restored");
            }finally{a.discard();b.discard();ExpressData data=ExpressData.get(server);data.players.remove(a.getUUID().toString());data.players.remove(b.getUUID().toString());data.flush(server);}
        });
        test("occupied interior air aborts without any structure writes",()->{
            ServerLevel world=server.overworld();BlockPos origin=new BlockPos(testOffset+2048,306,1024);load(world,bp,origin,Rotation.NONE);
            BlockPos conflict=origin.offset(8,3,3);world.setBlock(conflict,Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            boolean rejected=false;try{StructureService.place(world,null,"train",origin,Rotation.NONE,"test:conflict",false);}catch(IllegalStateException expected){rejected=true;}
            check(rejected,"occupied air was overwritten");long nonAir=bp.volume(origin,Rotation.NONE).stream().filter(p->!world.getBlockState(p).isAir()).count();check(nonAir==1&&world.getBlockState(conflict).is(Blocks.DIAMOND_BLOCK),"failed operation changed world");
            world.setBlock(conflict,Blocks.AIR.defaultBlockState(),18);
        });
        test("entity occupancy aborts without writes",()->{
            ServerLevel world=server.overworld();BlockPos origin=new BlockPos(testOffset+2208,306,1024);load(world,bp,origin,Rotation.NONE);
            ArmorStand entity=new ArmorStand(world,origin.getX()+8.5,307,origin.getZ()+3.5);entity.setNoGravity(true);world.addFreshEntity(entity);
            try{boolean rejected=false;try{StructureService.place(world,null,"train",origin,Rotation.NONE,"test:entity",false);}catch(IllegalStateException expected){rejected=true;}check(rejected,"entity not detected");check(bp.volume(origin,Rotation.NONE).stream().allMatch(p->world.getBlockState(p).isAir()),"entity conflict wrote world");}finally{entity.discard();}
        });
        test("out-of-height abort before writes",()->{
            boolean rejected=false;try{StructureService.place(server.overworld(),null,"train",new BlockPos(0,319,0),Rotation.NONE,"test:height",false);}catch(IllegalStateException expected){rejected=true;}check(rejected,"height overflow accepted");
        });
        test("optional native waystone reservation and activation",()->{
            ServerLevel level=server.overworld();
            BlockPos pos=new BlockPos(testOffset+1026,307,1028);
            var state=level.getBlockState(pos);
            if(!net.neoforged.fml.ModList.get().isLoaded("waystones")){
                check(state.isAir() && level.getBlockState(pos.above()).isAir(),"absent mod left a facility");
                return;
            }
            FakePlayer player=travelProbe(server,"WaystoneProbe");
            player.setPos(Vec3.atCenterOf(pos).add(1,0,0));
            try {
                Class<?> api=Class.forName("net.blay09.mods.waystones.api.WaystonesAPI");
                Class<?> type=Class.forName("net.blay09.mods.waystones.api.Waystone");
                Object stone=((Optional<?>)api.getMethod("getWaystoneAt",ServerLevel.class,BlockPos.class).invoke(null,level,pos)).orElseThrow();
                var activated=api.getMethod("isWaystoneActivated",net.minecraft.world.entity.player.Player.class,type);
                check(!((boolean)activated.invoke(null,player,stone)),"unexpected initial activation");
                state.useWithoutItem(level,player,new BlockHitResult(Vec3.atCenterOf(pos),net.minecraft.core.Direction.EAST,pos,false));
                check((boolean)activated.invoke(null,player,stone),"native right click did not activate waystone");
            }catch(ReflectiveOperationException error){throw new IllegalStateException(error);}
            finally {player.discard();}
        });
        test("no leaked transaction journals",()->check(ExpressData.get(server).journals.isEmpty(),"unfinished journal"));
        test("durable SavedData restart marker",()->{
            ExpressData data=ExpressData.get(server);String marker="test:restart_marker";
            if(data.stations.contains(marker))StarRail.LOG.info("SERVER_TEST PERSISTENCE restarted server read marker={}",data.stations.getString(marker));
            else StarRail.LOG.info("SERVER_TEST PERSISTENCE first run; restart required to verify reload");
            data.stations.putString(marker,"persisted");data.flush(server);
        });
        test("real Ad Astra build handler: two owners, conflict case, old station",()->{
            ServerLevel orbit=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,net.minecraft.resources.ResourceLocation.parse("ad_astra:earth_orbit")));
            check(orbit!=null,"missing Earth orbit");
            for(int i=0;i<4;i++){
                FakePlayer player=new FakePlayer(server.overworld(),new GameProfile(UUID.randomUUID(),"NativeProbe"+i));attachConnection(player);player.setGameMode(GameType.CREATIVE);
                player.setPos(testOffset+4096+i*256+.5,300,2048.5);
                net.minecraft.world.level.ChunkPos chunk=player.chunkPosition();BlockPos origin=new BlockPos(chunk.getMiddleBlockX()-16,100,chunk.getMiddleBlockZ()-16);
                playerIndex(server).put(player.getUUID(),player);
                player.containerMenu=new earth.terrarium.adastra.common.menus.PlanetsMenu(1,player.getInventory(),Set.of(),Map.of(),Set.of());
                NativeFixture fixture=new NativeFixture(player,chunk,origin,i==2,i==3);FIXTURES.add(fixture);
                if(i==3){
                    var template=orbit.getStructureManager().getOrCreate(net.minecraft.resources.ResourceLocation.parse("ad_astra:space_station"));
                    check(template.placeInWorld(orbit,origin,origin,new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),orbit.random,2),"old fixture native template failed");
                    earth.terrarium.adastra.common.handlers.SpaceStationHandler.constructSpaceStation(player,orbit,net.minecraft.network.chat.Component.literal("Old fixture"));
                }else{
                    var packet=new earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket(net.minecraft.world.level.Level.OVERWORLD,net.minecraft.network.chat.Component.literal("Integration fixture"));
                    earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket.TYPE.handle(packet).accept(player);
                }
                check(earth.terrarium.adastra.common.handlers.SpaceStationHandler.getOwnedSpaceStations(player.getUUID(),orbit).stream().anyMatch(s->s.position().equals(chunk)),"native registration missing: "+i);
                if(i==2)orbit.setBlock(origin.offset(34,21,15),Blocks.DIAMOND_BLOCK.defaultBlockState(),18);
            }
        });
        test("native false return does not enqueue a dock",()->{
            if(FIXTURES.isEmpty())throw new AssertionError("native fixtures unavailable");
            try{
                Class<?> type=Class.forName("earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket$Type");
                var handler=Arrays.stream(type.getDeclaredMethods()).filter(m->m.getName().contains("capturePlacement")).findFirst().orElseThrow();handler.setAccessible(true);
                int before=dev.adastra.starrail.common.station.StationIntegration.pendingCount();
                FakePlayer p=FIXTURES.get(0).player;ServerLevel orbit=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,net.minecraft.resources.ResourceLocation.parse("ad_astra:earth_orbit")));
                boolean result=(boolean)handler.invoke(null,new net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate(),orbit,new BlockPos(0,200,0),new BlockPos(0,200,0),new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),orbit.random,2,new earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket(net.minecraft.world.level.Level.OVERWORLD,net.minecraft.network.chat.Component.empty()),p);
                check(!result&&dev.adastra.starrail.common.station.StationIntegration.pendingCount()==before,"failed native placement enqueued");
            }catch(ReflectiveOperationException e){throw new RuntimeException(e);}
        });
    }
    private static void load(ServerLevel world,Blueprint blueprint,BlockPos origin,Rotation rotation){for(BlockPos p:blueprint.volume(origin,rotation))world.getChunkAt(p);}
    private static FakePlayer travelProbe(MinecraftServer server,String name){
        FakePlayer p=new FakePlayer(server.overworld(),new GameProfile(UUID.randomUUID(),name));
        attachConnection(p);return p;
    }
    @SuppressWarnings("unchecked") private static Map<UUID,Object> dialogueSessions(){
        try{var field=dev.adastra.starrail.common.dialogue.DialogueService.class.getDeclaredField("SESSIONS");field.setAccessible(true);return (Map<UUID,Object>)field.get(null);}catch(ReflectiveOperationException e){throw new RuntimeException(e);}
    }
    private static UUID token(Object session){try{var method=session.getClass().getDeclaredMethod("token");method.setAccessible(true);return (UUID)method.invoke(session);}catch(ReflectiveOperationException e){throw new RuntimeException(e);}}
    @SuppressWarnings("unchecked") private static Map<UUID,ServerPlayer> playerIndex(MinecraftServer server){
        try{var field=net.minecraft.server.players.PlayerList.class.getDeclaredField("playersByUUID");field.setAccessible(true);return (Map<UUID,ServerPlayer>)field.get(server.getPlayerList());}catch(ReflectiveOperationException e){throw new RuntimeException(e);}
    }
    private static void finishNative(MinecraftServer server){
        for(int i=0;i<FIXTURES.size();i++){
            NativeFixture fixture=FIXTURES.get(i);int index=i;
            test("new/old station integration outcome "+i,()->{
                var dimension=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,net.minecraft.resources.ResourceLocation.parse("ad_astra:earth_orbit"));ServerLevel orbit=server.getLevel(dimension);
                String key=fixture.player.getUUID()+"|ad_astra:earth_orbit|"+fixture.chunk.toLong();ExpressData data=ExpressData.get(server);
                check(earth.terrarium.adastra.common.handlers.SpaceStationHandler.getOwnedSpaceStations(fixture.player.getUUID(),orbit).stream().anyMatch(s->s.position().equals(fixture.chunk)),"native station lost");
                if(fixture.old)check(!data.stations.contains(key)&&!data.instances.contains("dock:"+key),"old station was retrofitted");
                else if(fixture.conflict){check(data.stations.getString(key).equals("aborted"),"conflict was not aborted");check(orbit.getBlockState(fixture.origin.offset(34,21,15)).is(Blocks.DIAMOND_BLOCK),"conflict block overwritten");}
                else{check(data.stations.getString(key).equals("placed"),"new station dock not placed: "+data.stations.getString(key));check(orbit.getBlockState(fixture.origin.offset(31,20,15)).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ad_astra","iron_plating"))),"dock boarding pad missing");BlockPos d0=fixture.origin.offset(32,20,14),d1=fixture.origin.offset(35,25,17);check(orbit.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,new net.minecraft.world.phys.AABB(d0.getX(),d0.getY(),d0.getZ(),d1.getX(),d1.getY(),d1.getZ()),e->e.getTags().contains(dev.adastra.starrail.common.train.TrainRig.DOOR_TAG)).size()==1,"missing train door proxy");}
                check(fixture.player.getInventory().countItem(ModContent.COMPONENT.get())==0,"automatic generation gave component");
            });
            playerIndex(server).remove(fixture.player.getUUID());fixture.player.discard();
        }
    }
    private static final class ProbeConnection extends net.minecraft.network.Connection{
        ProbeConnection(){super(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);new io.netty.channel.embedded.EmbeddedChannel(this);}
        @Override public void send(net.minecraft.network.protocol.Packet<?> packet){}
        @Override public void send(net.minecraft.network.protocol.Packet<?> packet,net.minecraft.network.PacketSendListener listener){}
        @Override public void send(net.minecraft.network.protocol.Packet<?> packet,net.minecraft.network.PacketSendListener listener,boolean flush){}
    }
    private static void attachConnection(FakePlayer player){
        ProbeConnection connection=new ProbeConnection();
        var channels=new HashMap<net.minecraft.resources.ResourceLocation,net.neoforged.neoforge.network.registration.NetworkChannel>();
        try {
            var field=net.neoforged.neoforge.network.registration.NetworkRegistry.class.getDeclaredField("PAYLOAD_REGISTRATIONS");
            field.setAccessible(true);
            var registrations=(Map<?,?>)((Map<?,?>)field.get(null)).get(net.minecraft.network.ConnectionProtocol.PLAY);
            for(Object value:registrations.values()){
                var registration=(net.neoforged.neoforge.network.registration.PayloadRegistration<?>)value;
                channels.put(registration.id(),new net.neoforged.neoforge.network.registration.NetworkChannel(registration.id(),registration.version()));
            }
        } catch (ReflectiveOperationException error){throw new IllegalStateException(error);}
        net.neoforged.neoforge.network.registration.ChannelAttributes.setPayloadSetup(connection,new net.neoforged.neoforge.network.registration.NetworkPayloadSetup(Map.of(net.minecraft.network.ConnectionProtocol.PLAY,channels)));
        net.neoforged.neoforge.network.registration.ChannelAttributes.setConnectionType(connection,net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        player.connection=new net.minecraft.server.network.ServerGamePacketListenerImpl(player.server,connection,player,net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(),false));
    }
}
