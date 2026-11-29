package dev.adastra.starrail.common.structure;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.travel.ExpressData;
import dev.adastra.starrail.common.compat.waystones.WaystonesBridge;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class StructureService {
    private StructureService() {}
    public static void place(ServerLevel level, ServerPlayer actor, String template, BlockPos origin, Rotation rotation, String instanceKey, boolean groundRequired) {
        Blueprint bp = Blueprint.load(template);
        List<BlockPos> volume = bp.volume(origin, rotation);
        // Check chunks and bounds before reading a block or entity in the reserved volume.
        for (BlockPos p : volume) {
            if (level.isOutsideBuildHeight(p) || !level.getWorldBorder().isWithinBounds(p)) fail("超出世界边界或建造高度："+p.toShortString());
            if (!level.hasChunkAt(p)) fail("结构范围包含未加载区块："+p.toShortString());
        }
        if (groundRequired && !level.getBlockState(origin.below()).isFaceSturdy(level, origin.below(), net.minecraft.core.Direction.UP)) fail("原点下方缺少支撑");
        BlockPos opposite = bp.world(origin, new BlockPos(bp.x()-1,bp.y()-1,bp.z()-1),rotation);
        AABB bounds = new AABB(Math.min(origin.getX(),opposite.getX()),Math.min(origin.getY(),opposite.getY()),Math.min(origin.getZ(),opposite.getZ()),Math.max(origin.getX(),opposite.getX())+1,Math.max(origin.getY(),opposite.getY())+1,Math.max(origin.getZ(),opposite.getZ())+1);
        if (!level.getEntities((net.minecraft.world.entity.Entity)null, bounds, entity -> !entity.isSpectator() && !entity.isRemoved()).isEmpty()) fail("结构范围被实体占用（包括玩家自身）");
        ExpressData data = ExpressData.get(level.getServer());
        if (data.instances.contains(instanceKey)) fail("结构实例已存在");
        List<PlacementTransaction.Change<BlockPos, BlockState>> changes = new ArrayList<>();
        var waystone=WaystonesBridge.plan(bp,origin,rotation);
        Map<BlockPos,BlockState> preserved=new HashMap<>();
        bp.preserved().forEach((p,state)->preserved.put(bp.world(origin,p,rotation),state.rotate(rotation)));
        for (var block : bp.blocks().entrySet()) {
            BlockPos p = bp.world(origin, block.getKey(), rotation);
            changes.add(new PlacementTransaction.Change<>(p, level.getBlockState(p), block.getValue().rotate(rotation)));
        }
        if(waystone!=null){
            changes.add(new PlacementTransaction.Change<>(waystone.pos(),level.getBlockState(waystone.pos()),waystone.lower()));
            changes.add(new PlacementTransaction.Change<>(waystone.pos().above(),level.getBlockState(waystone.pos().above()),waystone.upper()));
        }
        String transactionId = UUID.randomUUID().toString();
        new PlacementTransaction<BlockPos, BlockState>().execute(new PlacementTransaction.World<>() {
            public void check(BlockPos p) {
                if(preserved.containsKey(p)){
                    if(!level.getBlockState(p).equals(preserved.get(p)))fail("原生接驳支撑与已审计模板不符："+p.toShortString());
                    // Explicit immutable supports: checked, never written or journaled.
                } else if (!level.getBlockState(p).isAir() || level.getBlockEntity(p)!=null || !level.getFluidState(p).isEmpty()) fail("方块冲突："+p.toShortString());
                if (actor != null) {
                    if (!level.mayInteract(actor,p)) fail("没有建造权限："+p.toShortString());
                    BlockEvent.EntityPlaceEvent permission = new BlockEvent.EntityPlaceEvent(BlockSnapshot.create(level.dimension(),level,p),level.getBlockState(p.below()),actor);
                    if (NeoForge.EVENT_BUS.post(permission).isCanceled()) fail("领地或保护规则拒绝放置："+p.toShortString());
                }
            }
            public BlockState read(BlockPos p) { return level.getBlockState(p); }
            public void write(BlockPos p, BlockState state) {
                if (!level.setBlock(p,state,18) && !level.getBlockState(p).equals(state)) fail("方块写入失败："+p.toShortString());
            }
            public void journal(List<PlacementTransaction.Change<BlockPos, BlockState>> list) {
                CompoundTag journal = new CompoundTag(); journal.putString("dimension",level.dimension().location().toString());
                if(waystone!=null)journal.putLong("waystone",waystone.pos().asLong());
                ListTag blocks = new ListTag();
                for (var change : list) {
                    CompoundTag block = new CompoundTag(); block.putLong("pos",change.position().asLong());
                    block.put("state",NbtUtils.writeBlockState(change.before())); blocks.add(block);
                }
                journal.put("blocks",blocks); data.journals.put(transactionId,journal); data.flush(level.getServer());
            }
            public void commit() {
                WaystonesBridge.initialize(level,waystone);
                data.instances.putString(instanceKey,level.dimension().location()+"@"+origin.toShortString());
                CompoundTag journal = data.journals.getCompound(transactionId).copy();
                data.journals.remove(transactionId);
                try { data.flush(level.getServer()); }
                catch (RuntimeException failure) { data.instances.remove(instanceKey); data.journals.put(transactionId,journal); throw failure; }
            }
            public void abort() { data.journals.remove(transactionId); data.flush(level.getServer()); }
            public void beforeRollback(){if(waystone!=null)WaystonesBridge.cleanup(level,waystone.pos());}
        }, volume, changes);
    }
    public static void recover(MinecraftServer server) {
        ExpressData data = ExpressData.get(server);
        for (String key : Set.copyOf(data.journals.getAllKeys())) {
            CompoundTag journal = data.journals.getCompound(key);
            ResourceLocation dimension=ResourceLocation.tryParse(journal.getString("dimension"));
            ServerLevel level = dimension==null?null:server.getLevel(ResourceKey.create(Registries.DIMENSION,dimension));
            if (level==null) { StarRail.LOG.error("Cannot recover structure journal {}: missing dimension",key); continue; }
            try {
                if(journal.contains("waystone"))WaystonesBridge.cleanup(level,BlockPos.of(journal.getLong("waystone")));
                ListTag blocks = journal.getList("blocks",Tag.TAG_COMPOUND);
                for (int i=blocks.size()-1;i>=0;i--) {
                    CompoundTag block = blocks.getCompound(i); BlockPos pos=BlockPos.of(block.getLong("pos"));
                    level.getChunkAt(pos);
                    BlockState before=NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),block.getCompound("state"));
                    if (!level.setBlock(pos,before,18) && !level.getBlockState(pos).equals(before)) fail("恢复写入失败");
                }
                data.journals.remove(key); data.flush(server);
            } catch (RuntimeException failure) { StarRail.LOG.error("Structure journal {} retained for recovery",key,failure); }
        }
    }
    private static void fail(String reason) { throw new IllegalStateException(reason); }
}
