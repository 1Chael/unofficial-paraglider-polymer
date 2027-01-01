package dev.paragliderpolymer;

import dev.paragliderpolymer.mixin.PassengerPacketAccess;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.EntityAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Tracks the deployed canopy independently of the client's hand animation. */
final class GliderCanopies {
    private static final Map<UUID, Canopy> ACTIVE = new HashMap<>();

    private GliderCanopies() {}

    static void verifyPacketAccess() {
        if (!PassengerPacketAccess.class.isAssignableFrom(ClientboundSetPassengersPacket.class)) {
            throw new IllegalStateException("Passenger packet accessor was not applied");
        }
    }

    static void update(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        String item = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
        String model = item.equals("deku_leaf") ? "deku_leaf_canopy" : "paraglider_canopy";
        ItemStack visual = new ItemStack(Items.PAPER);
        visual.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(ParagliderPolymer.MOD_ID, model));
        var dye = held.get(DataComponents.DYED_COLOR);
        if (dye != null) visual.set(DataComponents.DYED_COLOR, dye);

        Canopy canopy = ACTIVE.get(player.getUUID());
        if (canopy != null && (canopy.owner != player || canopy.level != player.level()
                || canopy.attachment.isRemoved())) {
            remove(player.getUUID());
            canopy = null;
        }
        if (canopy == null) {
            canopy = new Canopy(player, visual);
            ACTIVE.put(player.getUUID(), canopy);
        } else if (!ItemStack.isSameItemSameComponents(canopy.display.getItem(), visual)) {
            canopy.display.setItem(visual);
        }

        canopy.update();
        // Entity tracking normally excludes the owning player.
        if (!canopy.holder.getWatchingPlayers().contains(player.connection)) {
            canopy.holder.startWatching(player);
        }
        // Tick after player movement, once per server tick.
        canopy.holder.tick();
    }

    static void remove(UUID id) {
        Canopy canopy = ACTIVE.remove(id);
        if (canopy != null) canopy.holder.destroy();
    }

    static void finish(ServerPlayer player) {
        if (!ACTIVE.containsKey(player.getUUID())) return;
        remove(player.getUUID());
        // Play a short release swing, then let the normal hand pose resume.
        player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
    }

    static void clear() {
        for (UUID id : java.util.List.copyOf(ACTIVE.keySet())) remove(id);
    }

    private static final class Canopy {
        final ServerPlayer owner;
        final net.minecraft.server.level.ServerLevel level;
        final CanopyHolder holder;
        final ItemDisplayElement display;
        final EntityAttachment attachment;
        int[] realPassengers = new int[0];
        float lastYaw = Float.NaN;

        Canopy(ServerPlayer player, ItemStack visual) {
            owner = player;
            level = player.level();
            holder = new CanopyHolder(player);
            display = holder.addElement(new ItemDisplayElement(visual));
            display.setItemDisplayContext(ItemDisplayContext.NONE);
            display.setBillboardMode(Display.BillboardConstraints.FIXED);
            display.setScale(new Vector3f(3.2f));
            // The client positions the display as a passenger of the player.
            // Independent position packets would compete with that attachment.
            display.setSendPositionUpdates(false);
            attachment = EntityAttachment.of(holder, player);
        }

        void update() {
            int[] passengers = owner.getPassengers().stream().mapToInt(entity -> entity.getId()).toArray();
            boolean changed = !Arrays.equals(passengers, realPassengers);
            realPassengers = passengers;
            // Match the client's passenger attachment point, then move the
            // model to just above the head in the display's transform.
            var anchor = owner.getAttachments().getClamped(net.minecraft.world.entity.EntityAttachment.PASSENGER,
                    passengers.length, owner.getYRot());
            float y = (float) (owner.getBbHeight() + 0.2 - anchor.y);
            if (display.getTranslation().y() != y) display.setTranslation(new Vector3f(0, y, 0));
            float yaw = owner.getYRot();
            if (yaw != lastYaw) {
                // Rotate the model without sending independent entity movement packets.
                display.setLeftRotation(new Quaternionf().rotationY((float) Math.toRadians(-yaw)));
                lastYaw = yaw;
            }
            holder.refreshMounts(changed);
        }
    }

    private static final class CanopyHolder extends ElementHolder {
        private final ServerPlayer owner;
        private final Set<ServerGamePacketListenerImpl> pending = new HashSet<>();

        CanopyHolder(ServerPlayer owner) {
            this.owner = owner;
        }

        @Override
        public boolean startWatching(ServerGamePacketListenerImpl viewer) {
            if (!super.startWatching(viewer)) return false;
            sendMount(viewer);
            // A newly tracking client may receive the player spawn after the
            // display. Repeat once at the end of the tick.
            pending.add(viewer);
            return true;
        }

        @Override
        public boolean stopWatching(ServerGamePacketListenerImpl viewer) {
            pending.remove(viewer);
            if (getWatchingPlayers().contains(viewer)) {
                viewer.send(new ClientboundSetPassengersPacket(owner));
            }
            return super.stopWatching(viewer);
        }

        void refreshMounts(boolean changed) {
            for (var viewer : getWatchingPlayers()) {
                if (changed || pending.contains(viewer)) sendMount(viewer);
            }
            pending.clear();
        }

        private void sendMount(ServerGamePacketListenerImpl viewer) {
            var packet = new ClientboundSetPassengersPacket(owner);
            int[] passengers = Arrays.copyOf(packet.getPassengers(), packet.getPassengers().length + 1);
            passengers[passengers.length - 1] = getEntityIds().getInt(0);
            ((PassengerPacketAccess) (Object) packet).paragliderPolymer$setPassengers(passengers);
            viewer.send(packet);
        }
    }
}
