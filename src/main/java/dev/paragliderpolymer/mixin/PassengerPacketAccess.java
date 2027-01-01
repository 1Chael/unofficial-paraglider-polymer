package dev.paragliderpolymer.mixin;

import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundSetPassengersPacket.class)
public interface PassengerPacketAccess {
    @Mutable
    @Accessor("passengers")
    void paragliderPolymer$setPassengers(int[] passengers);
}
