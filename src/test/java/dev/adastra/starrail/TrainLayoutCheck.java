package dev.adastra.starrail;

import dev.adastra.starrail.common.train.TrainModel;
import net.minecraft.world.phys.AABB;

/**
 * Numeric contract of the baked train: run with
 * {@code java -cp <mod classes>:<deps> dev.adastra.starrail.TrainLayoutCheck}.
 *
 * <p>It asserts the numbers the server uses for collision and for the door proxy, so a rebake that
 * silently changes the scale fails here instead of in game.
 */
public final class TrainLayoutCheck {
    private static int failures;

    public static void main(String[] args) {
        AABB hull = TrainModel.hull();
        AABB door = TrainModel.door();

        near("hull length", hull.getZsize(), 48.968, 0.01);
        near("hull height", hull.getYsize(), 5.709, 0.01);
        near("hull width", hull.getXsize(), 4.275, 0.01);
        near("door height is exactly 2 blocks", door.getYsize(), 2.0, 1e-6);
        near("door width from model aspect", door.getZsize(), 0.914, 0.01);
        near("triangle count", TrainModel.triangles(), 28478, 0);
        near("texture groups", TrainModel.textures().length, 5, 0);

        check("door box inside hull box",
                door.minX >= hull.minX && door.maxX <= hull.maxX && door.minY >= hull.minY
                        && door.maxY <= hull.maxY && door.minZ >= hull.minZ && door.maxZ <= hull.maxZ);

        // The hull must start past the player-walkable band of the deck (dock local x <= 12, the last
        // floor column is x = 12), so standing on the platform never puts the player inside the box.
        near("hull starts past the walkable deck", TrainModel.ANCHOR_X + hull.minX, 12.975, 0.01);
        check("hull does not reach into the walkable deck edge", TrainModel.ANCHOR_X + hull.minX > 12.0);

        // Door footprint on the deck edge: x 13.656..13.884, y 2..4, z 3.043..3.957 (dock local).
        near("door left edge (dock local)", TrainModel.ANCHOR_X + door.minX, 13.656, 0.01);
        near("door sill (dock local)", TrainModel.ANCHOR_Y + door.minY, 2.0, 1e-6);
        near("door head (dock local)", TrainModel.ANCHOR_Y + door.maxY, 4.0, 1e-6);
        near("door centre over the deck centreline", TrainModel.ANCHOR_Z + (door.minZ + door.maxZ) / 2.0, 3.5, 1e-6);

        System.out.println(failures == 0 ? "TrainLayoutCheck OK" : "TrainLayoutCheck FAILED " + failures);
        if (failures != 0) System.exit(1);
    }

    private static void near(String what, double actual, double expected, double tolerance) {
        check(what + " = " + actual + " (expected " + expected + ")", Math.abs(actual - expected) <= tolerance);
    }

    private static void check(String what, boolean ok) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }
}
