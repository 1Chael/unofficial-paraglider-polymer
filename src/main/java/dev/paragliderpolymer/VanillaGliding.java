package dev.paragliderpolymer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import tictim.paraglider.ParagliderUtils;
import tictim.paraglider.api.movement.Movement;
import tictim.paraglider.api.movement.ParagliderPlayerStates;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.config.Cfg;
import tictim.paraglider.impl.movement.PlayerMovementValues;
import tictim.paraglider.impl.movement.ServerPlayerMovement;
import tictim.paraglider.network.message.SyncMovementMsg;
import tictim.paraglider.wind.WindLogic;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Bridges the base mod's client activation and motion control for vanilla players. */
public final class VanillaGliding {
    private static final Map<UUID, Fall> FALLS = new HashMap<>();

    private VanillaGliding() {}

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!(player instanceof ServerPlayer serverPlayer) || hand != InteractionHand.MAIN_HAND
                    || hasNativeClient(serverPlayer) || !ParagliderUtils.holdingUsableParaglider(serverPlayer)) {
                return InteractionResult.PASS;
            }
            if (Movement.get(serverPlayer) instanceof ServerPlayerMovement movement) {
                Fall fall = FALLS.computeIfAbsent(serverPlayer.getUUID(), ignored -> new Fall(serverPlayer.getY()));
                if (movement.paragliding()) {
                    movement.setParagliding(false);
                    fall.autoAllowed = false;
                } else if (canDeploy(serverPlayer, movement)) {
                    movement.setParagliding(true);
                    fall.autoAllowed = false;
                }
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (hasNativeClient(player)) {
                    FALLS.remove(player.getUUID());
                    GliderCanopies.remove(player.getUUID());
                    continue;
                }
                Fall fall = FALLS.computeIfAbsent(player.getUUID(), ignored -> new Fall(player.getY()));
                if (player.onGround() || player.getY() > fall.previousY) {
                    fall.distance = 0;
                } else {
                    fall.distance += fall.previousY - player.getY();
                }
                fall.previousY = player.getY();
                if (player.onGround()) fall.autoAllowed = true;

                if (!(Movement.get(player) instanceof ServerPlayerMovement movement)) {
                    GliderCanopies.remove(player.getUUID());
                    continue;
                }
                if (fall.autoAllowed && !movement.paragliding()
                        && fall.distance >= PlayerMovementValues.AUTO_PARAGLIDING_FALL_DISTANCE
                        && canDeploy(player, movement)) {
                    movement.setParagliding(true);
                }
                if (movement.paragliding() && movement.state().paragliding() && !player.onGround()) {
                    GliderCanopies.update(player);
                    syncMotion(player);
                    if (player.tickCount % 10 == 0 && !Boolean.getBoolean("paraglider_polymer.hideStaminaBar")) {
                        Stamina stamina = Stamina.get(player);
                        double max = stamina.maxStamina();
                        if (max > 0) {
                            int percent = (int) Math.round(100 * Math.max(0, Math.min(1, stamina.stamina() / max)));
                            player.sendOverlayMessage(Component.literal("Stamina: " + percent + "%"));
                        }
                    }
                } else {
                    GliderCanopies.finish(player);
                }
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            FALLS.remove(handler.player.getUUID());
            GliderCanopies.remove(handler.player.getUUID());
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> GliderCanopies.clear());
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> FALLS.clear());
    }

    private static boolean hasNativeClient(ServerPlayer player) {
        return ServerPlayNetworking.canSend(player, SyncMovementMsg.TYPE);
    }

    private static boolean canDeploy(ServerPlayer player, ServerPlayerMovement movement) {
        return !player.onGround() && !player.isSpectator() && !player.getAbilities().flying
                && !player.isFallFlying() && player.getVehicle() == null && !player.isInWater()
                && ParagliderUtils.holdingUsableParaglider(player)
                && movement.state().hasFlag(ParagliderPlayerStates.Flags.CAN_USE_PARAGLIDER)
                && (player.isCreative() || !Stamina.get(player).isDepleted() || movement.canDoPanicParagliding());
    }

    private static void syncMotion(ServerPlayer player) {
        // Match the base mod's vertical clamp and updraft formula. The vanilla
        // client controls player physics, so send the correction to that client.
        double wind = Cfg.get().updraft() ? WindLogic.getWindAbove(player.level(), player.getBoundingBox()) : 0;
        double descent = wind > 0 ? Math.max(0, -0.05 + 0.30 * Math.min(wind, 2) / 2) : -0.05;
        Vec3 known = player.getKnownMovement();
        player.fallDistance = 0;
        player.connection.send(new ClientboundSetEntityMotionPacket(player.getId(),
                new Vec3(known.x, Math.max(known.y, descent), known.z)));
    }

    private static final class Fall {
        double previousY;
        double distance;
        boolean autoAllowed = true;

        Fall(double y) {
            previousY = y;
        }
    }
}
