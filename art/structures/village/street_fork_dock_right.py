"""STR11: the town's streethead, a fork to the right whose side building is a dock building (the customs house;
``_streets.fork`` with ``dock``), and prints the BuildSpec as JSON."""
from _streets import fork

fork(left=False, dock=True)
