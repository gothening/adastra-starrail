package dev.adastra.starrail.client.render;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.npc.ExpressNpc;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;

/** Original block geometry; the matching editable project files live in assets-src/npc. */
public final class NpcModel extends HumanoidModel<ExpressNpc> {
    public NpcModel(ModelPart root){super(root);hat.visible=false;}
    public static ModelLayerLocation layer(int role){return new ModelLayerLocation(StarRail.id("npc_"+role),"main");}
    public static LayerDefinition geometry(int role){
        // Every skin in textures/entity is a slim (3px arm) skin, so the geometry must match it.
        MeshDefinition mesh=PlayerModel.createMesh(CubeDeformation.NONE,true);
        PartDefinition head=mesh.getRoot().getChild("head");
        if(role==0 || role==2)head.addOrReplaceChild("long_hair",CubeListBuilder.create().texOffs(32,0).addBox(-4.5f,-7,2,9,11,2.5f),PartPose.ZERO);
        return LayerDefinition.create(mesh,64,64);
    }
    @Override public void setupAnim(ExpressNpc npc,float swing,float amount,float age,float yaw,float pitch){
        super.setupAnim(npc,0,0,age,yaw,pitch);
        body.y=(float)Math.sin(age*.06f)*.15f;rightArm.zRot=.04f+(float)Math.sin(age*.05f)*.025f;leftArm.zRot=-rightArm.zRot;
    }
}
