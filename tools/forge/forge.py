"""blender -b -P tools/forge/forge.py -- [name ...]"""
import sys, time
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
import ships
fns = list(ships.ALL)
try:
    import sets; fns += sets.ALL
except ModuleNotFoundError: pass
want = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
for f in fns:
    if not want or f.__name__ in want: t = time.time(); f(); print(f'   {time.time() - t:.0f}s', flush=True)
