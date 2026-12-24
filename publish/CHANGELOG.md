# Changelog

## 1.7.1

- Climb any rope with bare hands. Use an empty hand on it and walk: up, down or across, whichever way you look.
- Swing on a hanging rope. Look out from it, push in time, and jump to fly off with your speed. Works from a ship's rigging too.
- Shoot your grappling hook. Hold it in your off hand and fire a bow, crossbow or musket: the hook flies instead of the shot, faster than you can throw it.
- At the foot of a line you land on your feet.
## 1.6.0

- With Skybound: throw the grappling hook at a line and it catches there. Swing from it, climb up, and ride off along the line with a pickaxe. Works on Ropeway lines, chains and ship ropes. Setting: `hookCatchesLines`.
- With Skybound: jump in mid-swing no longer drops you off the rope. Use the hook again to let go. At a ledge, jump still takes you up and off. Setting: `jumpKeepsRope`.

## 1.5.1

- No change in play: a new test sends carts over two chains, both ways.

## 1.5.0

- Carts pass from one line to the next at a shared post, as riders on Ropeway lines already did. They go straight on, not round sharp corners.
- A powered anchor is a station: the cart stops there. Power the next anchor too and it goes over and on.

## 1.4.0

- Ropeway's redstone winch now pulls carts too. Power the anchor at the top and the cart climbs with its cargo; cut the power and it rolls back down.
- A rolling cart keeps the land just ahead of it loaded, so cargo arrives with nobody near. A few seconds after it stops it holds nothing. Settings: `cartsLoadChunks` and `maxLoadingCarts` (16).
- Fixed: a cart could break and spill its chest when part of its line was out of loaded land. It now waits.

## 1.3.1

- No change in play: a new test winds a winch out and in with the one rope.

## 1.3.0

- One rope for ships too. With Create Atmospherics, use the rope on a mast, yard, stay fitting or cleat to rig stays, shrouds, sheets and braces. With Create Aeronautics, use it on a rope connector or winch to string a rope, for 3 rope.
- Tarred rope and the rope coupling are gone. Any you still have turn into rope in your inventory, and lines you take down give rope back.
- The rope bolt of the Rope mod can be crafted again; it had ended up with the same recipe as the rope arrow.

## 1.2.0

- Create Aeronautics ropes can be ridden like any other line: right-click one with a pickaxe, also when it hangs from a moving ship.
- Hanging ropes and rope ladders work over a ship's side. They stop just under the water, or at the quay.
- One rope and one chain in every recipe. Rope is made of string or vine; other mods' ropes, coils, railings and couplings are made of that rope, and the plain chain is used wherever a chain is needed.
- Mining towns from Rugged Cliff Villages get an ore line down another side of their hill, with a tunnel to the town's mine.

## 1.1.1

- Old ore lines are on by default. They appear in newly explored land; `oreLines` in the config switches them off.

## 1.1.0

- New, off by default (`oreLines`): old ore lines in new land. A mine in a hillside, its cable over wooden masts to an ore tower in the valley, loot in the works and carts still hanging on the line. Ride it down.
- A cart no longer drops off its line when it loads before the line does.

## 1.0.1

- No change in play: the setup command is described by its current name.

## 1.0.0

First public release.
- One ride tool and one set of controls for Ropeway, Chains and Rezipped lines.
- Zipline cart and zipline cart with chest.
- Ropeway recipes accept any item in c:ropes.
