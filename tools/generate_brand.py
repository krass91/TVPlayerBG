"""Generates the TVPlayerBG brand mark, launcher icons and TV banner.

The mark is drawn from scratch: a luminous gradient diamond with a play cut-out,
inspired by modern streaming TV launchers. Text uses Montserrat Bold (OFL).
"""
from __future__ import annotations

import math
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
FONT_BOLD = os.path.join(RES, "font", "montserrat_bold.ttf")

BG = (5, 5, 8, 255)
CYAN = (49, 232, 255)
BLUE = (44, 99, 255)
VIOLET = (139, 61, 255)
PINK = (255, 79, 207)


def lerp(a, b, t):
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(len(a)))


def gradient(size, stops, horizontal=False):
    """Multi-stop linear gradient image."""
    w, h = size
    img = Image.new("RGB", (w, h))
    px = img.load()
    n = len(stops) - 1
    for y in range(h):
        for x in range(w):
            t = (x / max(1, w - 1)) if horizontal else ((x + y) / max(1, w + h - 2))
            seg = min(n - 1, int(t * n))
            local = t * n - seg
            px[x, y] = lerp(stops[seg], stops[seg + 1], local)
    return img


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    d = ImageDraw.Draw(mask)
    d.rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255)
    return mask


def make_mark(canvas=1024, scale=1.0, glow=True, with_bg=False):
    S = canvas * 2  # supersample
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    if with_bg:
        img = Image.new("RGBA", (S, S), BG)

    # Square that will become the diamond.
    side = int(S * 0.43 * scale)
    radius = int(side * 0.20)
    grad = gradient((side, side), [CYAN, (54, 150, 255), BLUE, VIOLET, PINK]).convert("RGBA")
    grad.putalpha(rounded_mask((side, side), radius))
    diamond = grad.rotate(45, resample=Image.BICUBIC, expand=True)

    # Luminous highlight on the upper-left face.
    highlight = Image.new("RGBA", diamond.size, (0, 0, 0, 0))
    hd = ImageDraw.Draw(highlight)
    hd.ellipse((-diamond.size[0] * 0.15, -diamond.size[1] * 0.18,
                diamond.size[0] * 0.72, diamond.size[1] * 0.60), fill=(255, 255, 255, 72))
    highlight = highlight.filter(ImageFilter.GaussianBlur(S * 0.045))
    hl_alpha = Image.composite(highlight.getchannel("A"), Image.new("L", diamond.size, 0), diamond.getchannel("A"))
    highlight.putalpha(hl_alpha.point(lambda v: int(v * 0.8)))
    diamond = Image.alpha_composite(diamond, highlight)

    # Cut out a soft-cornered play triangle in deep space black.
    dm = Image.new("L", diamond.size, 0)
    dd = ImageDraw.Draw(dm)
    cx, cy = diamond.size[0] / 2, diamond.size[1] / 2
    tri = [(cx - side * 0.14, cy - side * 0.25), (cx - side * 0.14, cy + side * 0.25),
           (cx + side * 0.27, cy + side * 0.005)]
    dd.polygon(tri, fill=255)
    dm = dm.filter(ImageFilter.GaussianBlur(S * 0.006))
    # keep the triangle black but not too sharp
    dark = Image.new("RGBA", diamond.size, (5, 5, 12, 255))
    dm2 = dm.point(lambda v: int(min(255, v * 1.35)))
    diamond = Image.composite(dark, diamond, dm2)

    # Small inner glint near the cut-out edge.
    glint = Image.new("RGBA", diamond.size, (0, 0, 0, 0))
    gd = ImageDraw.Draw(glint)
    gd.line([(cx - side * 0.13, cy - side * 0.20), (cx - side * 0.13, cy + side * 0.20)],
            fill=(255, 255, 255, 130), width=max(2, int(S * 0.004)))
    glint = glint.filter(ImageFilter.GaussianBlur(S * 0.008))
    glint.putalpha(Image.composite(glint.getchannel("A"), Image.new("L", diamond.size, 0), dm2.point(lambda v: 255 - v)))
    diamond = Image.alpha_composite(diamond, glint)

    layer = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    px = (S - diamond.size[0]) // 2
    py = (S - diamond.size[1]) // 2
    layer.alpha_composite(diamond, (px, py))

    if glow:
        # Two coloured halos, cyan upper-left and violet/pink lower-right.
        alpha = layer.getchannel("A").filter(ImageFilter.GaussianBlur(S * 0.055))
        halo = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        cyan_layer = Image.new("RGBA", (S, S), CYAN + (0,))
        cyan_layer.putalpha(alpha.point(lambda v: int(v * 0.55)))
        halo = Image.alpha_composite(halo, cyan_layer)
        pink_layer = Image.new("RGBA", (S, S), VIOLET + (0,))
        pink_layer.putalpha(alpha.point(lambda v: int(v * 0.45)))
        halo = Image.alpha_composite(halo, pink_layer)
        base = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        if with_bg:
            base = Image.new("RGBA", (S, S), BG)
        base = Image.alpha_composite(base, halo)
        img = Image.alpha_composite(base, layer)
    else:
        img = layer

    return img.resize((canvas, canvas), Image.LANCZOS)


def glow_text(draw_img, text, font, xy, fill_top=(255, 255, 255), fill_bottom=(175, 235, 255),
              glow_color=(60, 210, 255), anchor="la"):
    """Draws text with layered neon glow. Returns width."""
    tmp = Image.new("L", draw_img.size, 0)
    td = ImageDraw.Draw(tmp)
    td.text(xy, text, font=font, fill=255, anchor=anchor)
    bbox = td.textbbox(xy, text, font=font, anchor=anchor)
    width = bbox[2] - bbox[0]
    # outer glow layers
    for radius, strength, col in ((46, 0.85, glow_color), (22, 0.9, (120, 100, 255)), (8, 0.8, (255, 255, 255))):
        blur = tmp.filter(ImageFilter.GaussianBlur(radius))
        layer = Image.new("RGBA", draw_img.size, col + (0,))
        layer.putalpha(blur.point(lambda v, s=strength: int(v * s)))
        draw_img.alpha_composite(layer)
    # gradient face clipped by text mask
    grad = gradient(draw_img.size, [fill_top, fill_bottom]).convert("RGBA")
    grad.putalpha(tmp)
    draw_img.alpha_composite(grad)
    return width


def make_banner(path, w=1280, h=720):
    img = Image.new("RGBA", (w, h), BG)
    # soft background auras
    aura = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ad = ImageDraw.Draw(aura)
    ad.ellipse((w * 0.58, -h * 0.35, w * 1.05, h * 0.72), fill=(44, 99, 255, 95))
    ad.ellipse((w * 0.74, h * 0.28, w * 1.18, h * 1.05), fill=(139, 61, 255, 85))
    ad.ellipse((-w * 0.12, -h * 0.4, w * 0.38, h * 0.5), fill=(49, 232, 255, 45))
    aura = aura.filter(ImageFilter.GaussianBlur(110))
    img = Image.alpha_composite(img, aura)
    # faint grid
    grid = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    for x in range(0, w, 64):
        gd.line([(x, 0), (x, h)], fill=(255, 255, 255, 8), width=1)
    for y in range(0, h, 64):
        gd.line([(0, y), (w, y)], fill=(255, 255, 255, 8), width=1)
    img = Image.alpha_composite(img, grid)

    # mark on the left
    mark = make_mark(canvas=420, scale=1.15, glow=True)
    img.alpha_composite(mark, (86, (h - 420) // 2 - 10))

    # wordmark
    font_big = ImageFont.truetype(FONT_BOLD, 116)
    # luminous wordmark with layered glow
    glow_text(img, "tvplayerbg", font_big, (548, 300), fill_top=(255, 255, 255), fill_bottom=(190, 234, 255),
              glow_color=(50, 210, 255))
    # accent underline and tag line
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((552, 456, 742, 464), radius=4, fill=(49, 232, 255, 255))
    font_small = ImageFont.truetype(FONT_BOLD, 35)
    glow_text(img, "IPTV  •  M3U  •  MAG  •  XTREAM", font_small, (552, 502),
              fill_top=(205, 230, 255), fill_bottom=(120, 175, 235), glow_color=(80, 130, 255))
    # vignette bottom
    img = img.convert("RGB")
    img.save(path, "PNG")


def make_square_icon(path, size, round_icon=False):
    S = size * 4
    img = Image.new("RGBA", (S, S), BG) if not round_icon else Image.new("RGBA", (S, S), (0, 0, 0, 0))
    # subtle radial backdrop
    aura = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ad = ImageDraw.Draw(aura)
    ad.ellipse((S * 0.05, -S * 0.1, S * 0.95, S * 0.9), fill=(44, 99, 255, 90))
    ad.ellipse((S * 0.35, S * 0.35, S * 1.1, S * 1.1), fill=(139, 61, 255, 75))
    aura = aura.filter(ImageFilter.GaussianBlur(S * 0.12))
    if round_icon:
        mask = Image.new("L", (S, S), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, S - 1, S - 1), fill=255)
        base = Image.new("RGBA", (S, S), BG)
        base = Image.alpha_composite(base, aura)
        base.putalpha(mask)
        img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        img.alpha_composite(base)
    else:
        img = Image.alpha_composite(img, aura)
    mark = make_mark(canvas=int(S * 0.82), scale=1.0, glow=True)
    img.alpha_composite(mark, ((S - mark.size[0]) // 2, (S - mark.size[1]) // 2))
    img = img.resize((size, size), Image.LANCZOS)
    img.save(path, "PNG")


def main():
    # Adaptive foreground (safe-zone friendly, transparent) + in-app mark.
    os.makedirs(os.path.join(RES, "drawable-nodpi"), exist_ok=True)
    make_mark(canvas=1024, scale=0.92, glow=True).save(os.path.join(RES, "drawable-nodpi", "brand_mark.png"))
    fg = make_mark(canvas=432, scale=0.62, glow=True)
    fg.save(os.path.join(RES, "drawable-nodpi", "ic_launcher_foreground.png"))
    # Legacy launcher icons.
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for d, s in densities.items():
        folder = os.path.join(RES, "mipmap-" + d)
        os.makedirs(folder, exist_ok=True)
        make_square_icon(os.path.join(folder, "ic_launcher.png"), s)
        make_square_icon(os.path.join(folder, "ic_launcher_round.png"), s, round_icon=True)
        # banner: 320x180 dp -> xhdpi 640x360, xxxhdpi 1280x720, etc.
        bw, bh = {"mdpi": (320, 180), "hdpi": (480, 270), "xhdpi": (640, 360), "xxhdpi": (960, 540), "xxxhdpi": (1280, 720)}[d]
        banner_folder = os.path.join(RES, "mipmap-" + d)
        make_banner(os.path.join(banner_folder, "tv_banner.png"), bw, bh)
    # High-res wordmark used on the in-app splash (static fallback / share artwork).
    make_banner(os.path.join(ROOT, "dist", "tvplayerbg_banner.png"), 1280, 720)
    print("brand assets generated")


if __name__ == "__main__":
    main()
