package dev.adastra.starrail.common.train;

import dev.adastra.starrail.StarRail;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.world.phys.AABB;

/**
 * Header of the baked train mesh (assets/adastra_starrail/train/model.bin).
 *
 * <p>The file is produced by tools/bake_train.py from the stage-2 Blockbench project; it is the
 * single source of truth for the hull size and the door box, so server and client cannot drift.
 * All offsets are block-space and relative to the hull entity position.
 */
public final class TrainModel {
    /**
     * Dock-local anchor the hull entity is spawned on. Places the door face (local x 1.1557) exactly on
     * dock-local x 4.0, the outer face of the 2x3 boarding pad in dock.json v5, so the train sits flush
     * against the station edge with only its recessed door reaching it.
     */
    public static final double ANCHOR_X = 2.8443, ANCHOR_Y = 2.0, ANCHOR_Z = 3.5;
    private static final double[] MIN = new double[3];
    private static final double[] MAX = new double[3];
    private static final double[] DOOR_MIN = new double[3];
    private static final double[] DOOR_MAX = new double[3];
    private static final String[] TEXTURES;
    private static final int TRIANGLES;

    static {
        String path = "/assets/" + StarRail.ID + "/train/model.bin";
        try (InputStream raw = TrainModel.class.getResourceAsStream(path)) {
            if (raw == null) throw new IllegalStateException("缺少列车网格资源 " + path);
            DataInputStream in = new DataInputStream(raw);
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (magic[0] != 'A' || magic[1] != 'E' || magic[2] != 'T' || magic[3] != 'R')
                throw new IllegalStateException("列车网格资源格式不符");
            int version = in.readUnsignedShort();
            if (version != 1) throw new IllegalStateException("不支持的列车网格版本 " + version);
            int count = in.readUnsignedShort();
            TRIANGLES = in.readInt();
            read(in, MIN); read(in, MAX); read(in, DOOR_MIN); read(in, DOOR_MAX);
            TEXTURES = new String[count];
            for (int i = 0; i < count; i++) {
                byte[] name = new byte[in.readUnsignedShort()];
                in.readFully(name);
                TEXTURES[i] = new String(name, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (IOException error) {
            throw new IllegalStateException("无法读取列车网格资源", error);
        }
    }

    private static void read(DataInputStream in, double[] target) throws IOException {
        for (int i = 0; i < 3; i++) target[i] = in.readFloat();
    }

    private TrainModel() {}

    /** Collision proxy box, relative to the hull entity position. */
    public static AABB hull() {
        return new AABB(MIN[0], MIN[1], MIN[2], MAX[0], MAX[1], MAX[2]);
    }

    /** Door interaction box, relative to the hull entity position (height is exactly 2 blocks). */
    public static AABB door() {
        return new AABB(DOOR_MIN[0], DOOR_MIN[1], DOOR_MIN[2], DOOR_MAX[0], DOOR_MAX[1], DOOR_MAX[2]);
    }

    public static double doorWidth() { return DOOR_MAX[2] - DOOR_MIN[2]; }

    public static double doorHeight() { return DOOR_MAX[1] - DOOR_MIN[1]; }

    public static int triangles() { return TRIANGLES; }

    public static String[] textures() { return TEXTURES.clone(); }
}
