"""Refresh only the hm08 passes after a weighting change."""
from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parent))
from render import render, POC_EXERCISES
for kind in POC_EXERCISES:render(kind,'natural')
