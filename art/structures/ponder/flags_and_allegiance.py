"""Generates the Ponder scene "flags_and_allegiance" (PND2, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec.

A 15x9x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water on y 1..2) with two small boats from the
ship set (art/structures/ponder/_ship.py, as in "steering at the helm") lying on the water, bows north, both z 2..10
(bowsprit z 1, name boards and rudder post z 11), floor y 3, wale y 4, deck y 5, our dark oak bulwark on y 6: ours on
the west (x 1..5, cx 3) with her helm at [3, 6, 7] and a bare two-block flagpole standing in a flag pedestal (FLG3) on
her afterdeck (the pedestal at [3, 6, 9], the pole [3, 7, 9] and its head [3, 8, 9]), and a navy patrol on the east
(x 9..13, cx 11) with her own two-block pole on her afterdeck ([11, 6, 9], [11, 7, 9]) under the navy flag. The scene
(almanac/ponder/FlagsAndAllegianceScene) hoists, swaps and strikes our colours through the pole head's real state
and shows the patrol later (her cells exactly, ``SetShip``)."""
from _ship import MOD, Piece, coil, sea, sea_floor, vessel

W, H, D = 15, 9, 13
OUR_POLE = (3, 6, 9)
NAVY_POLE = (11, 6, 9)

p = Piece("ponder_flags_and_allegiance", "Ponder: Flags and Allegiance", (W, H, D), {})
ours = vessel(p, cx=3, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build().bulwark()
navy = vessel(p, cx=11, bow=2, length=9, beam=2, keel=None, floor=3, deck=5).build().bulwark()
p.put(3, 6, 7, f"{MOD}:helm[facing=south]")
coil(p, 2, 6, 4, "east")
x, y, z = OUR_POLE
p.put(x, y, z, f"{MOD}:flag_pedestal[pole=true,waterlogged=false]")
p.put(x, y + 1, z, f"{MOD}:flagpole[facing=north,flag=none,part=middle,waterlogged=false]")
p.put(x, y + 2, z, f"{MOD}:flagpole[facing=north,flag=none,part=top,waterlogged=false]")
x, y, z = NAVY_POLE
p.put(x, y, z, f"{MOD}:flagpole[facing=north,flag=none,part=bottom,waterlogged=false]")
p.put(x, y + 1, z, f"{MOD}:flagpole[facing=north,flag=navy,part=top,waterlogged=false]")
p.put(11, 6, 7, f"{MOD}:helm[facing=south]")
coil(p, 12, 6, 4, "west")
sea_floor(p, 71, top=2, rocks=4, grass=16, kelp=0)
sea(p, 2)

p.emit("ponder scene: our boat with a bare two-block flagpole in a pedestal and a navy patrol with hers under the "
       "navy flag",
       ["Bows north. Ours x 1..5, the patrol x 9..13, both z 2..10: floor y 3, deck y 5, bulwark y 6; sea y 1..2.",
        f"Our pedestal {list(OUR_POLE)} and the pole above it; the navy pole {list(NAVY_POLE)} and above (navy flag at "
        f"the head)."])
