"""Generates the Ponder scene "loading and firing the cannon" (ALM4, PND6b; docs/almanac.md "Scenes") and prints the
BuildSpec as JSON.

A 13x8x13 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a small vessel from the
ship set afloat in it, bow north (art/structures/ponder/_ship.py: hull x 3..9, z 1..11, keel y 1, floor y 2, hold
y 3..4, deck y 5, our dark oak bulwark on y 6, the stem head and bowsprit forward, the transom with its name boards
and rudder post aft). Her waist is a small gun deck: a bulwark gun port in the port (west) bulwark at [3, 6, 6] facing
west, the side the default Ponder camera (from the north-west) looks at, and the cannon behind it with its muzzle
through the port (master at [4, 6, 6], rear at [5, 6, 6], facing west, nothing loaded; the lid stands open because a
cannon is run out at it, BulwarkPortBlock). The gun's stores stand on deck beside its breech: the powder barrel to
its left (south, [5, 6, 8]) and the shot chest to its right (north, [5, 6, 4]). A twin gun is run out to starboard
([8, 6, 6], rear [7, 6, 6], its port [9, 6, 6]), the helm stands aft. The scene (almanac/ponder/CannonLoadingScene)
steps the master's ``load`` state through the real CannonLoad values and fires to port.

Unlike the jigsaw pieces this NBT is not a world structure: tools/schem_to_structure.py writes the ``ponder`` group to
``assets/pirates_n_ships/ponder/<piece>.nbt``, where Ponder loads the scene's schematic from."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 8, 13
GUN = (4, 6, 6)
POWDER = (5, 6, 8)
SHOT = (5, 6, 4)


def cannon(x: int, z: int, facing: str, part: str) -> str:
    return f"{MOD}:cannon[facing={facing},load=empty,part={part},shot=ball,waterlogged=false]"


def port(facing: str) -> str:
    return f"{MOD}:dark_oak_bulwark_port[facing={facing},open=true,propped=false,waterlogged=false]"


p = Piece("ponder_cannon_loading", "Ponder: Loading and Firing the Cannon", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=11).build().bulwark()
# the port gun, run out through its port
p.put(3, 6, 6, port("west"))
p.put(*GUN, cannon(4, 6, "west", "front"))
p.put(5, 6, 6, cannon(5, 6, "west", "rear"))
# the starboard gun, its twin
p.put(9, 6, 6, port("east"))
p.put(8, 6, 6, cannon(8, 6, "east", "front"))
p.put(7, 6, 6, cannon(7, 6, "east", "rear"))
# the stores beside the port gun's breech
p.put(*POWDER, f"{MOD}:cargo_barrel")
p.put(*SHOT, "minecraft:chest[facing=east,type=single,waterlogged=false]")
p.put(6, 6, 9, f"{MOD}:helm[facing=south]")
coil(p, 8, 6, 9, "west")
coil(p, 6, 6, 3, "north")
sea_floor(p, 53, top=4, keep=[(2, 0, 10, 12)])
sea_round(p, ship, 4)

p.emit("ponder scene: a small vessel afloat with a cannon run out at a gun port to port, its powder and shot beside it",
       ["Bow (north) at z 1. Hull x 3..9, z 1..11: keel y 1, floor y 2, deck y 5, bulwark y 6. Sea water y 1..4.",
        f"Cannon master {list(GUN)} facing west through the port [3, 6, 6], rear [5, 6, 6]; powder barrel "
        f"{list(POWDER)}, shot chest {list(SHOT)}; a twin gun to starboard [8, 6, 6]."])
