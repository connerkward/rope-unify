# rope-unify (`ropeunify`)

NeoForge 1.21.1 add-on that makes **Ropeway** lines and **Reconnectible Chains / Ziplines: Rezipped** lines feel like one rope system.
Design and decisions: `../docs/design/2026-12-13-rope-unification.md` (MM-150).

## What it does

- **One ride tool, one set of controls.** Hold a pickaxe, hoe or wrench (item tag `zipline:attachment`) and right-click any line you look at, Ropeway rope/cable or Chains line, and you ride it. S brakes, sneak lets go, jump lets go with a forward launch. Gravity only: W does not pull you uphill (Ropeway's redstone winch is the way up).
  - Ropeway lines are ridden by Ropeway's own rider entity (winch, hopping between lines at anchors, sounds, advancements).
  - Chains lines are ridden by `LineCart` in pulley form, which runs Ropeway's own `Ride.step` physics, so speed, drag, braking and end-of-line easing are identical.
  - Rezipped's own "hold use and jump up to a cable" ride is switched off (config `replaceRezippedRiding`), so exactly one handler fires. Rezipped still supplies the tool tag and the Chains cable curve.
  - The Ropeway trolley (the pulley) stays in the game and rides exactly like a pickaxe, but its Chains-line speed cap is multiplied by `trolleySpeedMultiplier` (default 1.5). On Ropeway lines it uses Ropeway's own rider and cap.
- **Zipline cart and zipline cart with chest** (`tradewind_ropeway_carts:zipline_cart`, `tradewind_ropeway_carts:zipline_cart_chest`). Right-click a line (either kind) with the item to hang it there. It rolls downhill with Ropeway's physics, rebounds a little and stops at line ends or at a solid block in its path, a player can sit in the cart (right-click), hitting it picks it up. The chest cart has 27 slots (right-click opens it, contents drop when it is broken). Both are driven through a small adapter layer (`line/LineProvider`: `RopewayLines`, `ChainLines`).
  Recipes (shapeless): cart = minecart + a `#c:ropes` item; chest cart = chest minecart + a `#c:ropes` item. Vanilla minecart and chest models are the placeholder look.
- **Ropeway recipes on `#c:ropes`.** Ropeway's recipes sit in a built-in pack that datapacks cannot override, so a Mixin (`RecipeManagerMixin` + `RecipeRewrite`) rewrites every `ropeway:rope` ingredient to the `c:ropes` tag while recipes load. The tag (`data/c/tags/item/ropes.json`) lists `ropeway:rope`. Skybound's grappling hook costs 2 `#c:ropes` (`data/grapplemod/recipe/grappling_hook.json`).

Setup commands (permission 2, for tours and tests; neither host mod lets `/summon` create its line entities): `/ropeunify line cable|rope <anchorA> <anchorB>` strings a Ropeway line between two placed anchors, `/ropeunify line chain <postA> <postB>` links two blocks with a Chains chain.

Config (`config/tradewind_ropeway_carts-common.toml`): `replaceRezippedRiding` (true), `handPull` (false), `maxSpeed` (1.1).

## What it patches in the other mods

| Target | How | Why |
|---|---|---|
| `com.evandev.zipline.Cables.getClosestCable` | Mixin, returns null while `replaceRezippedRiding` | Rezipped starts its ride from this lookup; off = one ride handler |
| `io.github.pozzitiv4ik.ropeway.common.Ride.step` | Mixin, zeroes the `pull` argument unless `handPull` | no uphill by hand; the winch is a separate code path and stays |
| `RecipeManager.apply` | Mixin | rope ingredients to `#c:ropes` |

## Building

Ropeway, Rezipped and Reconnectible Chains are **not redistributable build dependencies**. They are compile-only (`compileOnly files(...)`) and never committed or bundled; `libs/` is git-ignored. Put these three files in `rope-unify/libs/` by hand:

| File | Mod | Source |
|---|---|---|
| `ropeway-1.0.2.jar` | Ropeway 1.0.2 | `~/dev/minecraft/jars/playtest-rope/` (Modrinth: ropeway) |
| `zipline-1.5.3+1.21.1-neoforge.jar` | Ziplines: Rezipped 1.5.3 | the "Rope Course Final" Prism instance `mods/` (Modrinth) |
| `connectiblechains-2.6.1+1.21.1-neoforge.jar` | Reconnectible Chains 2.6.1 | the same instance `mods/` (Modrinth) |

```
./gw build                  # -> build/libs/ropeunify-neoforge-1.21.1-1.0.0.jar (JDK 21)
./gw runGameTestServer      # server-side GameTests against the REAL mods (no client)
```

GameTests (`src/gametest`, not shipped): pickaxe and hoe ride a Ropeway line (one `ZipRider`, no second entity) and a Chains line (pulley), a stick rides nothing, the trolley ride nothing, gravity carries a Chains rider downhill and W does not climb, `Ride.step` ignores the pull, Rezipped's cable lookup is off, cart placement/rolling/rest on both line kinds, sitting in and braking a cart, chest cart inventory through save/load and drop on break, Ropeway recipes accept `#c:ropes` and nothing crafts the trolley, the tour's `/ropeunify line` setup builds rideable lines, a solid block in the path holds a cart until it is removed.

Not covered without a client: rendering, the sneak and jump dismount keys on a real connection, sounds.
