package dev.adastra.starrail.common.dialogue;

import dev.adastra.starrail.StarRail;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class DialogueNetwork {
    public static Consumer<Open> clientHandler=packet->{};
    public record Open(UUID token,UUID npc,String entry,String json) implements CustomPacketPayload {
        public static final Type<Open> TYPE=new Type<>(StarRail.id("dialogue_open"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC=new StreamCodec<>() {
            public Open decode(RegistryFriendlyByteBuf b){return new Open(b.readUUID(),b.readUUID(),b.readUtf(128),b.readUtf(16384));}
            public void encode(RegistryFriendlyByteBuf b,Open p){b.writeUUID(p.token);b.writeUUID(p.npc);b.writeUtf(p.entry,128);b.writeUtf(p.json,16384);}
        };
        public Type<Open> type(){return TYPE;}
    }
    public record Choice(UUID token,UUID npc,String entry,int option) implements CustomPacketPayload {
        public static final Type<Choice> TYPE=new Type<>(StarRail.id("dialogue_choice"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Choice> CODEC=new StreamCodec<>() {
            public Choice decode(RegistryFriendlyByteBuf b){return new Choice(b.readUUID(),b.readUUID(),b.readUtf(128),b.readVarInt());}
            public void encode(RegistryFriendlyByteBuf b,Choice p){b.writeUUID(p.token);b.writeUUID(p.npc);b.writeUtf(p.entry,128);b.writeVarInt(p.option);}
        };
        public Type<Choice> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar=event.registrar("1");
        registrar.playToClient(Open.TYPE,Open.CODEC,(packet,context)->clientHandler.accept(packet));
        registrar.playToServer(Choice.TYPE,Choice.CODEC,(packet,context)->{
            if(context.player() instanceof ServerPlayer player)DialogueService.choose(player,packet);
        });
    }
}
