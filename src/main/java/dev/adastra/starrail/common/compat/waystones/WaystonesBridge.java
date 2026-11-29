package dev.adastra.starrail.common.compat.waystones;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.structure.Blueprint;
import java.lang.reflect.InvocationTargetException;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.fml.ModList;

/** No dependency types appear in this class's fields, signatures, imports, or constant pool. */
public final class WaystonesBridge {
    public record Installation(BlockPos pos,BlockState lower,BlockState upper) {}
    public static Installation plan(Blueprint blueprint,BlockPos origin,Rotation rotation) {
        if(!ModList.get().isLoaded("waystones") || !blueprint.metadata().has("waystone_reservation"))return null;
        ResourceLocation id=ResourceLocation.fromNamespaceAndPath("waystones","waystone");
        if(!BuiltInRegistries.BLOCK.containsKey(id))throw new IllegalStateException("Waystones 原生方块未注册");
        var a=blueprint.metadata().getAsJsonArray("waystone_reservation");
        BlockPos pos=blueprint.world(origin,new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt()),rotation);
        BlockState base=BuiltInRegistries.BLOCK.get(id).defaultBlockState().rotate(rotation);
        return new Installation(pos,base.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,DoubleBlockHalf.LOWER),base.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,DoubleBlockHalf.UPPER));
    }
    public static void initialize(ServerLevel level,Installation installation) {
        if(installation==null)return;
        try {
            Class<?> api=Class.forName("net.blay09.mods.waystones.api.WaystonesAPI");
            Class<?> styleType=Class.forName("net.blay09.mods.waystones.api.WaystoneStyle");
            Object style=styleType.getConstructor(ResourceLocation.class).newInstance(ResourceLocation.fromNamespaceAndPath("waystones","waystone"));
            Optional<?> placed=(Optional<?>)api.getMethod("placeWaystone",Level.class,BlockPos.class,styleType).invoke(null,level,installation.pos,style);
            if(placed.isEmpty())throw new IllegalStateException("Waystones 原生初始化未返回实例");
            // Native API resets block facing: keep the blueprint's audited rotation for both halves.
            var facing=BlockStateProperties.HORIZONTAL_FACING;
            level.setBlock(installation.pos,level.getBlockState(installation.pos).setValue(facing,installation.lower.getValue(facing)),18);
            level.setBlock(installation.pos.above(),level.getBlockState(installation.pos.above()).setValue(facing,installation.upper.getValue(facing)),18);
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Waystones 21.1.37 API 调用失败",error instanceof InvocationTargetException target?target.getCause():error);}
    }
    public static void cleanup(ServerLevel level,BlockPos pos) {
        if(!ModList.get().isLoaded("waystones"))return;
        try {
            Class<?> api=Class.forName("net.blay09.mods.waystones.api.WaystonesAPI");
            Class<?> waystone=Class.forName("net.blay09.mods.waystones.api.Waystone");
            Optional<?> found=(Optional<?>)api.getMethod("getWaystoneAt",ServerLevel.class,BlockPos.class).invoke(null,level,pos);
            if(found.isPresent())api.getMethod("removeWaystoneFromDatabase",net.minecraft.server.MinecraftServer.class,waystone).invoke(null,level.getServer(),found.get());
        }catch(ReflectiveOperationException error){throw new IllegalStateException("Waystones 事务清理失败",error);}
    }
}
