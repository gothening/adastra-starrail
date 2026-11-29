package dev.adastra.starrail.common.station;

import dev.adastra.starrail.common.structure.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;

/**
 * Clears everything earlier blueprints of the dock built, so a world generated before v5 ends up looking
 * like a fresh one instead of keeping the old platform. The rects live in {@code dock.json} under
 * "sweep"; only those cells are touched, and the preserved native supports sit outside their range.
 */
public final class DockSweep {
    private DockSweep() {}

    /** @return how many non-air blocks were replaced with air at this dock origin. */
    public static int clear(ServerLevel level, BlockPos origin) {
        Blueprint bp = Blueprint.load("dock");
        if (!bp.metadata().has("sweep")) return 0;
        int cleared = 0;
        for (var element : bp.metadata().getAsJsonArray("sweep")) {
            var rect = element.getAsJsonObject();
            var a = rect.getAsJsonArray("from");
            var b = rect.getAsJsonArray("to");
            for (BlockPos local : BlockPos.betweenClosed(
                    a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(),
                    b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt())) {
                BlockPos world = bp.world(origin, local, Rotation.NONE);
                if (level.getBlockState(world).isAir()) continue;
                level.setBlock(world, Blocks.AIR.defaultBlockState(), 3);
                cleared++;
            }
        }
        return cleared;
    }
}
