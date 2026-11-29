package dev.adastra.checks;

import dev.adastra.starrail.common.registry.ModContent;
import dev.adastra.starrail.common.travel.TravelService;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static net.minecraft.commands.Commands.literal;

@Mod("express_checks")
public class CheckServer {
    public CheckServer() { NeoForge.EVENT_BUS.addListener(CheckServer::commands); }
    static final Set<String> NAMES=Set.of("ExpressOne","ExpressTwo","ExpressSolo");
    static int x(String name){ return name.equals("ExpressTwo") ? 184 : 152; }
    static GameType mode(String name){return name.equals("ExpressTwo") ? GameType.CREATIVE : GameType.SURVIVAL;}
    private static void commands(RegisterCommandsEvent event) {
        var cmd=literal("expressqa").requires(s->s.getEntity() instanceof ServerPlayer p && NAMES.contains(p.getGameProfile().getName()));
        cmd.then(literal("start").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            String name=p.getGameProfile().getName();
            int x=x(name);
            var world=p.server.overworld();
            for(BlockPos pos:BlockPos.betweenClosed(x-2,219,148,x+2,219,153))world.setBlockAndUpdate(pos,Blocks.SMOOTH_STONE.defaultBlockState());
            world.setBlockAndUpdate(new BlockPos(x,220,150),ModContent.DOOR.get().defaultBlockState());
            p.teleportTo(world,x+.5,220,152.5,180,0);p.setGameMode(mode(name));
            return 1;
        }));
        cmd.then(literal("crew").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            if(!TravelService.inTrain(p))return 0;
            p.teleportTo(8.5,65,5.5);
            return 1;
        }));
        cmd.then(literal("door").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            if(!TravelService.inTrain(p))return 0;
            p.teleportTo(8.5,65,2.5);
            return 1;
        }));
        event.getDispatcher().register(cmd);
    }
}
