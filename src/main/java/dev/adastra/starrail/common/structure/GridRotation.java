package dev.adastra.starrail.common.structure;

/** Pure integer rotation around the template origin; negative extents are intentional. */
public final class GridRotation {
    private GridRotation() {}
    public record Point(int x, int y, int z) {}
    public static Point rotate(int x, int y, int z, int quarterTurns) {
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 0 -> new Point(x, y, z);
            case 1 -> new Point(-z, y, x);
            case 2 -> new Point(-x, y, -z);
            default -> new Point(z, y, -x);
        };
    }
}
