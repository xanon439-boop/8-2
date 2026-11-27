import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
def load_all():
    cache = '/home/claude/kr/hoi_ll.json'
    if os.path.exists(cache): return {int(k): tuple(v) for k, v in json.load(open(cache)).items()}
    import extract  # noqa (heavy) - not used
