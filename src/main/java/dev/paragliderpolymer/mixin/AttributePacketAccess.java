package dev.paragliderpolymer.mixin;

import java.util.List;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundUpdateAttributesPacket.class)
public interface AttributePacketAccess {
    @Mutable
    @Accessor("attributes")
    void paragliderPolymer$setAttributes(List<ClientboundUpdateAttributesPacket.AttributeSnapshot> attributes);
}
