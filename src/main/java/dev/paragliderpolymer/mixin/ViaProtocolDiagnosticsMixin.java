package dev.paragliderpolymer.mixin;

import dev.paragliderpolymer.ViaDiagnostics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe the cause before Via wraps the failure in its generic disconnect message. */
@Pseudo
@Mixin(targets = "com.viaversion.viaversion.api.protocol.AbstractProtocol", remap = false)
public abstract class ViaProtocolDiagnosticsMixin {
    @Inject(method = "printRemapError", at = @At("HEAD"), remap = false, require = 0)
    private void paragliderPolymer$logViaCause(@Coerce Object direction, @Coerce Object state,
            int packetId, int mappedId, @Coerce Object exception, CallbackInfo ci) {
        if (getClass().getName().equals(
                "com.viaversion.viaversion.protocols.v26_2to26_3.Protocol26_2To26_3")
                && packetId == 0x12 && exception instanceof Throwable failure) {
            ViaDiagnostics.log(failure.getCause());
        }
    }
}
