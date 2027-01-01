package dev.paragliderpolymer.mixin;

import dev.paragliderpolymer.ParagliderPolymer;
import eu.pb4.polymer.core.api.item.PolymerItemUtils;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Polymer converts the outer item stack only. Nested stacks inside container
 * components (shulker boxes, bundles, charged crossbows) are copied verbatim, so a
 * Paraglider item could reach a vanilla client - or ViaVersion - hidden inside a
 * vanilla container. Sanitize every stack Polymer produces.
 */
@Mixin(PolymerItemUtils.class)
public abstract class PolymerItemUtilsMixin {
	@Inject(
			method = "getPolymerItemStack(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/TooltipFlag;Lnet/fabricmc/fabric/api/networking/v1/context/PacketContext;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
			at = @At("RETURN"),
			cancellable = true
	)
	private static void paragliderPolymer$sanitizeNested(ItemStack stack, TooltipFlag tooltip, PacketContext context,
			HolderLookup.Provider lookup, CallbackInfoReturnable<ItemStack> cir) {
		ItemStack result = cir.getReturnValue();
		if (result != null) cir.setReturnValue(ParagliderPolymer.sanitizeNested(result));
	}
}
