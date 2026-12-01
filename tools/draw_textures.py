#!/usr/bin/env python3
"""Rebuild the original pixel-art textures. Requires Pillow only; not needed to build the mod."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/arcane_staff'

def canvas(size):
    img = Image.new('RGBA', (size, size))
    return img, ImageDraw.Draw(img)

staff, d = canvas(32)
# Obsidian haft and bevels.
d.polygon([(2,26),(14,14),(17,14),(20,17),(7,30),(4,30),(2,28)], fill='#171323')
d.polygon([(3,26),(15,14),(17,15),(18,17),(6,29),(4,29)], fill='#50385f')
d.line([(4,26),(15,15),(16,16)], fill='#95749b', width=1)
d.line([(6,27),(17,16)], fill='#322344', width=2)
# Pierced gold fastenings, leather wrap and foot.
for x,y in [(4,26),(10,20),(15,15)]:
    d.polygon([(x-1,y),(x+1,y-2),(x+4,y+1),(x+2,y+3)], fill='#2c1d2b')
    d.line([(x,y-1),(x+3,y+2)], fill='#b98258', width=2)
    d.line([(x,y-1),(x+1,y)], fill='#ffe2a0', width=1)
d.point((7,28), fill='#7c4552')
# Forged bezel with pointed shoulders, and violet crystal facets.
d.polygon([(13,16),(13,11),(16,7),(19,8),(20,3),(25,1),(29,4),(30,10),(27,15),(24,17),(23,20),(19,20),(17,19)], fill='#21132b')
d.polygon([(14,15),(15,10),(18,9),(20,12),(23,15),(26,14),(24,17),(22,19),(19,18)], fill='#875457')
d.line([(14,14),(16,10),(18,10),(20,13),(22,15),(25,15)], fill='#ffc88e', width=1)
d.line([(16,15),(19,17),(21,17),(23,16)], fill='#d59765', width=1)
d.polygon([(18,9),(20,4),(24,2),(28,4),(29,8),(27,13),(24,15),(20,13)], fill='#67369a')
d.polygon([(19,8),(21,4),(24,3),(26,5),(24,10),(20,12)], fill='#be78ee')
d.polygon([(24,3),(28,5),(25,8),(24,10),(23,6)], fill='#e8aafa')
d.polygon([(29,8),(26,12),(24,14),(22,12),(24,10)], fill='#9a4fcd')
d.line([(21,5),(24,3),(26,4)], fill='#ffe1ff', width=1)
d.point((20,7), fill='#ecd0fb')
d.point((28,10), fill='#c47cf7')
d.point((23,13), fill='#d195f1')
# Floating sparks distinguish the sprite from vanilla equipment.
for x,y,c in [(17,4,'#9963d9'),(17,5,'#d1a3ff'),(16,5,'#a575e0'),(28,17,'#c691fa'),(30,13,'#a36dec'),(22,22,'#8a5ab7')]:
    d.point((x,y), fill=c)
staff.save(root / 'textures/item/staff.png')

jade, j = canvas(32)
# Tumbled-cut shard with a deep outline, the same violet palette as the original staff.
j.polygon([(6,19),(8,11),(13,6),(20,3),(26,7),(29,13),(27,21),(21,27),(14,29),(8,25)], fill='#21132b')
j.polygon([(7,19),(9,12),(14,7),(20,4),(25,8),(28,13),(26,20),(21,26),(14,28),(9,24)], fill='#67369a')
j.polygon([(9,18),(11,12),(15,8),(20,5),(23,8),(22,13),(16,19),(13,21)], fill='#be78ee')
j.polygon([(20,5),(25,9),(27,13),(22,13),(19,9)], fill='#e8aafa')
j.polygon([(22,13),(27,14),(25,20),(20,25),(14,27),(13,22),(17,19)], fill='#9a4fcd')
j.polygon([(8,19),(13,22),(14,27),(10,24)], fill='#462266')
j.polygon([(16,19),(20,17),(22,15),(22,19),(18,23),(15,24)], fill='#c47cf7')
j.line([(11,12),(15,8),(20,5),(22,6)], fill='#ffe1ff', width=1)
j.line([(10,17),(13,15),(16,13),(18,10)], fill='#ecd0fb', width=1)
j.line([(15,25),(19,24),(23,21),(25,18)], fill='#d195f1', width=1)
j.point((13,12), fill='#ffe1ff'); j.point((22,17), fill='#e8aafa')
for x,y in [(5,8),(7,8),(6,7),(6,9),(27,26),(26,27),(28,27),(27,28)]:
    j.point((x,y), fill='#a575e0')
j.point((6,8), fill='#ffe1ff'); j.point((27,27), fill='#e8aafa'); j.point((28,4), fill='#be78ee')
jade.save(root / 'textures/item/magical_jade_stone.png')

bolt,b = canvas(16)
b.polygon([(9,1),(3,8),(7,8),(5,15),(13,6),(9,6),(12,1)], fill='#174b76')
b.polygon([(9,2),(4,7),(8,7),(6,13),(12,7),(8,7),(11,2)], fill='#74dcff')
b.line([(9,2),(6,6),(8,6),(8,9)], fill='#dcfcff')
b.point((2,4), fill='#598ddb'); b.point((13,10), fill='#82d2ff'); b.point((12,12), fill='#4269af')
bolt.save(root / 'textures/gui/lightning.png')

fire,f = canvas(16)
f.polygon([(2,10),(3,6),(6,8),(6,5),(9,1),(9,4),(13,7),(14,11),(11,14),(6,15),(3,13)], fill='#842d52')
f.polygon([(3,10),(5,8),(7,9),(7,5),(9,3),(9,6),(12,8),(13,11),(10,14),(6,14),(4,12)], fill='#ff784f')
f.polygon([(6,12),(7,9),(8,10),(10,7),(11,10),(11,12),(9,14),(7,14)], fill='#ffc766')
f.line([(9,11),(9,12),(8,13)], fill='#fff0b0'); f.point((4,3), fill='#ffad70'); f.point((13,4), fill='#d55c60')
fire.save(root / 'textures/gui/fire.png')

clones,c = canvas(16)
c.polygon([(10,1),(15,5),(11,10),(7,7),(6,4)], fill='#7953b3')
c.line([(10,2),(13,5),(11,7)], fill='#dcb0ff')
c.polygon([(6,3),(12,8),(11,12),(6,15),(1,11),(1,7)], fill='#5e378f')
c.polygon([(6,4),(11,8),(10,11),(6,14),(2,10),(2,7)], fill='#bd85ff')
c.polygon([(6,5),(10,8),(9,10),(6,13),(3,10),(3,7)], fill='#8760ca')
c.line([(3,7),(6,5),(9,7)], fill='#e6cdff')
c.point((5,8), fill='#f2e5ff'); c.point((8,8), fill='#f2e5ff'); c.point((6,10), fill='#c89aff')
clones.save(root / 'textures/gui/clones.png')

icon, g = canvas(128)
g.rounded_rectangle((5,5,122,122), radius=19, fill='#171123', outline='#64447d', width=3)
g.rounded_rectangle((11,11,116,116), radius=15, fill='#251936', outline='#352247', width=2)
for radius,col in [(43,'#423059'),(36,'#5c3e73')]:
    g.polygon([(64,64-radius),(64+radius,64),(64,64+radius),(64-radius,64)], outline=col, width=2)
for x,y,col in [(33,34,'#83e9ff'),(30,85,'#ffaf72'),(94,94,'#d7b4ff')]:
    g.polygon([(x,y-4),(x+4,y),(x,y+4),(x-4,y)], fill=col)
icon.alpha_composite(staff.resize((96,96), Image.Resampling.NEAREST), (16,16))
icon.save(root / 'icon.png')
