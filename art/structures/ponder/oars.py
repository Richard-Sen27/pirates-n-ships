"""Generates the Ponder scene "oars" (OAR1, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water on y 1..2) with a cutter from the ship set
(art/structures/ponder/_ship.py, as in "steering at the helm") lying on the water, bow north: x 4..8, z 2..10
(bowsprit z 1, name boards and rudder post z 11), floor y 3 (on the sea, not in it), wale y 4, deck y 5. Her bow,
stern and the ends of her sides carry our dark oak bulwark on y 6; amidships her port (west) side is a dark oak railing
from z 4 to z 8 (the rail a standing rower rows over), and her starboard side is a row of two dark oak oar benches at
[8, 6, 4] and [8, 6, 5] with their thole pins to starboard (facing east), then an open stretch at z 6..7 where a
standing rower works his oar over the side. The helm stands aft at [6, 6, 8] facing south. The scene
(almanac/ponder/OarsScene) puts the crew on deck, sends them to the rail and the bench and gives them their oars."""
from _ship import MOD, Piece, coil, railing_posts, railing_state, sea, sea_floor, vessel

W, H, D = 13, 8, 13
BENCHES = ((8, 6, 4), (8, 6, 5))
BENCH = BENCHES[1]
HELM = (6, 6, 8)
RAIL_X = 4
RAIL_Z = (4, 8)

p = Piece("ponder_oars", "Ponder: Oars", (W, H, D), {})
boat = vessel(p, cx=6, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build()
port = [(RAIL_X, z) for z in range(RAIL_Z[0], RAIL_Z[1] + 1)]
starboard = [(8, z) for z in range(4, 8)]
boat.bulwark(gaps=port + starboard)
rails = {(RAIL_X, 6, z): boat.outboard(RAIL_X, z) for (_, z) in port}
for cell, posts in railing_posts(rails).items():
    p.put(*cell, railing_state("dark_oak_railing", rails[cell], posts))
for bench in BENCHES:
    p.put(*bench, f"{MOD}:dark_oak_oar_bench[facing=east]")
p.put(*HELM, f"{MOD}:helm[facing=south]")
coil(p, 5, 6, 3, "east")
sea_floor(p, 109, top=2, rocks=4, grass=14, kelp=0)
sea(p, 2)

p.emit("ponder scene: a cutter lying on the water with a railing to port, oar benches to starboard and the helm aft",
       ["Bow north. Boat x 4..8, z 2..10: floor y 3, wale y 4, deck y 5, bulwark y 6; sea y 1..2.",
        f"Railing on the west edge x {RAIL_X}, y 6, z {RAIL_Z[0]}..{RAIL_Z[1]}; oar benches {[list(b) for b in BENCHES]} "
        f"facing east, open side [8, 6, 6..7]; helm {list(HELM)}."])
