"""Generates the armed navy cutter BuildSpec (SHIP4a): the cutter with a gun a side behind open bulwark ports, a shot
locker in the hold and two swivel guns on the taffrail. Prints JSON."""
import json
import os
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cutter  # noqa: E402  (same folder)

print(json.dumps(cutter.armed_spec("pns_navy_cutter_armed", "Navy Cutter (armed)")))
