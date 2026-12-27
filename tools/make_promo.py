"""Builds the promotional screenshots and cover image for the GitHub page / ads.

Inputs: clean 1920x1080 screenshots in ../screenshots (01_home.png, 02_channels.png, ...).
Outputs:
  ../screenshots/promo_*.png      1920x1200 — screenshot + caption strip with brand mark
  ../screenshots/promo_00_cover.png  1920x1080 — branded cover with the glowing wordmark
"""
from __future__ import annotations

import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

import generate_brand as brand

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = os.path.join(ROOT, "screenshots")
FONT_BOLD = brand.FONT_BOLD
FONT_TEXT = os.path.join(ROOT, "app", "src", "main", "res", "font", "dm_sans_variable.ttf")

PROMOS = [
    ("promo_01_home.png", "01_home.png", "Живата картина е вградена в интерфейса",
     "Виждаш и чуваш избрания канал, преди да го отвориш на цял екран — сменя се при избор на друг канал"),
    ("promo_02_channels.png", "02_channels.png", "Хиляди канали по категории",
     "4K, HD, спорт, кино, новини… твоята M3U листа, MAG портал или Xtream акаунт"),
    ("promo_03_fullscreen_4k.png", "03_fullscreen_4k.png", "4K канали с картина и звук",
     "Хардуерно декодиране, FFmpeg аудио и автоматичен MPV при нужда"),
    ("promo_04_tv_guide.png", "04_tv_guide.png", "ТВ гид като TiviMate",
     "Всички канали и какво дават по часове — отваря се на канала, който гледаш"),
    ("promo_05_archive.png", "07_archive_player.png", "Архив и връщане назад",
     "Гледай пропуснато предаване от сървъра: прогрес, −10/+10 сек и „На живо“"),
]


def _font(path: str, size: int):
    # The bundled DM Sans variable font has no Cyrillic glyphs for PIL, so every caption/tagline
    # uses Montserrat Bold (which covers Bulgarian) — PIL does not do font fallback.
    return ImageFont.truetype(FONT_BOLD, size)


def make_promo(src: str, dst: str, headline: str, sub: str) -> None:
    W, H, BAR = 1920, 1080, 136
    shot = Image.open(os.path.join(SHOTS, src)).convert("RGB")
    # Home / Channels screenshots are taken on the emulator, whose Android tablet taskbar sits in
    # the bottom 80 px — crop it away so only the app is visible in the promo image.
    if src in ("01_home.png", "02_channels.png") and shot.height == H:
        shot = shot.crop((0, 0, W, H - 94))
    if shot.size != (W, H):
        shot = shot.resize((W, H), Image.LANCZOS)
    canvas = Image.new("RGB", (W, H + BAR), (5, 5, 9))
    canvas.paste(shot, (0, 0))
    d = ImageDraw.Draw(canvas)
    # subtle separator + cyan accent line
    d.rectangle((0, H, W, H + 2), fill=(24, 26, 38))
    d.rounded_rectangle((44, H + 36, 50, H + BAR - 36), radius=3, fill=brand.CYAN)
    mark = brand.make_mark(canvas=78, scale=1.05, glow=False)
    canvas.paste(mark, (64, H + (BAR - 78) // 2), mark)
    f_head = _font(FONT_BOLD, 33)
    f_sub = _font(FONT_BOLD, 20)
    d.text((162, H + 24), headline, font=f_head, fill=(255, 255, 255))
    d.text((162, H + 78), sub, font=f_sub, fill=(176, 186, 204))
    f_word = _font(FONT_BOLD, 23)
    w = d.textlength("tvplayerbg", font=f_word)
    d.text((W - 44 - w, H + 54), "tvplayerbg", font=f_word, fill=(110, 224, 255))
    canvas.save(os.path.join(SHOTS, dst), "PNG")


def make_cover(dst: str) -> None:
    W, H = 1920, 1080
    img = Image.new("RGBA", (W, H), brand.BG)
    aura = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ad = ImageDraw.Draw(aura)
    ad.ellipse((W * 0.55, -H * 0.40, W * 1.05, H * 0.75), fill=(44, 99, 255, 115))
    ad.ellipse((W * 0.68, H * 0.28, W * 1.22, H * 1.12), fill=(139, 61, 255, 100))
    ad.ellipse((-W * 0.14, -H * 0.42, W * 0.42, H * 0.56), fill=(49, 232, 255, 55))
    aura = aura.filter(ImageFilter.GaussianBlur(130))
    img = Image.alpha_composite(img, aura)

    grid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grid)
    for x in range(0, W, 96):
        gd.line([(x, 0), (x, H)], fill=(255, 255, 255, 8), width=1)
    for y in range(0, H, 96):
        gd.line([(0, y), (W, y)], fill=(255, 255, 255, 8), width=1)
    img = Image.alpha_composite(img, grid)

    mark = brand.make_mark(canvas=600, scale=1.15, glow=True)
    img.alpha_composite(mark, (130, (H - 600) // 2))

    f_big = ImageFont.truetype(FONT_BOLD, 172)
    brand.glow_text(img, "tvplayerbg", f_big, (790, 372),
                    fill_top=(255, 255, 255), fill_bottom=(190, 234, 255), glow_color=(50, 210, 255))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((796, 596, 1090, 608), radius=6, fill=(49, 232, 255, 255))
    f_tag = _font(FONT_BOLD, 52)
    d.text((796, 648), "Модерен IPTV плейър за България", font=f_tag, fill=(255, 255, 255))
    f_sub = _font(FONT_BOLD, 31)
    d.text((796, 734), "M3U  •  MAG  •  XTREAM  •  4K  •  ТВ ГИД  •  АРХИВ", font=f_sub, fill=(150, 190, 245))
    f_small = _font(FONT_BOLD, 25)
    d.text((796, 802), "Android TV  •  таблет  •  телефон", font=f_small, fill=(170, 180, 200))
    img.convert("RGB").save(os.path.join(SHOTS, dst), "PNG")


def main() -> None:
    os.makedirs(SHOTS, exist_ok=True)
    make_cover("promo_00_cover.png")
    for dst, src, headline, sub in PROMOS:
        make_promo(src, dst, headline, sub)
    print("Promo images written to", SHOTS)


if __name__ == "__main__":
    main()
