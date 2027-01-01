package dev.paragliderpolymer;

import dev.paragliderpolymer.mixin.AttributePacketAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.networking.v1.ClientboundPlayChannelEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.Identifier;
import tictim.paraglider.network.message.SyncMovementMsg;

/** Filters only the outgoing packet copy for clients lacking Paraglider. */
public final class VanillaAttributeFilter {
    private static final Set<String> HIDDEN = Set.of("max_stamina", "stamina_efficiency",
            "stamina_recovery", "paragliding_stamina_efficiency",
            "running_stamina_efficiency", "swimming_stamina_efficiency");

    private VanillaAttributeFilter() {}

    public static boolean nativeClient(ServerPlayer player) {
        return player != null && ServerPlayNetworking.canSend(player, SyncMovementMsg.TYPE);
    }

    public static Packet<?> filter(Packet<?> packet) {
        if (packet instanceof ClientboundUpdateAttributesPacket attributes) {
            var kept = attributes.getValues().stream().filter(value ->
                    !value.attribute().unwrapKey().map(key -> key.identifier())
                            .filter(id -> id.getNamespace().equals("paraglider") && HIDDEN.contains(id.getPath()))
                            .isPresent()).toList();
            if (kept.size() == attributes.getValues().size()) return packet;
            var copy = new ClientboundUpdateAttributesPacket(attributes.getEntityId(),
                    java.util.List.<net.minecraft.world.entity.ai.attributes.AttributeInstance>of());
            ((AttributePacketAccess) (Object) copy).paragliderPolymer$setAttributes(kept);
            return copy;
        }
        if (packet instanceof ClientboundBundlePacket bundle) {
            List<Packet<? super ClientGamePacketListener>> children = new ArrayList<>();
            boolean changed = false;
            for (var child : bundle.subPackets()) {
                Packet<?> filtered = filter(child);
                changed |= filtered != child;
                @SuppressWarnings("unchecked")
                var typed = (Packet<? super ClientGamePacketListener>) filtered;
                children.add(typed);
            }
            return changed ? new ClientboundBundlePacket(children) : packet;
        }
        return packet;
    }

    public static void register() {
        // A native client's play channel can be advertised after initial pairing.
        // Resend player attributes once it has been positively identified.
        ClientboundPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (!channels.contains(SyncMovementMsg.TYPE.id())) return;
            server.execute(() -> {
                ServerPlayer viewer = handler.player;
                if (!nativeClient(viewer)) return;
                for (ServerPlayer subject : server.getPlayerList().getPlayers()) {
                    if (subject.level() != viewer.level()) continue;
                    if (subject != viewer && !PlayerLookup.tracking(subject).contains(viewer)) continue;
                    viewer.connection.send(new ClientboundUpdateAttributesPacket(subject.getId(),
                            subject.getAttributes().getSyncableAttributes()));
                }
            });
        });
    }
}
