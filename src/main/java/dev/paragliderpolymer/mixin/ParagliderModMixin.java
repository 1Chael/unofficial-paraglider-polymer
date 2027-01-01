package dev.paragliderpolymer.mixin;

import dev.paragliderpolymer.ParagliderPolymer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tictim.paraglider.ParagliderMod;

/**
 * Runs after Paraglider has registered its items, blocks and other registry entries.
 * Entrypoint order between independent mods is not guaranteed, so this is the only
 * reliable point to install Polymer overlays (they must be set before the registries
 * are frozen at server start).
 */
@Mixin(ParagliderMod.class)
public abstract class ParagliderModMixin {
	@Inject(method = "onInitialize", at = @At("TAIL"))
	private void paragliderPolymer$afterInitialize(CallbackInfo ci) {
		ParagliderPolymer.registerAll();
	}
}
