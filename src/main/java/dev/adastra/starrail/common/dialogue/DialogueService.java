package dev.adastra.starrail.common.dialogue;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.npc.*;
import dev.adastra.starrail.common.travel.TravelService;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.network.PacketDistributor;
import top.yourzi.dialog.DialogManager;
import top.yourzi.dialog.model.*;

public final class DialogueService {
    private record Session(UUID npc,UUID token,DialogSequence sequence,String entry,long deadline) {}
    private static final Map<UUID,Session> SESSIONS=new HashMap<>();
    private static final Map<Integer,DialogSequence> CONTENT=new HashMap<>();
    public static void clear(){SESSIONS.clear();CONTENT.clear();}
    private static DialogSequence content(int role) {
        return CONTENT.computeIfAbsent(role,key->{
            String path="/data/dialog/dialogs/express_"+TrainScene.IDS[key]+".json";
            try(var stream=Objects.requireNonNull(DialogueService.class.getResourceAsStream(path));var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
                DialogSequence sequence=DialogManager.GSON.fromJson(reader,DialogSequence.class);
                if(sequence.getEntries()==null || sequence.getFirstEntry()==null)throw new IllegalStateException("空对话");
                Set<String> ids=new HashSet<>();
                for(DialogEntry entry:sequence.getEntries()) {
                    if(entry.getId()==null || !ids.add(entry.getId()))throw new IllegalStateException("重复或缺少节点 ID");
                    if(entry.getCommand()!=null && !entry.getCommand().isEmpty() || entry.getVisibilityCommand()!=null)throw new IllegalStateException("列车对话禁止命令");
                    if(entry.getOptions()!=null)for(DialogOption option:entry.getOptions()) {
                        if(sequence.findEntryById(option.getTargetId())==null || option.getCommand()!=null && !option.getCommand().isEmpty() || option.getVisibilityCommand()!=null)throw new IllegalStateException("非法对话选项");
                    }
                }
                return sequence;
            }catch(Exception error){throw new IllegalStateException("无法加载列车对话 "+path,error);}
        });
    }
    private static boolean valid(ServerPlayer p,ExpressNpc npc) {
        return TravelService.inTrain(p) && npc.level()==p.level() && npc.isAlive() && p.isAlive() && !p.isSpectator()
            && p.distanceToSqr(npc)<=25 && p.hasLineOfSight(npc);
    }
    public static void open(ServerPlayer player,ExpressNpc npc) {
        if(!valid(player,npc))return;
        try {
            DialogSequence sequence=content(npc.role());
            send(player,npc.getUUID(),sequence,sequence.getFirstEntry());
            player.serverLevel().playSound(null,npc.blockPosition(),dev.adastra.starrail.common.registry.ModContent.NPC_INTERACT.get(),SoundSource.NEUTRAL,.5f,1.15f);
        }catch(RuntimeException error){StarRail.LOG.error("Dialogue open failed",error);}
    }
    private static void send(ServerPlayer player,UUID npc,DialogSequence sequence,DialogEntry entry) {
        UUID token=UUID.randomUUID();
        SESSIONS.put(player.getUUID(),new Session(npc,token,sequence,entry.getId(),player.server.overworld().getGameTime()+1200));
        PacketDistributor.sendToPlayer(player,new DialogueNetwork.Open(token,npc,entry.getId(),DialogManager.GSON.toJson(sequence)));
    }
    public static void choose(ServerPlayer player,DialogueNetwork.Choice packet) {
        Session session=SESSIONS.get(player.getUUID());
        if(session==null || !session.token.equals(packet.token()) || !session.npc.equals(packet.npc()) || !session.entry.equals(packet.entry()))return;
        if(!(player.serverLevel().getEntity(session.npc) instanceof ExpressNpc npc) || !valid(player,npc) || player.server.overworld().getGameTime()>session.deadline) {close(player);return;}
        DialogEntry current=session.sequence.findEntryById(session.entry);
        if(packet.option()==-1){close(player);return;}
        if(current==null)return;
        DialogEntry next;
        if(current.hasOptions()) {
            DialogOption[] options=current.getOptions();
            if(packet.option()<0 || packet.option()>=options.length)return;
            next=session.sequence.findEntryById(options[packet.option()].getTargetId());
        } else {
            if(packet.option()!=0)return;
            next=session.sequence.getNextEntry(current);
        }
        // Consume before responding; a double click with the old nonce cannot advance twice.
        SESSIONS.remove(player.getUUID());
        if(next==null)close(player);else send(player,npc.getUUID(),session.sequence,next);
    }
    private static void close(ServerPlayer p) {
        Session s=SESSIONS.remove(p.getUUID());
        PacketDistributor.sendToPlayer(p,new DialogueNetwork.Open(UUID.randomUUID(),s==null?new UUID(0,0):s.npc,"",""));
    }
    public static void tick(MinecraftServer server) {
        long time=server.overworld().getGameTime();
        for(UUID id:Set.copyOf(SESSIONS.keySet())) {
            ServerPlayer p=server.getPlayerList().getPlayer(id);Session s=SESSIONS.get(id);
            if(p==null){SESSIONS.remove(id);continue;}
            if(time>s.deadline || !(p.serverLevel().getEntity(s.npc) instanceof ExpressNpc npc) || !valid(p,npc))close(p);
        }
    }
}
