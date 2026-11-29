package dev.adastra.starrail.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.adastra.starrail.StarRail;
import java.util.Random;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Distant procedural sky drawn before opaque world geometry, so walls remain opaque. */
public final class SpaceSky extends DimensionSpecialEffects {
    public SpaceSky(){super(Float.NaN,false,SkyType.NONE,false,false);}
    @Override public Vec3 getBrightnessDependentFogColor(Vec3 color,float sun){return new Vec3(.004,.006,.018);}
    @Override public boolean isFoggyAt(int x,int z){return false;}
    public static void render(RenderLevelStageEvent event) {
        Minecraft mc=Minecraft.getInstance();
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_SKY || mc.level==null || !mc.level.dimension().equals(StarRail.TRAIN))return;
        RenderSystem.depthMask(false);RenderSystem.disableDepthTest();RenderSystem.disableCull();RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buffer=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
        Matrix4f matrix=event.getModelViewMatrix();
        Random random=new Random(0xA57A11);
        for(int i=0;i<700;i++) {
            double theta=random.nextDouble()*Math.PI*2,vertical=random.nextDouble()*2-1;
            double radial=Math.sqrt(1-vertical*vertical);float x=(float)(radial*Math.cos(theta)*90),y=(float)(vertical*90),z=(float)(radial*Math.sin(theta)*90);
            Vec3 normal=new Vec3(x,y,z).normalize();Vec3 right=normal.cross(Math.abs(normal.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();Vec3 up=normal.cross(right).normalize();
            float size=.08f+random.nextFloat()*.17f;int brightness=145+random.nextInt(111);
            quad(buffer,matrix,x,y,z,right.scale(size),up.scale(size),brightness,brightness,255,230);
        }
        // A broad cool nebula and a separate gold planetary disc supply layers without repeated tiles.
        for(int i=0;i<18;i++) {
            float radius=3+i*1.9f;
            quad(buffer,matrix,65,12,-48,new Vec3(radius,0,radius*.25),new Vec3(0,radius*.28,0),40,55,145,4);
        }
        for(int i=0;i<48;i++) {
            double a=i*Math.PI*2/48,b=(i+1)*Math.PI*2/48;float radius=9;
            buffer.addVertex(matrix,-70,16,-50).setColor(195,153,90,255);
            buffer.addVertex(matrix,-70+(float)Math.cos(a)*radius,16+(float)Math.sin(a)*radius,-50).setColor(91,110,151,255);
            buffer.addVertex(matrix,-70+(float)Math.cos(b)*radius,16+(float)Math.sin(b)*radius,-50).setColor(91,110,151,255);
            buffer.addVertex(matrix,-70,16,-50).setColor(195,153,90,255);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();RenderSystem.enableCull();RenderSystem.enableDepthTest();RenderSystem.depthMask(true);
    }
    private static void quad(BufferBuilder buffer,Matrix4f m,float x,float y,float z,Vec3 r,Vec3 u,int red,int green,int blue,int alpha) {
        for(int[] sign:new int[][]{{-1,-1},{1,-1},{1,1},{-1,1}})buffer.addVertex(m,x+(float)(r.x*sign[0]+u.x*sign[1]),y+(float)(r.y*sign[0]+u.y*sign[1]),z+(float)(r.z*sign[0]+u.z*sign[1])).setColor(red,green,blue,alpha);
    }
}
