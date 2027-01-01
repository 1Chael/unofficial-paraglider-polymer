package dev.paragliderpolymer.mixin;

import dev.paragliderpolymer.VanillaAttributeFilter;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class AttributeSendMixin {
    @ModifyVariable(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Packet<?> paragliderPolymer$filterAttributes(Packet<?> packet) {
        if ((Object) this instanceof ServerGamePacketListenerImpl listener
                && !VanillaAttributeFilter.nativeClient(listener.player)) {
            return VanillaAttributeFilter.filter(packet);
        }
        return packet;
    }
}
