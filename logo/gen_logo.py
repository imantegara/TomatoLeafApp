# Satu sumber geometri -> SVG/PNG pratinjau + VectorDrawable Android (identik).
# Jalankan dari folder logo/:  python gen_logo.py
# Konsep: buah tomat + kelopak hijau, dipindai garis scan, di atas gradient indigo.
import os, cairosvg

def spot(cx, cy, r): return f"M{cx-r},{cy} a{r},{r} 0 1,0 {2*r},0 a{r},{r} 0 1,0 {-2*r},0 Z"

# Koordinat 108x108 (zona aman ikon bulat = lingkaran r~33 dari pusat 54,54)
BODY   = "M33,58 a21,19 0 1,0 42,0 a21,19 0 1,0 -42,0 Z"
SHADE  = "M74.7,54.7 A21,19 0 0,1 43.5,74.5 Q63,70 74.7,54.7 Z"      # bayangan kanan-bawah
HILITE = "M41.5,56 C40.5,51.5 42.5,48 46,46.5"                        # kilau kiri-atas
STEM   = "M54,41.5 L55.5,32"
LEAF_L = "M54,41.5 C48,37 41,38 37,43.5 C43,46.5 50,46 54,41.5 Z"
LEAF_R = "M54,41.5 C60,37 67,38 71,43.5 C65,46.5 58,46 54,41.5 Z"
LEAF_F = "M54,41.5 C50.5,46 50.5,50.5 54,53.5 C57.5,50.5 57.5,46 54,41.5 Z"
SPOTS  = " ".join([spot(63.5, 52.5, 1.7), spot(47, 69, 1.4)])
SCAN   = "M29,62 H79"
C = dict(g0="#5B4BDB", g1="#1E1B5E", body="#FF5148", shade="#E03A32", spot="#8E2420",
         leaf="#7ED36F", leaf2="#55B552", scan="#A5F3FC", mono="#FF000000")
K = 1.2   # perbesar seluruh gambar dari pusat
GOPEN  = f'<group android:scaleX="{K}" android:scaleY="{K}" android:pivotX="54" android:pivotY="54">'
GCLOSE = '</group>'
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'

def vec_paths(indent="    "):
    P = [
     f'<path android:pathData="{BODY}" android:fillColor="{C["body"]}"/>',
     f'<path android:pathData="{SHADE}" android:fillColor="{C["shade"]}"/>',
     f'<path android:pathData="{HILITE}" android:strokeColor="#FFFFFF" android:strokeAlpha="0.55" android:strokeWidth="3" android:strokeLineCap="round"/>',
     f'<path android:pathData="{SPOTS}" android:fillColor="{C["spot"]}"/>',
     f'<path android:pathData="{STEM}" android:strokeColor="{C["leaf2"]}" android:strokeWidth="3.4" android:strokeLineCap="round"/>',
     f'<path android:pathData="{LEAF_L}" android:fillColor="{C["leaf"]}"/>',
     f'<path android:pathData="{LEAF_R}" android:fillColor="{C["leaf"]}"/>',
     f'<path android:pathData="{LEAF_F}" android:fillColor="{C["leaf2"]}"/>',
     f'<path android:pathData="{SCAN}" android:strokeColor="{C["scan"]}" android:strokeAlpha="0.28" android:strokeWidth="8" android:strokeLineCap="round"/>',
     f'<path android:pathData="{SCAN}" android:strokeColor="{C["scan"]}" android:strokeWidth="2.6" android:strokeLineCap="round"/>',
    ]
    return "\n".join(indent + p for p in [GOPEN] + P + [GCLOSE])

foreground = f'''<?xml version="1.0" encoding="utf-8"?>
<vector {NS}
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
{vec_paths()}
</vector>
'''
# Ikon tema Android 13+ (satu warna)
monochrome = f'''<?xml version="1.0" encoding="utf-8"?>
<vector {NS}
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    {GOPEN}
    <path android:pathData="{BODY}" android:strokeColor="{C["mono"]}" android:strokeWidth="3"/>
    <path android:pathData="{SPOTS}" android:fillColor="{C["mono"]}"/>
    <path android:pathData="{STEM}" android:strokeColor="{C["mono"]}" android:strokeWidth="3.4" android:strokeLineCap="round"/>
    <path android:pathData="{LEAF_L} {LEAF_R} {LEAF_F}" android:fillColor="{C["mono"]}"/>
    <path android:pathData="{SCAN}" android:strokeColor="{C["mono"]}" android:strokeWidth="2.8" android:strokeLineCap="round"/>
    {GCLOSE}
</vector>
'''
background = f'''<?xml version="1.0" encoding="utf-8"?>
<vector {NS}
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:pathData="M0,0h108v108h-108z">
        <aapt:attr name="android:fillColor">
            <gradient android:startX="0" android:startY="0" android:endX="108" android:endY="108" android:type="linear">
                <item android:offset="0" android:color="{C["g0"]}"/>
                <item android:offset="1" android:color="{C["g1"]}"/>
            </gradient>
        </aapt:attr>
    </path>
</vector>
'''
# Logo header di dalam aplikasi: potong area tengah 72x72 dari kanvas 108
logo = f'''<?xml version="1.0" encoding="utf-8"?>
<vector {NS}
    android:width="64dp" android:height="64dp"
    android:viewportWidth="72" android:viewportHeight="72">
    <group android:translateX="-18" android:translateY="-18">
{vec_paths("        ")}
    </group>
</vector>
'''
bg_logo = f'''<?xml version="1.0" encoding="utf-8"?>
<shape {NS} android:shape="rectangle">
    <gradient android:angle="315" android:startColor="{C["g0"]}" android:endColor="{C["g1"]}" android:type="linear"/>
    <corners android:radius="16dp"/>
</shape>
'''
adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''

def svg_icon(mask):  # 'none' | 'circle' | 'squircle'
    clip = {'circle': '<circle cx="54" cy="54" r="54"/>',
            'squircle': '<rect width="108" height="108" rx="26"/>',
            'none': '<rect width="108" height="108"/>'}[mask]
    return f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="512" height="512">
 <defs><linearGradient id="g" x1="0" y1="0" x2="108" y2="108" gradientUnits="userSpaceOnUse">
  <stop offset="0" stop-color="{C["g0"]}"/><stop offset="1" stop-color="{C["g1"]}"/></linearGradient>
  <clipPath id="m">{clip}</clipPath></defs>
 <g clip-path="url(#m)"><rect width="108" height="108" fill="url(#g)"/>
  <g transform="translate(54 54) scale({K}) translate(-54 -54)">
  <path d="{BODY}" fill="{C["body"]}"/>
  <path d="{SHADE}" fill="{C["shade"]}"/>
  <path d="{HILITE}" fill="none" stroke="#FFFFFF" stroke-opacity="0.55" stroke-width="3" stroke-linecap="round"/>
  <path d="{SPOTS}" fill="{C["spot"]}"/>
  <path d="{STEM}" fill="none" stroke="{C["leaf2"]}" stroke-width="3.4" stroke-linecap="round"/>
  <path d="{LEAF_L}" fill="{C["leaf"]}"/>
  <path d="{LEAF_R}" fill="{C["leaf"]}"/>
  <path d="{LEAF_F}" fill="{C["leaf2"]}"/>
  <path d="{SCAN}" fill="none" stroke="{C["scan"]}" stroke-opacity="0.28" stroke-width="8" stroke-linecap="round"/>
  <path d="{SCAN}" fill="none" stroke="{C["scan"]}" stroke-width="2.6" stroke-linecap="round"/>
  </g>
 </g></svg>'''

if __name__ == "__main__":
    here = os.path.dirname(os.path.abspath(__file__))
    res = os.path.join(here, "..", "app", "src", "main", "res")
    def w(rel, txt):
        open(os.path.join(res, rel), "w", encoding="utf-8").write(txt); print("tulis", rel)
    w("drawable/ic_launcher_foreground.xml", foreground)
    w("drawable/ic_launcher_monochrome.xml", monochrome)
    w("drawable/ic_launcher_background.xml", background)
    w("drawable/ic_logo.xml", logo)
    w("drawable/bg_logo.xml", bg_logo)
    w("mipmap-anydpi-v26/ic_launcher.xml", adaptive)
    w("mipmap-anydpi-v26/ic_launcher_round.xml", adaptive)
    for name, mask in [("logo_512.png", "squircle"), ("logo_512_bulat.png", "circle")]:
        cairosvg.svg2png(bytestring=svg_icon(mask).encode(), write_to=os.path.join(here, name),
                         output_width=512, output_height=512)
        print("tulis logo/" + name)
    open(os.path.join(here, "logo.svg"), "w", encoding="utf-8").write(svg_icon("squircle"))
