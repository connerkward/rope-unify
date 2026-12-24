# rope-unify (`ropeunify`)

NeoForge 1.21.1 add-on that makes **Ropeway** lines and **Reconnectible Chains / Ziplines: Rezipped** lines feel like one rope system.
Design and decisions: `../docs/design/2026-12-13-rope-unification.md` (MM-150).

## What it does

- **One ride tool, one set of controls.** Hold a pickaxe, hoe or wrench (item tag `zipline:attachment`) and right-click any line you look at, Ropeway rope/cable or Chains line, and you ride it. S brakes, sneak lets go, jump lets go with a forward launch. Gravity only: W does not pull you uphill (Ropeway's redstone winch is the way up).
  - Ropeway lines are ridden by Ropeway's own rider entity (winch, hopping between lines at anchors, sounds, advancements).
  - Chains lines are ridden by `LineCart` in pulley form, which runs Ropeway's own `Ride.step` physics, so speed, drag, braking and end-of-line easing are identical.
  - Rezipped's own "hold use and jump up to a cable" ride is switched off (config `replaceRezippedRiding`), so exactly one handler fires. Rezipped still supplies the tool tag and the Chains cable curve.
  - The Ropeway trolley (the pulley) stays in the game and rides exactly like a pickaxe, but its Chains-line speed cap is multiplied by `trolleySpeedMultiplier` (default 1.5). On Ropeway lines it uses Ropeway's own rider and cap.
- **Bare hands on any rope** (`entity/RopeHang`, `RideInteraction`). An empty hand used on a rope takes hold of it; forward goes along the rope the way you look, so up, down or across. On a loose rope (`Line.loose`: Ropeway's hanging rope, `line/HangingLines`; Create Aeronautics' ropes) look away from the rope and forward swings you: a pendulum on the rope's length whose upper end moves with its ship. Jump lets go with the swing's speed, sneak drops. At the top you step onto the nearest footing, at the foot you are stood on the ground. The tool slides, hands climb: a pickaxe never goes up. `client/HangRope` and `StrandBend` draw the rope through the hands.
- **A hook on a shot** (`event/HookShot`). With Ropeway's or Skybound's grappling hook in the off hand, a bow, crossbow or gun sends the hook instead of the arrow or ball, at up to 3 blocks a tick; its rope is no longer than by hand. Shots that can: entity tag `tradewind_ropeway_carts:carries_hook`. The same for a line between ships is in Planks and Ladders (`line/Lines`).
- **Zipline cart and zipline cart with chest** (`tradewind_ropeway_carts:zipline_cart`, `tradewind_ropeway_carts:zipline_cart_chest`). Right-click a line (either kind) with the item to hang it there. It rolls downhill with Ropeway's physics, rebounds a little and stops at line ends or at a solid block in its path, a player can sit in the cart (right-click), hitting it picks it up. The chest cart has 27 slots (right-click opens it, contents drop when it is broken). Both are driven through a small adapter layer (`line/LineProvider`: `RopewayLines`, `ChainLines`).
  - **Winch.** `Line.winch`: one powered anchor of a Ropeway line pulls carts towards itself, by Ropeway's own rule and speed for riders (`ZipRider`).
  - **Line to line.** `Line.next` + `LineCart.straightOn`: at a shared anchor or knot a moving cart takes the line closest to straight on (or to where its rider looks), Ropeway's own limit for riders (about 72 degrees). It does not take a line whose winch would pull it straight back, so one powered anchor is a station; with the next anchor powered too it crosses.
  - **Loaded land.** `CartChunks`: a moving cart renews short tickets for its own chunk, the 24 blocks ahead and its line's ends, and near an end the land beyond (a Ropeway line is only known while its middle is loaded); they run out 3 seconds after it stops, nothing is saved, at most `maxLoadingCarts` carts at once. It never enters a chunk that does not tick entities yet, it waits at the edge. As in vanilla, a dimension with no player in it pauses after 15 seconds unless something force-loads a chunk there. An unloaded line is not a cut one (`Line.unloaded`).
  Recipes (shapeless): cart = minecart + a `#c:ropes` item; chest cart = chest minecart + a `#c:ropes` item. Vanilla minecart and chest models are the placeholder look.
- **One rope and one chain in every recipe (MM-D870).** `RecipeManagerMixin` + `RecipeRewrite` patch recipes of all mods as they load (Ropeway's sit in a built-in pack no datapack can override). A recipe whose result has the word `rope` in its id takes `#c:ropes` where it took string, one for one; other mods' ropes as ingredients (Rope, Axiomata, tarred rope, rope coupling) become `#c:ropes`; Epic Knights' steel chain becomes `minecraft:chain` and loses its own recipe. The tag (`data/c/tags/item/ropes.json`) lists `ropeway:rope`. Skybound's grappling hook costs 2 `#c:ropes`.
- **One rope on ships (MM-D878).** `OneRope`: what Ropeway's rope does depends on the block clicked. Mast, yard, stay fitting, cleat: Atmospherics' rigging (`RigRope`, hands the click to the tarred rope's own code). Rope connector, winch: an Aeronautics rope for 3 rope (`ShipRope`, hands it to the coupling's code). Anything else, a fence included, is Ropeway's own use; sneak-click a mast to hang a rope there. A shroud may still end at a fence, wall or connector. Tarred rope and coupling have no recipe, are in no creative tab and turn into rope in the inventory. `RiggingActionsMixin`, `StandingRiggingMixin`, `CleatBlockEntityMixin`, `StrandHolderMixin`: counting, taking and giving back; the client mixins `RigClientMixin`, `RigHintMixin`, `ShipRopeClientMixin`: previews and the gauge wheel. All only with those mods.
- **Ropes on ships (MM-658).** `line/StrandLines`: Create Aeronautics (Simulated) ropes as lines; their points are read every tick, so a rider moves with the rope. `mixin/client/StrandRideMixin` switches off Simulated's own ride. `ShipSide` + `HangingMixin`: a hanging rope or rope ladder on a Sable ship measures its drop in the world, not in the ship's own plot.
- **Skybound's hook on a line (MM-163).** `HookOnLine` (from `GrapplinghookEntityMixin`, only with Skybound): a thrown hook that passes within 0.8 of any line catches there, server side, through Skybound's own `serverAttach`; it moves with a line that moves and is let go when the line is cut. With the limited-hook game rule on, it does not catch. `mixin/client/HookJumpMixin`: jump in mid-swing keeps the rope (use the hook again to let go); at a ledge, at the top of the rope or on the ground it jumps off as before, and a key set for "Jump and Detach" always lets go.

- **Old ore lines (MM-173)** (`oreLines`, on). A structure, `tradewind_ropeway_carts:ore_line`: a mine in a hillside with a gabled station, 1 to 3 real Ropeway cables over gate-shaped masts, an ore tower at the foot; a chest cart with loot rests at the end of the first cable, an empty one at the end of the last. `oreline/Site` plans it from heights alone (cables at most 88 long, always falling, a rider clears the ground), `Works` holds the blocks, `OreLinePiece` places them and strings the cables. `./gw runLandServer -Pland_seed=1` looks at real ones and writes them to `build/land-out` for `tools/build-view`; `-Pland_count` counts how often a place is found.
- **Ore line of a mining town (MM-D864).** `oreline/OreLines.fromMine`, called by Cliff Villages (`MineLine`, by reflection): finds a slope near the town and a tunnel (`Tunnel`, a shortest-path search from the working to any landing of the mine's stair). `./gw runLandServer -Pland_seed=77 "-Pland_at=37,0 -24,-30" -Preal_mods=<folder with the Cliff Villages and Tradewind Lib jars>` builds real ones and walks the tunnel.

Setup commands (permission 2, for tours and tests; neither host mod lets `/summon` create its line entities): `/tradewind_ropeway_carts line cable|rope <anchorA> <anchorB>` strings a Ropeway line between two placed anchors, `/tradewind_ropeway_carts line chain <postA> <postB>` links two blocks with a Chains chain.

Config (`config/tradewind_ropeway_carts-common.toml`): `replaceRezippedRiding` (true), `handPull` (false), `maxSpeed` (1.1), `oreLines` (true), `cartsLoadChunks` (true), `maxLoadingCarts` (16), `hookCatchesLines` (true), `jumpKeepsRope` (true).

## What it patches in the other mods

| Target | How | Why |
|---|---|---|
| `com.evandev.zipline.Cables.getClosestCable` | Mixin, returns null while `replaceRezippedRiding` | Rezipped starts its ride from this lookup; off = one ride handler |
| `io.github.pozzitiv4ik.ropeway.common.Ride.step` | Mixin, zeroes the `pull` argument unless `handPull` | no uphill by hand; the winch is a separate code path and stays |
| `RecipeManager.apply` | Mixin | one rope, one chain |
| `Hanging.freeBelow` (Ropeway) | Mixin, only with Sable | the drop over a ship's side |
| `ZiplineClientManager.embark` (Simulated) | client Mixin | one ride handler |
| `GrapplinghookEntity.tick` (Skybound) | Mixin | the hook catches on lines |
| `GrapplingHookPhysicsController.updatePlayerPos` (Skybound) | client Mixin | jump keeps the rope |

## Building

Ropeway, Rezipped and Reconnectible Chains are **not redistributable build dependencies**. They are compile-only (`compileOnly files(...)`) and never committed or bundled; `libs/` is git-ignored. Put these files in `rope-unify/libs/` by hand:

| File | Mod | Source |
|---|---|---|
| `ropeway-1.0.2.jar` | Ropeway 1.0.2 | `~/dev/minecraft/jars/playtest-rope/` (Modrinth: ropeway) |
| `zipline-1.5.3+1.21.1-neoforge.jar` | Ziplines: Rezipped 1.5.3 | the "Rope Course Final" Prism instance `mods/` (Modrinth) |
| `connectiblechains-2.6.1+1.21.1-neoforge.jar` | Reconnectible Chains 2.6.1 | the same instance `mods/` (Modrinth) |
| `grapplemod-1.1+1.21.1.neoforge.jar` | Skybound 1.1 | the server's `mods/` (Modrinth) |
| `musketmod-1.21.1-neoforge-1.5.4.jar` | Musket Mod 1.5.4, optional: a real gun for `StrandTests` | Modrinth |

```
./gw build                  # -> build/libs/ropeunify-neoforge-1.21.1-1.2.0.jar (JDK 21)
./gw runGameTestServer      # server-side GameTests against the REAL mods (no client)
xvfb-run ./gw runHookClient     # a real client: hook onto a line, swing, jump (setting on, then off), climb, ride off with a pickaxe
./gw -Paero runGameTestServer   # the ship tests, with the real Sable, Create and Aeronautics; not at the same time as a run without -Paero
```

`./gw -Paero runGameTestServer` runs the ship tests with the real Sable, Create, Aeronautics and Atmospherics; `xvfb-run ./gw -Paero runClientAudit` starts a client and checks that every client mixin still fits. Never run a `-Paero` run beside a normal one: they share compiled classes.

GameTests (`src/gametest`, not shipped): pickaxe and hoe ride a Ropeway line (one `ZipRider`, no second entity) and a Chains line (pulley), a stick rides nothing, the trolley ride nothing, gravity carries a Chains rider downhill and W does not climb, `Ride.step` ignores the pull, Rezipped's cable lookup is off, cart placement/rolling/rest on both line kinds, sitting in and braking a cart, chest cart inventory through save/load and drop on break, Ropeway recipes accept `#c:ropes` and nothing crafts the trolley, the tour's `/ropeunify line` setup builds rideable lines, a solid block in the path holds a cart until it is removed.

`HangTests`: up and off onto a ledge, down to the end and to the ground, swing and leap, a wall in the way, along a cable, a hook from a bow. `-Paero` also runs `ShipTests` and `StrandTests` (Create Aeronautics' ropes, Skybound's hook, Musket Mod's guns). `tools/look.sh`: a real client climbs, swings, leaps and slides; pictures in `build/look-client/screenshots`.

Not covered without a client: rendering, the sneak and jump dismount keys on a real connection, sounds.
