package dev.adastra.starrail.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.npc.*;
import dev.adastra.starrail.common.registry.ModContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class NpcRenderer extends HumanoidMobRenderer<ExpressNpc,HumanoidModel<ExpressNpc>> {
    /** Pom-Pom is drawn from the block model so a resource pack can replace it; 26/16 blocks tall. */
    private static final float POM_POM_SCALE=.72f;
    private final java.util.List<HumanoidModel<ExpressNpc>> models;
    private final BlockState pomState;
    public NpcRenderer(EntityRendererProvider.Context context) {
        super(context,new NpcModel(context.bakeLayer(NpcModel.layer(0))),.35f);
        models=new java.util.ArrayList<>();for(int role=0;role<5;role++)models.add(new NpcModel(context.bakeLayer(NpcModel.layer(role))));
        models.get(4).setAllVisible(false); // Pom-Pom comes from the block model instead.
        pomState=ModContent.POM_POM.get().defaultBlockState();
    }
    @Override public void render(ExpressNpc npc,float yaw,float partial,PoseStack poses,MultiBufferSource buffers,int light){
        model=models.get(npc.role());
        if(npc.role()==4)renderPomPom(poses,buffers,light);
        super.render(npc,yaw,partial,poses,buffers,light);
    }
    @Override public ResourceLocation getTextureLocation(ExpressNpc npc) {return StarRail.id("textures/entity/"+TrainScene.IDS[npc.role()]+".png");}
    private void renderPomPom(PoseStack poses,MultiBufferSource buffers,int light){
        BlockRenderDispatcher blocks=Minecraft.getInstance().getBlockRenderer();
        BakedModel baked=blocks.getBlockModel(pomState);
        poses.pushPose();poses.scale(POM_POM_SCALE,POM_POM_SCALE,POM_POM_SCALE);poses.translate(-.5f,0,-.5f);
        blocks.getModelRenderer().renderModel(poses.last(),buffers.getBuffer(RenderType.cutout()),pomState,baked,1f,1f,1f,light,OverlayTexture.NO_OVERLAY);
        poses.popPose();
    }
}
