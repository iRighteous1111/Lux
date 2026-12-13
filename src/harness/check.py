"""Check the real Lab framebuffer sequence with Python 3 and Pillow."""
from pathlib import Path
import sys
from PIL import Image, ImageFilter

root = Path(sys.argv[1])
files = sorted(root.glob("*.png"))
assert len(files)>200, len(files)
for i, path in enumerate(files):
    assert path.name == f"{i:05}.png"
    with Image.open(path) as im:
        assert im.size == (1600,900)
        im.verify()

def bounds(index):
    with Image.open(files[index]) as im:
        # Dark silhouette of the sword above the hotbar on the light test platform.
        mask = im.convert("L").point(lambda x: 255 if x<65 else 0)
        box = mask.filter(ImageFilter.MinFilter(5)).crop((0,0,1600,810)).getbbox()
        assert box
        return tuple(round(v / d, 3) for v,d in zip(box,(1600,900,1600,900)))

print(len(files),"frames")
for i in [3,26,38,72,115]:
    print(i,bounds(i))
    x0,y0,x1,y1=bounds(i)
    if i in (3,72):
        assert x0>.55 and y0<.2
    else:
        assert abs(x0-.37)<.05 and abs(y0-.41)<.06
        assert abs(x1-.81)<.05 and abs(y1-.76)<.06

