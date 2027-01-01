# Unofficial Paraglider Polymer Patch

A server-side add-on for the unofficial Paraglider Fabric port. It uses
[Polymer](https://pb4.eu/polymer) to provide vanilla-facing items and blocks and bridge
some server-side gameplay. The current patch has not been verified against a real vanilla
client in the local test record; see `TEST_REPORT.md` for status and remaining tests.

This is an add-on, not a standalone mod: it does not include Paraglider or Polymer.

## Required mods (server)

Exact versions used for the build and test:

| Mod | Version |
|---|---|
| Minecraft | 26.2 |
| Fabric Loader | 0.19.5 |
| Fabric API | 0.161.0+26.2 |
| Forge Config API Port | 26.2.1 |
| Paraglider (unofficial Fabric port) | 26.2.1+fabric |
| Polymer Core, Blocks and Resource Pack | 0.17.5+26.2 |
| Polymer Autohost (recommended) | 0.17.5+26.2 |
| Paraglider Polymer (this mod) | 1.3.1+26.2 |

Java 25 or newer is required by Minecraft 26.2.

The Paraglider base mod is the unofficial port
`https://github.com/Dorukium/Paragliders-fabric-unofficial` (GPL-3.0), not an official
Fabric build.

## Install

1. Install the mods above in the server's `mods/` folder.
2. Start the server once. Polymer creates `config/polymer/resource-pack.json`.
3. Generate the resource pack: run `/polymer generate-pack` from the server console, or use
   [Polymer Autohost](https://modrinth.com/mod/polymer-autohost) so the pack is hosted and
   sent to clients automatically.
4. Keep the pack marked as required. This mod calls `markAsRequired()`; most pack-sending
   code (including Autohost) honours it.
5. Restart, then follow the manual client test steps in `TEST_REPORT.md`.

Without the resource pack, items still function but render as their vanilla stand-in
(paper) instead of Paraglider's models.

## What works

- Every Paraglider item (20 item overlays) and every statue block (5 block overlays) has a
  Polymer overlay, so vanilla clients receive a model they can render.
- Paraglider's own models and textures are added to the generated resource pack.
- Custom registry entries (attributes, mob effects, data components, recipe types,
  structure types, consume effects, ...) are marked server-only so the vanilla registry
  sync does not see them.
- Every Fabric-synced registry is marked optional, so a vanilla client is not disconnected
  by Fabric API's registry-sync handshake ("This server requires Fabric Loader and Fabric
  API installed on your client").
- The Paraglider creative tab is marked server-only, so it is not sent to vanilla clients
  (items remain obtainable with `/give`).
- Items nested inside vanilla container components (shulker boxes, bundles, charged
  crossbows) are converted recursively, so a Paraglider item cannot leak inside a vanilla
  container stack.
- The dedicated server starts cleanly with the add-on loaded, and the resource pack
  generates with all Paraglider textures present.

## Limitations

- **ViaVersion compatibility remains unverified.** A 26.3 client previously disconnected
  during inventory packet remapping. Test a matching 26.2 client first, then add ViaVersion
  and other mods individually. A full ViaVersion exception trace is needed to locate
  any remaining leaking packet.
- **Gliding is bridged for vanilla clients.** Right-click the main-hand glider
  while airborne to toggle it. Automatic deployment is enabled after 1.45 blocks
  of descent. The bridge uses the base mod's server state, stamina and durability
  logic and sends motion corrections to vanilla players. Flight feel, landing
  damage and updrafts still need real-client verification.
- Gliders use vanilla-compatible static item definitions with dye tint support. The
  deployed item variant is not selected on vanilla clients.
- A virtual item display places the deployed canopy above the gliding player.
  A charged-crossbow hold pose raises both arms during glide without requiring
  the use key to stay down. The third-person hand model is hidden. Vanilla clients
  receive a stamina percentage in the action bar. Set the JVM property
  `-Dparaglider_polymer.hideStaminaBar=true` to hide it.
- Statues render as smooth quartz blocks. Their bargain menus need the Phase 2 menu work.
- Custom item interactions use a paper stand-in on the client; some client-side
  animations and predictions will differ.
- The vanilla client still has no statue bargain GUI. The patch does not provide
  SGUI replacements for statue or vessel menus.

## Build

Requires JDK 25.

```sh
./gradlew build
python3 scripts/check-item-models.py
```

The jar is written to `build/libs/`. Obtain the matching unofficial Paraglider base jar
under its license and place it at `libs/Paraglider-fabric-26.2-26.2.1+fabric.jar` before
building. The base jar is not included or redistributed by this patch.

## License

GPL-3.0-only. Paraglider is created by Tictim (GPL-3.0). Polymer is by Patbox (LGPL-3.0).
See `LICENSE` and `NOTICE.md`.


## ViaVersion diagnostics

Version 1.0.2 logs the underlying cause of a 26.2 to 26.3 inventory
remap failure, up to three times per server run. After reproducing the
disconnect, look for `Via 26.2 to 26.3 inventory remap cause` in the server
log and include the following stack trace in the bug report. This hook
collects evidence and does not change ViaVersion's packet handling.

Version 1.0.3 filters custom consume-effect types from client-facing stacks.
Server-side consumption retains the original effects. Version 1.1.0 adds
the vanilla gliding bridge and keeps the ViaVersion diagnostics.

Version 1.2.1 attaches the canopy to the client player as a passenger display.
The canopy sits just above the head and follows client-side player movement.
Restart the server and refresh the generated resource pack after installing it.
Canopy placement and orientation still require a visual check in a client.

### Local build storage

From the workspace root run `paraglider-polymer/scripts/gradle-local.sh build --offline`.
The script keeps Gradle caches, the wrapper and Java temporary files in the
workspace's ignored `.local/` directory. Set `PARAGLIDER_JDK26=1` with JDK 26
when JDK 25 is unavailable. The compatibility init script still compiles
with `--release 25`.


Version 1.3.0 adds a two-handed glide pose for vanilla clients using a
charged-crossbow hold. Stopping glide plays a short hand swing and restores
the normal pose. The crossbow is a client-side visual stand-in and does not
fire server-side projectiles. The pose requires client verification.
