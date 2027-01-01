package dev.paragliderpolymer;

import eu.pb4.polymer.core.api.block.PolymerBlock;
import eu.pb4.polymer.core.api.item.PolymerItem;
import eu.pb4.polymer.core.api.other.PolymerComponent;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.rsm.api.RegistrySyncUtils;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;



/**
 * Server-side compatibility layer that lets vanilla 26.2 clients see and use the
 * Paraglider Fabric port through Polymer.
 */
public final class ParagliderPolymer implements ModInitializer {
	public static final String MOD_ID = "paraglider_polymer";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final String BASE_MOD_ID = "paraglider";


	private static boolean overlaysRegistered;

	@Override
	public void onInitialize() {
		VanillaGliding.register();
		VanillaAttributeFilter.register();
		// Serve the base mod's own assets (models, textures, lang) and ours to vanilla clients.
		PolymerResourcePackUtils.addModAssets(BASE_MOD_ID);
		PolymerResourcePackUtils.addModAssets(MOD_ID);
		PolymerResourcePackUtils.markAsRequired();

		// Polymer converts the outer item stack, but nested stacks inside components
		// (shulker boxes, bundles, charged crossbows) are copied verbatim. The
		// PolymerItemUtils mixin sanitizes them - see PolymerItemUtilsMixin.

		// Paraglider registers its items in its own initializer. Our mixin calls
		// registerAll() at the end of that initializer; the extra call here covers
		// the case where Paraglider initialized before us.
		registerAll();
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			GliderCanopies.verifyPacketAccess();
			if (!overlaysRegistered) {
				LOGGER.error("Paraglider overlays were never registered; vanilla clients will not see mod items");
			}
			// Some registries only get their SYNCED/MODDED attributes during server startup,
			// so the optional flag is (re)applied here, before any player can connect.
			int fixed = 0;
			int notOptional = 0;
			for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
				RegistryAttributeHolder holder = RegistryAttributeHolder.get(registry.key());
				if (!holder.hasAttribute(RegistryAttribute.SYNCED)
						|| !holder.hasAttribute(RegistryAttribute.MODDED)) continue;
				if (!holder.hasAttribute(RegistryAttribute.OPTIONAL)) {
					holder.addAttribute(RegistryAttribute.OPTIONAL);
					fixed++;
				}
				if (!holder.hasAttribute(RegistryAttribute.OPTIONAL)) notOptional++;
			}
			LOGGER.info("Registry sync check: marked {} registries optional late, {} still not optional", fixed, notOptional);
		});

		LOGGER.info("Paraglider Polymer initialized");
	}

	public static synchronized void registerAll() {
		if (overlaysRegistered) return;

		int itemCount = countEntries(BuiltInRegistries.ITEM);
		if (itemCount == 0) {
			LOGGER.info("Paraglider items are not registered yet; overlays will be installed by the ParagliderMod mixin");
			return;
		}

		registerItemOverlays();
		registerBlockOverlays();
		registerAllInner();
		overlaysRegistered = true;
	}

	private static int countEntries(Registry<?> registry) {
		int count = 0;
		for (Identifier id : registry.keySet()) {
			if (id.getNamespace().equals(BASE_MOD_ID)) count++;
		}
		return count;
	}

	private static void registerItemOverlays() {
		int count = 0;
		for (Item item : BuiltInRegistries.ITEM) {
			Identifier id = BuiltInRegistries.ITEM.getKey(item);
			if (!id.getNamespace().equals(BASE_MOD_ID)) continue;

			Identifier model = itemModel(id);

			PolymerItem.registerOverlay(item, new OverlayItem(Items.PAPER, model));
			count++;
		}
		LOGGER.info("Registered {} item overlays", count);
	}

	/** Item model IDs resolve to assets/<namespace>/items/<path>.json. */
	private static Identifier itemModel(Identifier itemId) {
		String path = itemId.getPath();
		// The original glider definitions use a client-only condition.
		if (path.equals("paraglider") || path.equals("deku_leaf")) {
			return Identifier.fromNamespaceAndPath(MOD_ID, path);
		}
		return itemId;
	}

	private static void registerBlockOverlays() {
		int count = 0;
		for (Block block : BuiltInRegistries.BLOCK) {
			Identifier id = BuiltInRegistries.BLOCK.getKey(block);
			if (!id.getNamespace().equals(BASE_MOD_ID)) continue;

			// Visible stand-in until the Phase 2 display-entity statue renderer exists.
			PolymerBlock.registerOverlay(block, new OverlayBlock(Blocks.SMOOTH_QUARTZ.defaultBlockState()));
			count++;
		}
		LOGGER.info("Registered {} block overlays", count);
	}

	private static void registerAllInner() {
		// Hiding a registry entry from Fabric sync does not tell Polymer to strip
		// that component from outgoing stacks. Register both protections.
		int components = 0;
		for (var entry : BuiltInRegistries.DATA_COMPONENT_TYPE) {
			Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry);
			if (id != null && id.getNamespace().equals(BASE_MOD_ID)) {
				PolymerComponent.registerDataComponent(entry);
				components++;
			}
		}
		LOGGER.info("Registered {} server-only Paraglider data components", components);

		// Every registry Paraglider touched: hide its entries from vanilla registry sync and
		// mark synced registries as optional so a vanilla client is not disconnected.
		for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
			processRegistry(registry);
		}
	}

	private static void processRegistry(Registry<?> registry) {
		if (registry == null) return;

		RegistryAttributeHolder holder = RegistryAttributeHolder.get(registry.key());
		boolean syncedAndModded = holder.hasAttribute(RegistryAttribute.SYNCED)
				&& holder.hasAttribute(RegistryAttribute.MODDED);
		if (syncedAndModded) holder.addAttribute(RegistryAttribute.OPTIONAL);

		int modEntries = 0;
		for (Identifier id : registry.keySet()) {
			if (id.getNamespace().equals(BASE_MOD_ID)) modEntries++;
		}
		if (modEntries == 0) return;

		hideWildcard(registry);

		if (syncedAndModded) {
			LOGGER.info("Marked synced registry {} as optional for vanilla clients ({} Paraglider entries)",
					registry.key(), modEntries);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void hideWildcard(Registry<?> registry) {
		hide((Registry) registry);
	}

	private static <T> void hide(Registry<T> registry) {
		try {
			for (Identifier id : registry.keySet()) {
				if (!id.getNamespace().equals(BASE_MOD_ID)) continue;
				T value = registry.getValue(id);
				if (value != null) RegistrySyncUtils.setServerEntry(registry, value);
			}
		} catch (Throwable t) {
			LOGGER.warn("Could not mark entries of {} as server-only", registry.key(), t);
		}
	}

	/** Converts item stacks nested inside vanilla container components. */
	public static ItemStack sanitizeNested(ItemStack stack) {
		if (stack.isEmpty()) return stack;

		// A consumable can contain mod-defined effect types even when its item
		// has a vanilla replacement. ViaVersion reads the type as a vanilla ID.
		// Work on a copy so the server retains the real effects.
		Consumable consumable = stack.get(DataComponents.CONSUMABLE);
		if (consumable != null) {
			var effects = consumable.onConsumeEffects().stream()
					.filter(effect -> {
						Identifier id = BuiltInRegistries.CONSUME_EFFECT_TYPE.getKey(effect.getType());
						return id != null && id.getNamespace().equals("minecraft");
					})
					.toList();
			if (effects.size() != consumable.onConsumeEffects().size()) {
				stack = stack.copy();
				stack.set(DataComponents.CONSUMABLE, new Consumable(
						consumable.consumeSeconds(), consumable.animation(), consumable.sound(),
						consumable.hasConsumeParticles(), effects));
			}
		}

		// Polymer can return the input stack unchanged. Never rewrite its components.
		if (stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS)
				|| stack.has(DataComponents.CHARGED_PROJECTILES)) {
			stack = stack.copy();
		}

		ItemContainerContents container = stack.get(DataComponents.CONTAINER);
		if (container != null) {
			java.util.List<ItemStack> items = container.allItemsCopyStream()
					.map(ParagliderPolymer::convertNested)
					.toList();
			stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		}

		BundleContents bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
		if (bundle != null) {
			java.util.List<ItemStackTemplate> items = bundle.itemCopyStream()
					.map(ParagliderPolymer::convertNested)
					.map(ItemStackTemplate::fromNonEmptyStack)
					.toList();
			stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
		}

		ChargedProjectiles projectiles = stack.get(DataComponents.CHARGED_PROJECTILES);
		if (projectiles != null) {
			java.util.List<ItemStackTemplate> items = projectiles.items().stream()
					.map(ItemStackTemplate::create)
					.map(ParagliderPolymer::convertNested)
					.map(ItemStackTemplate::fromNonEmptyStack)
					.toList();
			stack.set(DataComponents.CHARGED_PROJECTILES, new ChargedProjectiles(items));
		}

		return stack;
	}

	/**
	 * Replaces a nested Paraglider stack with the vanilla stack a client can understand,
	 * and recurses into containers of other items.
	 */
	private static ItemStack convertNested(ItemStack stack) {
		if (stack.isEmpty()) return stack;

		Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
		if (itemId.getNamespace().equals(BASE_MOD_ID)) {
			Identifier model = itemModel(itemId);
			ItemStack client = new ItemStack(Items.PAPER, stack.getCount());
			client.set(DataComponents.ITEM_MODEL, model);
			var name = stack.get(DataComponents.ITEM_NAME);
			if (name != null) client.set(DataComponents.ITEM_NAME, name);
			return sanitizeNested(client);
		}

		return sanitizeNested(stack);
	}

	/** Overlay for an item registered by another mod. */
	private record OverlayItem(Item base, Identifier model) implements PolymerItem {
		private boolean isDeployed(ItemStack stack) {
			return model.getNamespace().equals(MOD_ID)
					&& (model.getPath().equals("paraglider") || model.getPath().equals("deku_leaf"))
					&& tictim.paraglider.ParagliderUtils.getCaps(stack).isParagliding(stack);
		}

		@Override public Item getPolymerItem(ItemStack stack, PacketContext context) {
			// A charged crossbow gives vanilla players a two-handed hold pose
			// without entering the client's key-dependent item-use state.
			return isDeployed(stack) ? Items.CROSSBOW : base;
		}

		@Override public void modifyBasePolymerItemStack(ItemStack client, ItemStack original,
				PacketContext context, HolderLookup.Provider lookup) {
			if (isDeployed(original)) {
				client.set(DataComponents.CHARGED_PROJECTILES,
						net.minecraft.world.item.component.ChargedProjectiles.ofNonEmpty(
								java.util.List.of(new ItemStack(Items.ARROW))));
			}
		}

		@Override public Identifier getPolymerItemModel(ItemStack stack, PacketContext context, HolderLookup.Provider lookup) {
			if (isDeployed(stack)) {
				return Identifier.fromNamespaceAndPath(MOD_ID, model.getPath() + "_open");
			}
			return model;
		}
	}

	/** Overlay for a block registered by another mod. */
	private record OverlayBlock(BlockState clientState) implements PolymerBlock {
		@Override public BlockState getPolymerBlockState(BlockState state, PacketContext context) {
			return clientState;
		}
	}
}
