package dev.adastra.starrail.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.train.TrainHull;
import dev.adastra.starrail.common.train.TrainModel;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the whole baked train mesh for one {@link TrainHull}.
 *
 * <p>The mesh is already in world-axis block space relative to the entity position (tools/bake_train.py
 * does the scale, the 90 degree yaw and the door anchoring), so this class only streams vertices.
 *
 * <p>shortcut: 28,478 triangles are pushed through the entity buffer every frame instead of one static
 * vertex buffer, so a player standing next to the train pays a few milliseconds per frame; move to a
 * cached VBO if the train ever becomes the main scene in view.
 */
public final class TrainHullRenderer extends EntityRenderer<TrainHull> {
    private static final double CULL_DISTANCE_SQR = 128.0 * 128.0;
    private static float[] positions;
    private static float[] uvs;
    private static int[] rangeStart;
    private static int[] rangeEnd;
    private static ResourceLocation[] textures;
    private static boolean loadFailed;

    public TrainHullRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(TrainHull entity) {
        load();
        return textures == null || textures.length == 0
                ? ResourceLocation.withDefaultNamespace("textures/misc/white.png") : textures[0];
    }

    @Override public void render(TrainHull entity, float yaw, float partialTick, PoseStack pose,
                                 MultiBufferSource buffer, int packedLight) {
        load();
        if (textures == null) return;
        var player = Minecraft.getInstance().player;
        if (player != null && player.distanceToSqr(entity) > CULL_DISTANCE_SQR) return;
        PoseStack.Pose last = pose.last();
        for (int t = 0; t < textures.length; t++) {
            if (rangeStart[t] < 0) continue;
            VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(textures[t]));
            for (int tri = rangeStart[t]; tri < rangeEnd[t]; tri++) {
                // RenderType works in quads: the 4th vertex repeats the 3rd, which rasterises as nothing
                for (int k = 0; k < 4; k++) {
                    int v = tri * 3 + Math.min(k, 2);
                    out.addVertex(last, positions[v * 3], positions[v * 3 + 1], positions[v * 3 + 2])
                            .setColor(255, 255, 255, 255)
                            .setUv(uvs[v * 2], uvs[v * 2 + 1])
                            .setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(packedLight)
                            .setNormal(last, 0.0F, 1.0F, 0.0F);
                }
            }
        }
    }

    private static void load() {
        if (positions != null || loadFailed) return;
        String path = "/assets/" + StarRail.ID + "/train/model.bin";
        try (InputStream raw = TrainModel.class.getResourceAsStream(path)) {
            if (raw == null) throw new IOException("missing " + path);
            DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(raw, 1 << 16));
            in.readFully(new byte[4]);
            in.readUnsignedShort();
            int textureCount = in.readUnsignedShort();
            int triangles = in.readInt();
            for (int i = 0; i < 12; i++) in.readFloat();
            textures = new ResourceLocation[textureCount];
            for (int i = 0; i < textureCount; i++) {
                byte[] name = new byte[in.readUnsignedShort()];
                in.readFully(name);
                textures[i] = ResourceLocation.fromNamespaceAndPath(StarRail.ID,
                        "textures/train/" + new String(name, java.nio.charset.StandardCharsets.UTF_8) + ".png");
            }
            positions = new float[triangles * 9];
            uvs = new float[triangles * 6];
            rangeStart = new int[textureCount];
            rangeEnd = new int[textureCount];
            java.util.Arrays.fill(rangeStart, -1);
            for (int tri = 0; tri < triangles; tri++) {
                int texture = in.readUnsignedByte();
                for (int v = 0; v < 3; v++) {
                    int base = (tri * 3 + v) * 3;
                    positions[base] = in.readFloat();
                    positions[base + 1] = in.readFloat();
                    positions[base + 2] = in.readFloat();
                    uvs[(tri * 3 + v) * 2] = in.readFloat();
                    uvs[(tri * 3 + v) * 2 + 1] = in.readFloat();
                }
                if (rangeStart[texture] < 0) rangeStart[texture] = tri;
                rangeEnd[texture] = tri + 1;
            }
        } catch (IOException error) {
            loadFailed = true;
            positions = null;
            StarRail.LOG.error("无法载入列车网格，列车将不显示", error);
        }
    }
}
