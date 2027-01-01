# Paraglider Polymer test report

## Summary

- Clean-copy build: **PASS**. Minecraft 26.2, Fabric Loader 0.19.5, Fabric API
  0.161.0+26.2, Polymer 0.17.5+26.2, JDK 26 with `--release 25`.
- Isolated dedicated-server startup: **PASS**. It logged all 20 item overlays,
  all 5 block overlays, and `0 still not optional` registries before reporting
  `Done`. The server used port 25604 and a fresh local test world.
- Real client: the user reports, “All tested client test passed.” The project
  files contain no version, test matrix, screenshots, or client log, so this is
  recorded as owner confirmation without independent evidence. Anything outside
  the reported tests stays **UNTESTED**.
- ViaVersion: **UNTESTED/BLOCKED**. The existing notes record a prior 26.3-to-26.2
  inventory remap failure without its full cause; this new run did not include ViaVersion.

## Task status

| Task | Status | Evidence |
|---|---|---|
| C1 Inventory | PASS | A separate server-side patch project, source, build files, GPL license and upstream base version are present. The source directory has no existing git repository or remote. |
| C2 Upstream | PASS | Upstream: https://github.com/Tictim/Paraglider. Unofficial Fabric port: https://github.com/Dorukium/Paragliders-fabric-unofficial. No existing Polymer patch found in the checks made. |
| C3 Licenses/assets | PASS | Patch and Paraglider-derived material GPL-3.0-only; NOTICE.md records provenance. Patch-owned item definitions are included. Base mod jar is excluded from candidate repository. |
| C4 Fresh build | PASS | Cloned the private clean source repository into `.local/a4-verify-clone`, supplied the excluded licensed base jar locally, and ran `clean build`; jar: `.local/a4-verify-clone/build/libs/paraglider-polymer-1.3.1+26.2.jar`. |
| C5 Test server | PASS | Isolated `.local/a4-server/project/run`, port 25604; log records 55 mods, overlays 20/5, seven optional registries and `Done`; the server stopped cleanly. A ViaVersion mixin class warning is expected when ViaVersion is absent. |
| C6 Redaction | PASS | Scanned candidate source files/names and built jar for home/user/email, token/key, loopback, server data and log patterns; zero hits. Local `.local`, build, libs (including the base jar), run data, logs and worlds are ignored and excluded. History scan follows the fresh commit. |
| C7 Project docs | PASS | README.md, LICENSE, CHANGELOG.md, .gitignore and NOTICE.md are present. |
| C8 Listing | PASS | LISTING.md includes fields, original credits, derivative content and AI disclosure. AI classification is LIKELY REJECTED because the user reports the project is almost entirely AI-written. |
| C9 Private repo | PASS | Fresh source-only commit pushed to private repo `https://github.com/1Chael/unofficial-paraglider-polymer` on `main`; no public release. |
| P1 Content inventory | PASS | 20 items, 5 statue blocks; no custom mob/entity or block entity. Includes custom registry entries, consumable effects, recipe types/ingredients/resource conditions, structures, loot, wind particle, attributes, component and creative tab. The client-side statue bargain screen and HUD exist in the base mod. |
| P2 Item models | PASS | `scripts/check-item-models.py`: checked 20 item definitions with no missing entries. |
| P3 Optional registries | PASS (server evidence) | Startup log: `marked 7 registries optional late, 0 still not optional`. |
| P4 Overlay timing | PASS | Base `ParagliderMod.onInitialize` tail mixin; server reports 20 item and 5 block overlays. |
| P5 Nested items | UNTESTED (client packet) | Prior local debug check records a nested Paraglider item converted to paper with its model. The fresh server run did not exercise a real client's shulker or bundle transfer. |
| P6 Pack | PASS generation / UNTESTED serving | `/polymer generate-pack` succeeded in the isolated server. The resulting path is `.local/a4-server/project/run/polymer/resource_pack.zip`. This test did not accept the pack from a real client. |

## Content and feature checks

| Feature | Status | Evidence / limitation |
|---|---|---|
| Items | PASS (registration); client rendering per owner confirmation | 20 overlays; vanilla paper stand-ins and generated item model references. Exact client test scope is not recorded. |
| Blocks | PASS (registration); client rendering per owner confirmation | 5 statue overlays use smooth quartz stand-ins. |
| Entities | N/A | No custom entity types in the base mod inventory. |
| Gliding input and server movement | UNTESTED in this run | Patch contains a vanilla right-click/automatic deployment bridge. Client motion, landing, stamina depletion and updrafts require recorded test evidence. |
| Stamina HUD | UNTESTED in this run | Action bar substitute exists; exact client observation is not recorded. |
| Deployed canopy and arm pose | UNTESTED in this run | Virtual passenger display and charged crossbow hold pose exist; orientation, movement tracking and third-person appearance need observed client evidence. |
| Statue bargain GUI | BLOCKED | Attempted work: inspected the exact base port's `GoddessStatueBlock` and `BargainHandler`; interaction calls the base network/UI path, and the patch has no SGUI dependency or vanilla menu adapter. Replacing it needs a new menu plus trade, payment, state, and disconnect safety integration. Substitute: report the unavailable menu; users can use the base mod only with a native client. No feature claim made. |
| Recipes, loot and structures | UNTESTED | Server loaded 1608 recipes and 1710 advancements; no client recipe/loot/structure exercise was made in this run. |
| ViaVersion 26.3 client path | BLOCKED | Prior failure is documented but not reproduced here; exact packet cause was absent from the available record. |

### Entity table

No custom entities are registered, so each entity check is N/A: spawn, look, hitbox,
animation, behavior, drops and lifecycle.

### GUI table: Paraglider statue bargain menu

| Check | Status | Evidence |
|---|---|---|
| Open | BLOCKED | Inspected the base statue use handler; no vanilla menu adapter exists. |
| Layout | BLOCKED | No SGUI dependency or menu implementation; no substituted layout. |
| Input | BLOCKED | No SGUI click handling; original custom client packet cannot be sent by vanilla. |
| Safety | BLOCKED | No replacement menu exists to test for item duplication/loss. |
| State | BLOCKED | No replacement menu exists to test state or concurrency. |
| Items | BLOCKED | No replacement menu exists to test item rendering. |

## Errors and warnings

- Initial clean build attempt without the JDK 26 init script failed because JDK 25
  is not installed locally. Retried with the existing JDK 26 override and Java
  release target 25; build passed.
- Startup warning: `Error loading class: com/viaversion/viaversion/api/protocol/AbstractProtocol`
  because ViaVersion is not installed in this test server; this is the optional
  diagnostic mixin target, not a mod load failure.
- An early test-server attempt was interrupted with SIGINT and Gradle reported exit
  code 130. A second isolated run completed normally with `stop` and Gradle reported
  `BUILD SUCCESSFUL`.

## License and redaction

Paraglider and this patch carry GPL-3.0-only. The base mod jar and sources jar are
local build inputs and must not be committed or bundled. The candidate tree ignores
`libs/*.jar`, local build output, test data, and logs. Final redaction scan of candidate
files, filenames, git history and built jar is still required before private push.

## Manual vanilla-client steps

1. Use Minecraft 26.2 and a vanilla client with no Fabric loader or Paraglider mod.
2. Join the isolated server and accept its required Polymer resource pack.
3. Confirm the server does not disconnect during registry sync; inspect item models
   and statue stand-ins from `/give`.
4. Try main-hand right-click and automatic deployment, land, check stamina feedback,
   canopy position/rotation, and the charged-crossbow arm pose from first and third
   person. Record exact client and server versions and screenshots/logs.
5. Open a shulker and bundle containing Paraglider items. Try recipes and statue
   interactions; report the missing vanilla statue menu accurately.
6. If testing ViaVersion, first try a direct matching 26.2 client, then separately
   test the exact 26.3 client/server combination and save the full cause trace.

## Paths

- Source: `paraglider-polymer/`
- Fresh clone build jar: `paraglider-polymer/.local/a4-verify-clone/build/libs/paraglider-polymer-1.3.1+26.2.jar`
- Isolated server: `paraglider-polymer/.local/a4-server/project/run/`
- Listing: `paraglider-polymer/LISTING.md`
- Private repo/branch: https://github.com/1Chael/unofficial-paraglider-polymer (`main`); private, fresh history.
