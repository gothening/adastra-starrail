package dev.adastra.starrail.common.registry;

import dev.adastra.starrail.StarRail;
import dev.adastra.starrail.common.npc.ExpressNpc;
import dev.adastra.starrail.common.structure.StructureService;
import dev.adastra.starrail.common.travel.TravelService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import static net.minecraft.commands.Commands.literal;

public final class ModContent {
    public static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(StarRail.ID);
    public static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(StarRail.ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,StarRail.ID);
    public static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,StarRail.ID);
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS=DeferredRegister.create(Registries.SOUND_EVENT,StarRail.ID);
    public static final DeferredHolder<net.minecraft.sounds.SoundEvent,net.minecraft.sounds.SoundEvent> NPC_INTERACT=SOUNDS.register("npc_interact",()->net.minecraft.sounds.SoundEvent.createVariableRangeEvent(StarRail.id("npc_interact")));
    public static final DeferredHolder<Block,Block> DOOR=BLOCKS.register("express_door",()->new Furniture(BlockBehaviour.Properties.of().strength(-1,3600000).sound(SoundType.METAL).noOcclusion(),true));
    public static final DeferredHolder<Block,Block> SOFA=BLOCKS.register("sofa",()->new Furniture(BlockBehaviour.Properties.of().strength(3).sound(SoundType.WOOL).noOcclusion(),false));
    // Never placed by gameplay: it only carries the resource-pack driven Pom-Pom model (see NpcRenderer).
    public static final DeferredHolder<Block,Block> POM_POM=BLOCKS.register("pom_pom",()->new Block(BlockBehaviour.Properties.of().strength(-1,3600000).noOcclusion()));
    public static final DeferredHolder<Item,Item> COMPONENT=ITEMS.register("train_component",()->new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item,BlockItem> DOOR_ITEM=ITEMS.register("express_door",()->new BlockItem(DOOR.get(),new Item.Properties()));
    public static final DeferredHolder<Item,BlockItem> SOFA_ITEM=ITEMS.register("sofa",()->new BlockItem(SOFA.get(),new Item.Properties()));
    public static final DeferredHolder<EntityType<?>,EntityType<ExpressNpc>> NPC=ENTITIES.register("express_npc",()->EntityType.Builder.of(ExpressNpc::new,MobCategory.MISC).sized(.65f,1.9f).clientTrackingRange(10).build(StarRail.ID+":express_npc"));
    public static final DeferredHolder<EntityType<?>,EntityType<dev.adastra.starrail.common.train.TrainHull>> HULL=ENTITIES.register("train_hull",()->EntityType.Builder.of(dev.adastra.starrail.common.train.TrainHull::new,MobCategory.MISC).sized(4f,6f).noSummon().fireImmune().clientTrackingRange(10).updateInterval(20).build(StarRail.ID+":train_hull"));
    public static final DeferredHolder<EntityType<?>,EntityType<dev.adastra.starrail.common.train.TrainCollider>> COLLIDER=ENTITIES.register("train_collider",()->EntityType.Builder.of(dev.adastra.starrail.common.train.TrainCollider::new,MobCategory.MISC).sized(4f,6f).noSummon().fireImmune().clientTrackingRange(10).updateInterval(20).build(StarRail.ID+":train_collider"));
    public static void register(IEventBus bus) {
        BLOCKS.register(bus); ITEMS.register(bus); ENTITIES.register(bus); TABS.register(bus); SOUNDS.register(bus);
        TABS.register("express",()->CreativeModeTab.builder().title(Component.literal("Ad Astra：星穹铁道")).icon(()->new ItemStack(COMPONENT.get()))
            .displayItems((parameters,output)->{output.accept(COMPONENT.get());output.accept(DOOR_ITEM.get());output.accept(SOFA_ITEM.get());}).build());
        bus.addListener((EntityAttributeCreationEvent event)->event.put(NPC.get(),ExpressNpc.attributes().build()));
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock event) {
        BlockState state=event.getLevel().getBlockState(event.getPos());
        boolean door=state.is(DOOR.get()), sofa=state.is(SOFA.get()), component=event.getItemStack().is(COMPONENT.get());
        if (!door && !sofa && !component) return;
        event.setCanceled(true); event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (player.distanceToSqr(event.getPos().getCenter())>64) return;
        if (door) { TravelService.useDoor(player,event.getPos()); return; }
        if (sofa) {
            if (player.isPassenger()) return;
            ServerLevel level=player.serverLevel();
            if (!level.getEntitiesOfClass(ArmorStand.class,new net.minecraft.world.phys.AABB(event.getPos()).inflate(.5),a->a.getTags().contains("express_seat")).isEmpty()) return;
            ArmorStand seat=new ArmorStand(level,event.getPos().getX()+.5,event.getPos().getY()+.2,event.getPos().getZ()+.5);
            seat.setInvisible(true); seat.setNoGravity(true); seat.setInvulnerable(true);
            var seatTag=seat.saveWithoutId(new net.minecraft.nbt.CompoundTag());seatTag.putBoolean("Marker",true);seat.load(seatTag);seat.addTag("express_seat");
            if (level.addFreshEntity(seat) && !player.startRiding(seat,true)) seat.discard();
            return;
        }
        if (!player.isCreative() && !player.hasPermissions(2)) { message(player,"生成组件仅限创造模式或管理员使用"); return; }
        if (TravelService.inTrain(player)) { message(player,"列车维度内禁止放置结构"); return; }
        if (event.getFace()!=Direction.UP) { message(player,"请对地面上表面使用"); return; }
        Rotation rotation=switch (player.getDirection()) { case SOUTH->Rotation.NONE; case WEST->Rotation.CLOCKWISE_90; case NORTH->Rotation.CLOCKWISE_180; default->Rotation.COUNTERCLOCKWISE_90; };
        try {
            StructureService.place(player.serverLevel(),player,"train",event.getPos().above(),rotation,"manual:"+UUID.randomUUID(),true);
            message(player,"列车结构生成完成");
        } catch (RuntimeException failure) { message(player,"生成中止："+failure.getMessage()); StarRail.LOG.debug("Manual structure aborted",failure); }
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("starrail").requires(s->s.hasPermission(2))
            .then(literal("component").executes(c->{ServerPlayer p=c.getSource().getPlayerOrException();p.getInventory().placeItemBackInInventory(new ItemStack(COMPONENT.get()));return 1;}))
            .then(literal("enter").executes(c->{TravelService.enter(c.getSource().getPlayerOrException());return 1;}))
            .then(literal("return").executes(c->{TravelService.leave(c.getSource().getPlayerOrException());return 1;}))
            .then(literal("train").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                dev.adastra.starrail.common.train.TrainRig.place(p.serverLevel(),p.position());
                message(p,"已在当前位置生成列车模型与碰撞/交互代理");
                return 1;
            }))
            .then(literal("dock").then(literal("clear").executes(c->{
                ServerPlayer p=c.getSource().getPlayerOrException();
                ServerLevel level=p.serverLevel();
                var data=dev.adastra.starrail.common.travel.ExpressData.get(p.getServer());
                var blueprint=dev.adastra.starrail.common.structure.Blueprint.load("dock");
                int blocks=0,sites=0;
                for(String key: java.util.List.copyOf(data.instances.getAllKeys())){
                    if(!key.startsWith("dock:"))continue;
                    String value=data.instances.getString(key);
                    int at=value.indexOf('@');if(at<0)continue;
                    if(!value.substring(0,at).equals(level.dimension().location().toString()))continue;
                    BlockPos origin=shortPos(value.substring(at+1));if(origin==null)continue;
                    var anchor=dev.adastra.starrail.common.train.TrainRig.anchorFor(origin);
                    dev.adastra.starrail.common.train.TrainRig.clear(level,anchor);
                    blocks+=dev.adastra.starrail.common.station.DockSweep.clear(level,origin);
                    // Written directly: StructureService refuses a volume with the player standing in it.
                    blueprint.blocks().forEach((local,state)->level.setBlock(blueprint.world(origin,local,Rotation.NONE),state,18));
                    dev.adastra.starrail.common.train.TrainRig.place(level,anchor);
                    sites++;
                }
                message(p,sites==0?"本维度没有已生成的列车站台":"已清空并重建 "+sites+" 处停靠区，移除 "+blocks+" 个方块，只留 2x3 登车板");
                return sites;
            }))));
    }
    /** Parses the {@code (x, y, z)} form written by {@link BlockPos#toShortString()}. */
    private static BlockPos shortPos(String text) {
        String[] parts=text.trim().replace("(","").replace(")","").split(",");
        if(parts.length!=3)return null;
        try{return new BlockPos(Integer.parseInt(parts[0].trim()),Integer.parseInt(parts[1].trim()),Integer.parseInt(parts[2].trim()));}
        catch(NumberFormatException error){return null;}
    }
    public static void message(ServerPlayer player,String text) { player.displayClientMessage(Component.literal(text),false); }
    private static final class Furniture extends Block {
        private static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING=net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;
        private final boolean door;
        Furniture(BlockBehaviour.Properties properties,boolean door){super(properties);this.door=door;registerDefaultState(stateDefinition.any().setValue(FACING,Direction.SOUTH));}
        @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block,BlockState> builder){builder.add(FACING);}
        @Override protected BlockState rotate(BlockState state,Rotation rotation){return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));}
        @Override protected BlockState mirror(BlockState state,net.minecraft.world.level.block.Mirror mirror){return rotate(state,mirror.getRotation(state.getValue(FACING)));}
        @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context){return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());}
        @Override protected VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
            Direction facing=state.getValue(FACING);
            if(door)return facing.getAxis()==Direction.Axis.X?Block.box(6,0,0,10,16,16):Block.box(0,0,6,16,16,10);
            VoxelShape back=switch(facing){case NORTH->Block.box(0,8,0,16,16,4);case WEST->Block.box(0,8,0,4,16,16);case EAST->Block.box(12,8,0,16,16,16);default->Block.box(0,8,12,16,16,16);};
            return Shapes.or(Block.box(0,0,0,16,8,16),back);
        }
    }
}
