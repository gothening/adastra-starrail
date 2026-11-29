package dev.adastra.starrail.mixin;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.station.StationIntegration;
import earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="earth.terrarium.adastra.common.network.packets.ServerboundConstructSpaceStationPacket$Type",remap=false)
public abstract class StationConstructionMixin {
    @Redirect(method="lambda$handle$0",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"),require=1)
    private static boolean starrail$capturePlacement(StructureTemplate template,ServerLevelAccessor access,BlockPos origin,BlockPos pivot,StructurePlaceSettings settings,RandomSource random,int flags,ServerboundConstructSpaceStationPacket packet,Player player) {
        boolean success=template.placeInWorld(access,origin,pivot,settings,random,flags);
        if(success && access instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer) {
            try {StationIntegration.nativePlacementSucceeded(serverPlayer,level,origin,template.getSize());}
            catch(RuntimeException error){StarRail.LOG.error("Failed to enqueue dock; native station remains unaffected",error);}
        }
        return success;
    }
}
