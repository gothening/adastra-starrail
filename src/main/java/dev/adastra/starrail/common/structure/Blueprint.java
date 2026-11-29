package dev.adastra.starrail.common.structure;

import com.google.gson.*;
import dev.adastra.starrail.StarRail;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/** Data-only rectangular fills; a full volume (including interior air) is always reserved. */
public record Blueprint(String id, int x, int y, int z, Map<BlockPos, BlockState> blocks, Map<BlockPos,BlockState> preserved, JsonObject metadata) {
    private static final Map<String, Blueprint> CACHE = new HashMap<>();
    public static Blueprint load(String name) {
        return CACHE.computeIfAbsent(name, key -> {
            String path = "/data/" + StarRail.ID + "/blueprints/" + key + ".json";
            try (var input = Objects.requireNonNull(Blueprint.class.getResourceAsStream(path), path);
                 var reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
                JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray size = json.getAsJsonArray("size");
                Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
                for (JsonElement element : json.getAsJsonArray("fills")) {
                    JsonObject fill = element.getAsJsonObject();
                    ResourceLocation id = ResourceLocation.parse(fill.get("block").getAsString());
                    if (!BuiltInRegistries.BLOCK.containsKey(id)) throw new IllegalArgumentException("未知方块 " + id);
                    BlockState state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
                    if (fill.has("properties")) for (var prop : fill.getAsJsonObject("properties").entrySet()) {
                        Property<?> property = state.getBlock().getStateDefinition().getProperty(prop.getKey());
                        if (property == null) throw new IllegalArgumentException("未知属性 " + prop.getKey());
                        state = set(state, property, prop.getValue().getAsString());
                    }
                    JsonArray a = fill.getAsJsonArray("from"), b = fill.getAsJsonArray("to");
                    for (BlockPos pos : BlockPos.betweenClosed(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(), b.get(0).getAsInt(), b.get(1).getAsInt(), b.get(2).getAsInt())) {
                        if (state.isAir()) blocks.remove(pos); else blocks.put(pos.immutable(), state);
                    }
                }
                Map<BlockPos,BlockState> preserved=new HashMap<>();
                if(json.has("preserve"))for(JsonElement element:json.getAsJsonArray("preserve")){
                    JsonObject support=element.getAsJsonObject();JsonArray p=support.getAsJsonArray("pos");
                    BlockState state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse(support.get("block").getAsString())).defaultBlockState();
                    if(support.has("properties"))for(var prop:support.getAsJsonObject("properties").entrySet())state=set(state,Objects.requireNonNull(state.getBlock().getStateDefinition().getProperty(prop.getKey())),prop.getValue().getAsString());
                    preserved.put(new BlockPos(p.get(0).getAsInt(),p.get(1).getAsInt(),p.get(2).getAsInt()),state);
                }
                if(preserved.keySet().stream().anyMatch(blocks::containsKey))throw new IllegalArgumentException("原生支撑不能出现在写入清单中");
                Blueprint result = new Blueprint(key, size.get(0).getAsInt(), size.get(1).getAsInt(), size.get(2).getAsInt(), blocks, preserved, json);
                if (result.x < 1 || result.y < 1 || result.z < 1 || (long)result.x * result.y * result.z > 65536) throw new IllegalArgumentException("模板尺寸越界");
                for (BlockPos p : blocks.keySet()) if (p.getX()<0 || p.getY()<0 || p.getZ()<0 || p.getX()>=result.x || p.getY()>=result.y || p.getZ()>=result.z) throw new IllegalArgumentException("模板方块越界");
                return result;
            } catch (Exception exception) { throw new IllegalStateException("无法载入模板 " + name, exception); }
        });
    }
    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }
    public BlockPos world(BlockPos origin, BlockPos local, Rotation rotation) {
        GridRotation.Point p = GridRotation.rotate(local.getX(), local.getY(), local.getZ(), rotation.ordinal());
        return origin.offset(p.x(), p.y(), p.z());
    }
    public List<BlockPos> volume(BlockPos origin, Rotation rotation) {
        List<BlockPos> list = new ArrayList<>(x*y*z);
        for (BlockPos pos : BlockPos.betweenClosed(0,0,0,x-1,y-1,z-1)) list.add(world(origin,pos,rotation));
        return list;
    }
}
