"""Generates the Ponder scene "railings" (PND4, PND6b; docs/almanac.md "Scenes") and prints the BuildSpec as JSON.

A 13x9x15 patch of shallow sea (sand, rocks and seagrass on y 0..1, sea water up to y 4) with a stone pier to the west
(x 0..1, z 5..7, from the seabed up to y 5, its top level with the deck) and a vessel from the ship set afloat beside
it, bow north (art/structures/ponder/_ship.py, a little longer than the standard: hull x 3..9, z 1..13, keel y 1, floor
y 2, hold y 3..4, deck y 5; the stem head and bowsprit forward, the transom with its name boards and rudder post aft).
Her bow and her starboard side and stern carry our dark oak bulwark on y 6. Her port (west) gunwale on y 6, the side
the default camera from the north-west sees (PND3), is the whole railing family of RAIL1, RAIL3 and RAIL4, from the
bow:

* the bow bulwark round the stem, its port end the corner at [3, 6, 4] (north and west edges), a bulwark gun port in
  it at [5, 6, 2] facing north (lid shut) and a cannon behind it (front [5, 6, 3], rear [5, 6, 4], facing north), the
  bow chaser, which the scene shows last with the bow bulwark;
* [3, 6, 5] an oak railing (the end post where it meets the bulwark) with a lantern standing on that post at [3, 7, 5];
* [3, 6, 6] a railing gate facing west, shut (the gangway opening onto the pier);
* [3, 6, 7] a railing between the gate and the port (no posts: both continue the run);
* [3, 6, 8] a railing port facing west, a cannon behind it (front [4, 6, 8], rear [5, 6, 8], facing west);
* [3, 6, 9..12] the run the scene lays block by block; [3, 6, 12] gets its second (south) edge by a second click, where
  the stern turns in;
* a swivel gun on top of [3, 6, 10], shifted to the railed (west) edge.

The blocks the scene changes are saved in their first look: the run's railings with the posts of the finished run, the
last one ([3, 6, 12]) with only its west edge and its end post; the gate shut; the gun port's lid shut. The helm stands
aft, a hatch amidships to starboard."""
from _ship import MOD, Piece, coil, sea_floor, sea_round, vessel

W, H, D = 13, 9, 15
X = 3  # the port gunwale's railing column
Y = 6  # the gunwale row (deck y 5)
GATE = (X, Y, 6)
PORT = (X, Y, 8)
RUN = (9, 12)
LANTERN = (X, Y + 1, 5)
SWIVEL = (X, Y + 1, 10)
GUN_PORT = (5, Y, 2)
PORT_GUN = ((4, Y, 8), (5, Y, 8))
BOW_GUN = ((5, Y, 3), (5, Y, 4))


def edges(block: str, north=False, east=False, south=False, west=False, nw=False, ne=False, se=False, sw=False) -> str:
    def b(v):
        return "true" if v else "false"
    return (f"{MOD}:{block}[east={b(east)},north={b(north)},post_ne={b(ne)},post_nw={b(nw)},post_se={b(se)},"
            f"post_sw={b(sw)},south={b(south)},waterlogged=false,west={b(west)}]")


p = Piece("ponder_railings", "Ponder: Railings", (W, H, D), {})
ship = vessel(p, cx=6, bow=1, length=13).build()
# the bulwark everywhere but the port gunwale's railing run (z 5..12)
port_side = [(X, z) for z in range(5, RUN[1] + 1)]
ship.bulwark(gaps=port_side)
p.put(*GUN_PORT, f"{MOD}:dark_oak_bulwark_port[facing=north,open=false,propped=false,waterlogged=false]")

# the pier
p.fill(0, 0, 5, 1, 5, 7, "minecraft:stone_bricks")
for z in (5, 6, 7):
    for y in (2, 3):
        if (z + y) % 2 == 0:
            p.put(1, y, z, "minecraft:mossy_stone_bricks")
p.put(0, 6, 7, "minecraft:barrel[facing=up,open=false]")
p.put(0, 6, 5, f"{MOD}:mooring_ring[face=floor,facing=east,waterlogged=false]")

# the port gunwale
p.put(X, Y, 5, edges("oak_railing", west=True, nw=True))
p.put(*LANTERN, "minecraft:lantern[hanging=false,waterlogged=false]")
p.put(*GATE, f"{MOD}:oak_railing_gate[facing=west,hinge=left,open=false,powered=false,waterlogged=false]")
p.put(X, Y, 7, edges("oak_railing", west=True))
p.put(*PORT, f"{MOD}:oak_railing_port[facing=west,waterlogged=false]")
for z in range(RUN[0], RUN[1] + 1):
    p.put(X, Y, z, edges("oak_railing", west=True, sw=(z == RUN[1])))
p.put(*SWIVEL, f"{MOD}:swivel_gun[load=empty,mount=west,piece=yoke,waterlogged=false]")

# the guns
p.put(*PORT_GUN[0], f"{MOD}:cannon[facing=west,load=empty,part=front,shot=ball,waterlogged=false]")
p.put(*PORT_GUN[1], f"{MOD}:cannon[facing=west,load=empty,part=rear,shot=ball,waterlogged=false]")
p.put(*BOW_GUN[0], f"{MOD}:cannon[facing=north,load=empty,part=front,shot=ball,waterlogged=false]")
p.put(*BOW_GUN[1], f"{MOD}:cannon[facing=north,load=empty,part=rear,shot=ball,waterlogged=false]")

# on deck
ship.hatch(7, 6, 7, 6)
p.put(6, Y, 11, f"{MOD}:helm[facing=south]")
coil(p, 8, Y, 11, "west")
sea_floor(p, 101, top=4, keep=[(2, 0, 10, 14)])
sea_round(p, ship, 4)

p.emit("ponder scene: a vessel at a pier, her port gunwale railed, gated and ported, her bow bulwarked, with guns and a "
       "swivel",
       ["Bow north. Hull x 3..9, z 1..13: keel y 1, floor y 2, deck y 5, gunwale y 6; sea y 1..4; pier x 0..1, z 5..7, "
        "y 0..5.",
        f"Gunwale x {X}, y {Y}: bulwark corner z 4 (bow bulwark round the stem, gun port {list(GUN_PORT)}), railing z 5, "
        f"gate z 6, railing z 7, port z 8, run z {RUN[0]}..{RUN[1]}; lantern {list(LANTERN)}, swivel {list(SWIVEL)}.",
        f"Cannons: {[list(c) for c in PORT_GUN]} facing west, {[list(c) for c in BOW_GUN]} facing north."])
