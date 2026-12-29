"""Builds the promotional screenshots and cover images for the GitHub page / ads.

Inputs: clean 1920x1080 screenshots in ../screenshots (Bulgarian) and ../screenshots/en (English).
Outputs:
  ../screenshots/promo_*.png              1920x1200 — screenshot + Bulgarian caption strip with brand mark
  ../screenshots/promo_00_cover.png       1920x1080 — Bulgarian branded cover with the glowing wordmark
  ../screenshots/en/promo_*.png           1920x1200 — English caption cards
  ../screenshots/en/promo_00_cover.png    1920x1080 — English branded cover
"""
from __future__ import annotations

import os

from PIL import Image, ImageDraw, ImageFilter, ImageFont

import generate_brand as brand

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SHOTS = os.path.join(ROOT, "screenshots")
SHOTS_EN = os.path.join(SHOTS, "en")
FONT_BOLD = brand.FONT_BOLD
FONT_TEXT = os.path.join(ROOT, "app", "src", "main", "res", "font", "dm_sans_variable.ttf")

PROMOS = [
    ("promo_01_home.png", "01_home.png", "Живата картина е вградена в интерфейса",
     "Виждаш и чуваш избрания канал, преди да го отвориш на цял екран — сменя се при избор на друг канал"),
    ("promo_02_channels.png", "02_channels.png", "Хиляди канали по категории",
     "4K, HD, спорт, кино, новини… твоята M3U листа, MAG портал или Xtream акаунт"),
    ("promo_03_fullscreen_4k.png", "03_fullscreen_4k.png", "4K канали с картина и звук",
     "Хардуерно декодиране, FFmpeg аудио и автоматичен MPV при нужда"),
    ("promo_04_tv_guide.png", "04_tv_guide.png", "Многоканален ТВ гид",
     "Всички канали и какво дават по часове — отваря се на канала, който гледаш"),
    ("promo_05_archive.png", "07_archive_player.png", "Архив и връщане назад",
     "Гледай пропуснато предаване от сървъра: прогрес, −10/+10 сек и „На живо“"),
]

# English promo cards for the international audience (screenshots/en/*.png).
EN_PROMOS = [
    ("promo_01_home.png", "01_home.png", "Live picture built into the interface",
     "See and hear the selected channel before going fullscreen — it switches as you browse"),
    ("promo_02_channels.png", "02_channels.png", "Thousands of channels by category",
     "4K, HD, sport, movies, news… your M3U playlist, MAG portal or Xtream account"),
    ("promo_03_fullscreen_4k.png", "03_fullscreen_4k.png", "4K channels with picture and sound",
     "Hardware decoding, FFmpeg audio and automatic MPV fallback when needed"),
    ("promo_04_tv_guide.png", "04_tv_guide.png", "Multi-channel TV guide",
     "Every channel and what's on by the hour — opens on the channel you're watching"),
    ("promo_05_archive.png", "07_archive_player.png", "Catch-up archive & DVR",
     "Watch a missed programme from the server: progress, −10/+10 s and Live — or record live TV"),
    ("promo_06_language.png", "08_language.png", "Bulgarian & English interface",
     "Switch language instantly in Settings → Interface — no restart needed"),
]


def _font(path: str, size: int):
    # The bundled DM Sans variable font has no Cyrillic glyphs for PIL, so every caption/tagline
    # uses Montserrat Bold (which covers Bulgarian and English) — PIL does not do font fallback.
    return ImageFont.truetype(FONT_BOLD, size)


def make_promo(src: str, dst: str, headline: str, sub: str, shots_dir: str = SHOTS, crop_taskbar: bool = True) -> None:
    W, H, BAR = 1920, 1080, 136
    shot = Image.open(os.path.join(shots_dir, src)).convert("RGB")
    # Home / Channels screenshots are taken on the emulator, whose Android TV taskbar sits in
    # the bottom 80-94 px — crop it away so only the app is visible in the promo image.
    if crop_taskbar and src in ("01_home.png", "02_channels.png") and shot.height == H:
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
    canvas.save(os.path.join(shots_dir, dst), "PNG")


def make_cover(dst: str, tagline: str, features: str, devices: str, shots_dir: str = SHOTS) -> None:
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
    d.text((796, 648), tagline, font=f_tag, fill=(255, 255, 255))
    f_sub = _font(FONT_BOLD, 31)
    d.text((796, 734), features, font=f_sub, fill=(150, 190, 245))
    f_small = _font(FONT_BOLD, 25)
    d.text((796, 802), devices, font=f_small, fill=(170, 180, 200))
    img.convert("RGB").save(os.path.join(shots_dir, dst), "PNG")


def main() -> None:
    os.makedirs(SHOTS, exist_ok=True)
    make_cover("promo_00_cover.png", "Модерен IPTV плейър за България",
               "M3U  •  MAG  •  XTREAM  •  4K  •  ТВ ГИД  •  АРХИВ",
               "Android TV  •  таблет  •  телефон")
    for dst, src, headline, sub in PROMOS:
        make_promo(src, dst, headline, sub)

    # English promo set (optional: only when the English clean screenshots exist).
    if os.path.isdir(SHOTS_EN) and os.path.exists(os.path.join(SHOTS_EN, "01_home.png")):
        make_cover("promo_00_cover.png", "Modern IPTV player for every screen",
                   "M3U  •  MAG  •  XTREAM  •  4K  •  TV GUIDE  •  CATCH-UP  •  DVR",
                   "Android TV  •  Fire TV Stick  •  tablet  •  phone", shots_dir=SHOTS_EN)
        for dst, src, headline, sub in EN_PROMOS:
            if not os.path.exists(os.path.join(SHOTS_EN, src)):
                print("skip (missing)", src)
                continue
            # English home/channels screenshots are captured without the emulator taskbar (clean 16:9),
            # so no crop is needed for them.
            make_promo(src, dst, headline, sub, shots_dir=SHOTS_EN, crop_taskbar=False)
        print("English promo images written to", SHOTS_EN)
    print("Promo images written to", SHOTS)


if __name__ == "__main__":
    main()
