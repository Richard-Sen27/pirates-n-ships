"""Generates the armed pirate cutter BuildSpec (SHIP4a): the same blocks as the navy cutter. Prints JSON."""
import json
import os
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import cutter  # noqa: E402  (same folder)

print(json.dumps(cutter.armed_spec("pns_pirate_cutter_armed", "Pirate Cutter (armed)")))
