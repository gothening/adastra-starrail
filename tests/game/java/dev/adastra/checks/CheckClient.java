package dev.adastra.checks;

import com.mojang.logging.LogUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Stage-4 acceptance driver. Runs inside the real client tick loop, so every check below is the
 * same code path a player's click takes: real ray trace, real interact packet, real integrated
 * server, real rendered frame captured with {@link Screenshot}.
 *
 * <p>World mutation goes through the integrated server's own command dispatcher as the player,
 * because OS-level input injection cannot reach this desktop session's game window.
 *
 * <p>The second client ({@code ExpressTesterTwo}) only joins the LAN world and stands still; the
 * host client makes every assertion about it through the server player list, so the two processes
 * need no channel of their own.
 */
@Mod(value = "express_checks", dist = Dist.CLIENT)
public final class CheckClient {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String TRAIN_DIM = "adastra_starrail:astral_express";
    private static final String GUEST = "ExpressTesterTwo";
    private static final int LAN_PORT = 25565;
    /** Dock geometry: floor surface and hull anchor share y, exactly like dock.json (floor y=1, anchor y=2). */
    private static final double PAD_Y = 201, WALK_Y = 202;
    private int phase, lastPhase, wait, guard, tries, settle, openTries, connectTries, guestTicks, clock;
    private double walkStart;
    private String guestDim;
    private Vec3 guestPos;
    private GameType guestMode;
    private Entity doorHit;

    public CheckClient() { NeoForge.EVENT_BUS.addListener(this::tick); }

    private void tick(ClientTickEvent.Post event) {
        clock++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            if (phase == 0) enterWorld(mc);
            return;
        }
        if (GUEST.equals(mc.player.getGameProfile().getName())) { guest(mc); return; }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server == null) return;
        if (wait > 0) { wait--; return; }
        if (phase != lastPhase) { lastPhase = phase; guard = 0; }
        if (phase > 0 && ++guard > 900) { LOG.error("STAGE4_CLIENT FAIL timeout in phase {}", phase); mc.stop(); return; }
        switch (phase) {
            case 0 -> setup(mc, server);
            case 1 -> awaitRig(mc);
            case 2 -> aimDoor(mc);
            case 3 -> reportAim(mc, "door");
            case 4 -> useDoor(mc);
            case 5 -> secondClick(mc);
            case 6 -> awaitDimension(mc, TRAIN_DIM, "door click entered the train dimension; the follow-up click did not flip it back", 7);
            case 7 -> { insideCloseup(mc, server, 5.5, 65, 7.5, 270); phase = 30; }
            case 30 -> shot(mc, "stage4_pompom.png", 31);
            case 31 -> { insideCloseup(mc, server, 1.5, 65, 13.5, 270); phase = 32; }
            case 32 -> shot(mc, "stage4_himeko.png", 8);
            case 8 -> shot(mc, "stage4_6_train_interior.png", 9);
            case 9 -> leaveTrain(mc, server);
            case 10 -> awaitDimension(mc, "minecraft:overworld", "return restored the overworld", 11);
            case 11 -> aimHull(mc, server);
            case 12 -> useHull(mc);
            case 13 -> awaitUnchanged(mc);
            case 14 -> startWalk(mc, server);
            case 15 -> walking(mc);
            case 16 -> reportWalk(mc);
            case 17 -> view(mc, -38.0, 212.0, 24.0, -90, 8, 40);
            case 18 -> shot(mc, "stage4_9_train_wide.png", 19);
            case 19 -> view(mc, -12.0, 205.5, 10.0, -90, 2, 25);
            case 20 -> shot(mc, "stage4_10_train_side.png", 21);
            case 21 -> view(mc, -8.0, 204.0, -11.0, -35, 4, 25);
            case 22 -> shot(mc, "stage4_11_train_front.png", 23);
            case 23 -> publishAndAim(mc, server);
            case 24 -> awaitGuest(mc, server);
            case 25 -> guestDoorClick(mc);
            case 26 -> checkIsolation(mc, server, false);
            case 27 -> checkIsolation(mc, server, true);
            case 28 -> finish(mc);
            default -> { }
        }
    }

    /** The client starts on the title screen; load the test world (or join the LAN) without OS input. */
    private void enterWorld(Minecraft mc) {
        if (GUEST.equals(mc.getUser().getName())) { joinLan(mc); return; }
        if (mc.screen instanceof net.minecraft.client.gui.screens.TitleScreen
                || mc.screen instanceof net.minecraft.client.gui.screens.worldselection.SelectWorldScreen) {
            if (openTries++ > 6) { LOG.error("STAGE4_CLIENT FAIL could not open world"); mc.stop(); return; }
            LOG.info("STAGE4_CLIENT opening world 'New World' (attempt {})", openTries);
            mc.createWorldOpenFlows().openWorld("New World", () -> LOG.error("STAGE4_CLIENT world open failed"));
            return;
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen backup) {
            String confirm = net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinConfirmButton").getString();
            backup.children().stream().filter(net.minecraft.client.gui.components.AbstractButton.class::isInstance)
                    .map(net.minecraft.client.gui.components.AbstractButton.class::cast)
                    .filter(button -> button.getMessage().getString().equals(confirm)).findFirst()
                    .ifPresent(button -> { button.onPress(); LOG.info("STAGE4_CLIENT backup prompt confirmed"); });
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen prompt) {
            List<net.minecraft.client.gui.components.AbstractButton> buttons = prompt.children().stream()
                    .filter(net.minecraft.client.gui.components.AbstractButton.class::isInstance)
                    .map(net.minecraft.client.gui.components.AbstractButton.class::cast).toList();
            LOG.info("STAGE4_CLIENT prompt '{}' buttons={}", prompt.getTitle().getString(),
                    buttons.stream().map(b -> b.getMessage().getString()).toList());
            if (!buttons.isEmpty() && openTries++ < 4) buttons.getFirst().onPress();
        }
    }

    /** Guest role: join the host's LAN world, then sit still and report where it is. */
    private void joinLan(Minecraft mc) {
        if (mc.screen instanceof net.minecraft.client.gui.screens.DisconnectedScreen fail) {
            List<net.minecraft.client.gui.components.AbstractButton> buttons = fail.children().stream()
                    .filter(net.minecraft.client.gui.components.AbstractButton.class::isInstance)
                    .map(net.minecraft.client.gui.components.AbstractButton.class::cast).toList();
            LOG.info("STAGE4_CLIENT GUEST connect failed, buttons={}",
                    buttons.stream().map(b -> b.getMessage().getString()).toList());
            if (!buttons.isEmpty()) buttons.getFirst().onPress();
            return;
        }
        // Retry from whatever menu we are on, every 2 s, until the host publishes the LAN world.
        if (clock % 40 != 0) return;
        if (connectTries++ > 150) { LOG.error("STAGE4_CLIENT FAIL guest never reached the LAN world"); mc.stop(); return; }
        LOG.info("STAGE4_CLIENT GUEST connecting to localhost:{} (attempt {})", LAN_PORT, connectTries);
        var address = net.minecraft.client.multiplayer.resolver.ServerAddress.parseString("localhost:" + LAN_PORT);
        var data = new net.minecraft.client.multiplayer.ServerData("stage4-lan",
                "localhost:" + LAN_PORT, net.minecraft.client.multiplayer.ServerData.Type.LAN);
        net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
                new net.minecraft.client.gui.screens.TitleScreen(), mc, address, data, false, null);
        guestTicks = 0;
    }

    private void guest(Minecraft mc) {
        if (++guestTicks % 100 != 0) return;
        LOG.info("STAGE4_CLIENT GUEST alive dim={} pos={} mode={}",
                mc.level.dimension().location(), mc.player.position(), mc.gameMode.getPlayerMode());
        if (guestTicks > 1800) { LOG.info("STAGE4_CLIENT GUEST leaving after 90s"); mc.stop(); }
    }

    private void setup(Minecraft mc, MinecraftServer server) {
        ServerLevel level = server.overworld();
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp == null) { LOG.error("STAGE4_CLIENT FAIL no server player"); mc.stop(); return; }
        boolean displaced = !sp.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD);
        if (displaced) sp.teleportTo(server.overworld(), 0.0, WALK_Y, 0.0, -90f, 0f);
        for (int x = -8; x <= 8; x++) for (int z = -4; z <= 8; z++)
            level.setBlockAndUpdate(new BlockPos(x, (int) PAD_Y, z), Blocks.SMOOTH_STONE.defaultBlockState());
        run(sp, "gamemode creative");
        run(sp, "time set noon");
        run(sp, "gamerule doDaylightCycle false");
        sp.setGameMode(GameType.CREATIVE);
        sp.setYRot(-90); sp.setXRot(0);
        sp.teleportTo(0.0, WALK_Y, 0.0);
        run(sp, "starrail train");
        sp.setYRot(-90); sp.setXRot(12.5f);
        sp.teleportTo(-1.5, WALK_Y, 0.0);
        LOG.info("STAGE4_CLIENT SETUP pad y={} walk y={} anchor=(0,{},0) dimension={}",
                PAD_Y, WALK_Y, WALK_Y, level.dimension().location());
        // A player parked inside the train scene at login aborts its first generation; the retry gate
        // is 200 ticks, so give it room to expire before clicking the door.
        phase = 1; wait = displaced ? 260 : 40;
    }

    private void awaitRig(Minecraft mc) {
        List<Interaction> doors = doors(mc);
        List<Entity> hulls = hulls(mc, 40);
        if (doors.isEmpty() || hulls.isEmpty()) {
            if (++tries > 20) { LOG.error("STAGE4_CLIENT FAIL rig not visible client-side doors={} hulls={}", doors.size(), hulls.size()); mc.stop(); }
            else wait = 10;
            return;
        }
        LOG.info("STAGE4_CLIENT RIG doors={} hulls={} doorBox={} hullBox={}", doors.size(), hulls.size(),
                doors.getFirst().getBoundingBox(), hulls.getFirst().getBoundingBox());
        tries = 0; phase = 2; wait = 5;
    }

    private void aimDoor(Minecraft mc) {
        lookAround(mc, -90, 12.5f);
        phase = 3; wait = 3;
    }

    private void reportAim(Minecraft mc, String tag) {
        HitResult hit = mc.hitResult;
        String what = "null";
        if (hit instanceof EntityHitResult entity) what = "entity " + entity.getEntity().getType().toShortString() + " box=" + entity.getEntity().getBoundingBox();
        else if (hit instanceof BlockHitResult block) what = "block " + block.getBlockPos().toShortString() + " " + mc.level.getBlockState(block.getBlockPos()).getBlock();
        LOG.info("STAGE4_CLIENT AIM {} eye={} dir={} hit={} -> {}", tag, mc.player.getEyePosition(),
                mc.player.getLookAngle(), hit == null ? "none" : hit.getType(), what);
        grab(mc, "stage4_" + tag + "_aim.png");
        phase++;
        wait = 2;
    }

    private void useDoor(Minecraft mc) {
        Entity door = doorProxy(mc);
        if (door == null) { LOG.error("STAGE4_CLIENT FAIL crosshair did not hit the door proxy, aborting"); mc.stop(); return; }
        doorHit = door;
        mc.gameMode.interact(mc.player, door, InteractionHand.MAIN_HAND);
        LOG.info("STAGE4_CLIENT USE door proxy sent (same packet a right click sends)");
        tries = 0; phase = 5; wait = 3;
    }

    /** Second click 3 ticks later: inside the 10 tick travel cooldown, so it must not bounce back. */
    private void secondClick(Minecraft mc) {
        Entity door = doorProxy(mc);
        if (door == null) door = doorHit;
        if (door != null) {
            LOG.info("STAGE4_CLIENT USE second click 3 ticks later target dist2={} (client drops entity clicks beyond 36)",
                    mc.player.distanceToSqr(door));
            mc.gameMode.interact(mc.player, door, InteractionHand.MAIN_HAND);
        }
        tries = 0; phase = 6; wait = 40;
    }

    private void awaitDimension(Minecraft mc, String expected, String message, int next) {
        String actual = mc.level.dimension().location().toString();
        if (actual.equals(expected)) {
            LOG.info("STAGE4_CLIENT PASS {} (dimension={} position={})", message, actual, mc.player.position());
            tries = 0; phase = next; wait = 20;
        } else if (++tries > 15) {
            LOG.error("STAGE4_CLIENT FAIL expected dimension {} but still {}", expected, actual);
            mc.stop();
        } else wait = 20;
    }

    /** Stands the player in front of an NPC inside the carriage for a readable close-up. */
    private void insideCloseup(Minecraft mc, MinecraftServer server, double x, double y, double z, float yaw) {
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) { sp.setYRot(yaw); sp.setXRot(0); sp.teleportTo(x, y, z); }
        lookAround(mc, yaw, 0);
        wait = 15;
    }

    private void lookAround(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw); mc.player.setXRot(pitch);
        mc.player.yRotO = yaw; mc.player.xRotO = pitch;
        wait = 10;
    }

    private void shot(Minecraft mc, String name, int next) {
        grab(mc, name);
        phase = next; wait = 5;
    }

    private void leaveTrain(Minecraft mc, MinecraftServer server) {
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) run(sp, "starrail return");
        LOG.info("STAGE4_CLIENT USE /starrail return");
        tries = 0; phase = 10; wait = 40;
    }

    private void aimHull(Minecraft mc, MinecraftServer server) {
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) { sp.setYRot(-90); sp.setXRot(0); sp.teleportTo(-3.0, WALK_Y, 3.0); }
        lookAround(mc, -90, 0);
        phase = 12; wait = 20;
    }

    private void useHull(Minecraft mc) {
        reportAim(mc, "hull");
        // Click the train body itself, not just empty air: proves the handler only accepts the door.
        hulls(mc, 6).stream().findFirst().ifPresent(hull -> {
            mc.gameMode.interact(mc.player, hull, InteractionHand.MAIN_HAND);
            LOG.info("STAGE4_CLIENT USE hull body click sent to {} at {}", hull.getType().toShortString(), hull.position());
        });
        phase = 13; wait = 25;
    }

    /** The assertion is that a click on the body did not change dimension. */
    private void awaitUnchanged(Minecraft mc) {
        String dim = mc.level.dimension().location().toString();
        if (dim.equals(TRAIN_DIM)) {
            LOG.error("STAGE4_CLIENT FAIL non-door click travelled to the train");
            mc.stop();
        } else {
            LOG.info("STAGE4_CLIENT PASS non-door click left the player in {} (crosshair={})", dim,
                    mc.hitResult == null ? "none" : mc.hitResult.getType());
            phase = 14; wait = 10;
        }
    }

    private void startWalk(Minecraft mc, MinecraftServer server) {
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) { sp.setYRot(-90); sp.setXRot(0); sp.teleportTo(-4.0, WALK_Y, 3.0); }
        lookAround(mc, -90, 0);
        tries = 0;
        phase = 15; wait = 15;
    }

    private void walking(Minecraft mc) {
        if (tries == 0) walkStart = mc.player.getX();
        mc.options.keyUp.setDown(true);
        if (++tries < 50) { wait = 1; return; }
        mc.options.keyUp.setDown(false);
        LOG.info("STAGE4_CLIENT WALK start x={} end x={} y={} z={}", walkStart, mc.player.getX(), mc.player.getY(), mc.player.getZ());
        phase = 16; wait = 5;
    }

    private void reportWalk(Minecraft mc) {
        double x = mc.player.getX();
        // hull west face is anchor.x+0.475; the player half width is 0.3, so it must stop before 0.475.
        boolean moved = x > walkStart + 0.5, blocked = x < 0.475;
        if (moved && blocked) LOG.info("STAGE4_CLIENT PASS hull blocks the player at x={} (west face x=0.475)", x);
        else LOG.error("STAGE4_CLIENT FAIL walk moved={} blocked={} x={}", moved, blocked, x);
        grab(mc, "stage4_8_after_walk.png");
        phase = 17; wait = 5;
    }

    private void view(Minecraft mc, double x, double y, double z, float yaw, float pitch, int settle) {
        ServerPlayer sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) {
            sp.getAbilities().flying = true;
            sp.onUpdateAbilities();
            sp.setYRot(yaw); sp.setXRot(pitch);
            sp.teleportTo(x, y, z);
        }
        lookAround(mc, yaw, pitch);
        phase++;
        wait = settle;
    }

    // ---- multiplayer: host publishes LAN, a real second client joins, state must stay isolated ----

    private void publishAndAim(Minecraft mc, MinecraftServer server) {
        boolean published = server.isPublished() || server.publishServer(GameType.CREATIVE, false, LAN_PORT);
        LOG.info("STAGE4_CLIENT LAN published={} port={} players={}", published, LAN_PORT, server.getPlayerList().getPlayerCount());
        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (sp != null) { sp.setYRot(-90); sp.setXRot(12.5f); sp.teleportTo(-1.5, WALK_Y, 0.0); }
        lookAround(mc, -90, 12.5f);
        tries = 0; settle = 0; phase = 24; wait = 40;
    }

    private void awaitGuest(Minecraft mc, MinecraftServer server) {
        List<ServerPlayer> others = server.getPlayerList().getPlayers().stream()
                .filter(p -> !p.getUUID().equals(mc.player.getUUID())).toList();
        if (others.isEmpty()) {
            if (++tries > 40) { LOG.error("STAGE4_CLIENT FAIL no second player joined within 40s"); mc.stop(); }
            else wait = 20;
            return;
        }
        ServerPlayer guest = others.getFirst();
        ServerPlayer host = server.getPlayerList().getPlayer(mc.player.getUUID());
        if (host != null) run(host, "tp " + guest.getGameProfile().getName() + " -5 " + (int) WALK_Y + " 3");
        if (settle++ < 3) { wait = 20; return; }
        settle = 0;
        guestDim = guest.level().dimension().location().toString();
        guestPos = guest.position();
        guestMode = guest.gameMode.getGameModeForPlayer();
        LOG.info("STAGE4_CLIENT GUEST joined name={} dim={} pos={} mode={}", guest.getGameProfile().getName(), guestDim, guestPos, guestMode);
        tries = 0; phase = 25; wait = 20;
    }

    private void guestDoorClick(Minecraft mc) {
        Entity door = doorProxy(mc);
        if (door == null) { LOG.error("STAGE4_CLIENT FAIL host lost the door proxy in the multiplayer step"); mc.stop(); return; }
        mc.gameMode.interact(mc.player, door, InteractionHand.MAIN_HAND);
        LOG.info("STAGE4_CLIENT USE host door click sent with a second player online");
        tries = 0; phase = 26; wait = 40;
    }

    /** Host-side assertion over both server players; {@code returning} false checks entry, true the trip back. */
    private void checkIsolation(Minecraft mc, MinecraftServer server, boolean returning) {
        ServerPlayer guest = server.getPlayerList().getPlayers().stream()
                .filter(p -> !p.getUUID().equals(mc.player.getUUID())).findFirst().orElse(null);
        if (guest == null) { LOG.error("STAGE4_CLIENT FAIL second player vanished"); mc.stop(); return; }
        String dim = mc.level.dimension().location().toString();
        String guestNow = guest.level().dimension().location().toString();
        boolean guestStayed = guestNow.equals(guestDim) && guest.gameMode.getGameModeForPlayer() == guestMode
                && guest.position().distanceTo(guestPos) < 1.0;
        if (!returning) {
            if (dim.equals(TRAIN_DIM) && !guestNow.equals(TRAIN_DIM) && guestStayed) {
                LOG.info("STAGE4_CLIENT PASS host in {} while guest stayed in {} at {} mode={}",
                        dim, guestNow, guest.position(), guest.gameMode.getGameModeForPlayer());
                ServerPlayer host = server.getPlayerList().getPlayer(mc.player.getUUID());
                if (host != null) run(host, "starrail return");
                tries = 0; phase = 27; wait = 40;
            } else {
                LOG.error("STAGE4_CLIENT FAIL isolation: host={} guest={} guestStayed={}", dim, guestNow, guestStayed);
                mc.stop();
            }
        } else {
            boolean hostBack = dim.equals("minecraft:overworld");
            if (hostBack && guestStayed) {
                LOG.info("STAGE4_CLIENT PASS host restored to {} at {} while guest unchanged at {}", dim, mc.player.position(), guest.position());
                phase = 28; wait = 10;
            } else {
                LOG.error("STAGE4_CLIENT FAIL return isolation: host={} guestStayed={}", dim, guestStayed);
                mc.stop();
            }
        }
    }

    private void finish(Minecraft mc) {
        LOG.info("STAGE4_CLIENT COMPLETE screenshots in {}", new java.io.File(mc.gameDirectory, "screenshots"));
        phase = 29;
        mc.stop();
    }

    private Interaction doorProxy(Minecraft mc) {
        return mc.hitResult instanceof EntityHitResult entity && entity.getEntity() instanceof Interaction door ? door : null;
    }

    /** Entity tags are server-side only, so the client finds the proxy by type and dock-position box. */
    private static List<Interaction> doors(Minecraft mc) {
        return mc.level.getEntitiesOfClass(Interaction.class, new AABB(-2, 199, -3, 6, 207, 4), e -> true);
    }

    private static List<Entity> hulls(Minecraft mc, double range) {
        return mc.level.getEntitiesOfClass(Entity.class, mc.player.getBoundingBox().inflate(range),
                e -> e.getType() == dev.adastra.starrail.common.registry.ModContent.HULL.get());
    }

    private static void grab(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(), msg -> LOG.info("STAGE4_CLIENT SHOT {} {}", name, msg.getString()));
    }

    /** Runs a command as the player at permission 4 and records Brigadier's result code. */
    private static void run(ServerPlayer sp, String command) {
        var dispatcher = sp.server.getCommands().getDispatcher();
        var source = sp.createCommandSourceStack().withPermission(4).withSuppressedOutput();
        int result;
        try {
            result = dispatcher.execute(dispatcher.parse(command, source));
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            result = -1;
            LOG.error("STAGE4_CLIENT FAIL command /{} threw {}", command, error.getMessage());
        }
        LOG.info("STAGE4_CLIENT CMD /{} -> {}", command, result);
    }
}
