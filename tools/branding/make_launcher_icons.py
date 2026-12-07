"""Generate the Android launcher icons from docs/branding/um-refill-station-logo.png.

Usage (from the repository root):  python tools/branding/make_launcher_icons.py

Writes, keeping the resource names the manifest already uses:
  - mipmap-*/ic_launcher_foreground.png  adaptive-icon foreground (108dp), logo in the safe zone
  - mipmap-*/ic_launcher_monochrome.png  themed-icon silhouette (Android 13+)
  - mipmap-*/ic_launcher.webp, ic_launcher_round.webp  legacy icons (48dp) for Android 7.x
  - drawable-nodpi/m1_app_logo.png  full logo on a white rounded card, for the login screen
    (the card keeps the navy text readable when the app is in dark mode)
The adaptive background is the white drawable/ic_launcher_background.xml.
"""
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "docs" / "branding" / "um-refill-station-logo.png"
RES = ROOT / "app" / "src" / "main" / "res"

DENSITIES = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
WHITE_THRESHOLD = 235  # pixels lighter than this on every channel count as background

# Adaptive icons are 108dp; launchers may mask everything outside a 66dp-diameter circle
# (the safe zone). Keep every logo pixel within this radius of the centre.
ADAPTIVE_DP = 108
SAFE_RADIUS_DP = 34
# Legacy icons are 48dp; leave a small margin around the logo.
LEGACY_DP = 48
LEGACY_RADIUS_DP = 22
# Login logo is shown about 200dp wide; 720px stays sharp up to xxxhdpi.
LOGIN_LOGO_WIDTH_PX = 720


def logo_mask(image: Image.Image) -> Image.Image:
    """Opaque where the logo has colour, transparent where it is (near-)white background."""
    gray = image.convert("L")
    # Darkness ramp: fully opaque below 200, fading to transparent at the threshold.
    return gray.point(lambda v: 255 if v < 200 else max(0, int(255 * (WHITE_THRESHOLD - v) / 35)))


def crop_to_content(image: Image.Image) -> Image.Image:
    box = logo_mask(image).point(lambda a: 255 if a > 0 else 0).getbbox()
    return image.crop(box)


def max_radius(mask: Image.Image) -> float:
    """Distance from the crop centre to the farthest logo pixel, in source pixels."""
    w, h = mask.size
    cx, cy = (w - 1) / 2, (h - 1) / 2
    data = mask.load()
    best = 0.0
    for y in range(0, h, 2):
        for x in range(0, w, 2):
            if data[x, y] > 0:
                best = max(best, ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5)
    return best


def place(logo: Image.Image, canvas_px: int, radius_px: float, logo_radius: float) -> Image.Image:
    """Logo (RGBA) scaled so its farthest pixel sits at radius_px, centred on a transparent canvas."""
    scale = radius_px / logo_radius
    size = (max(1, round(logo.width * scale)), max(1, round(logo.height * scale)))
    scaled = logo.resize(size, Image.LANCZOS)
    canvas = Image.new("RGBA", (canvas_px, canvas_px), (0, 0, 0, 0))
    canvas.alpha_composite(scaled, ((canvas_px - size[0]) // 2, (canvas_px - size[1]) // 2))
    return canvas


def main() -> None:
    source = Image.open(SOURCE).convert("RGB")
    cropped = crop_to_content(source)
    mask = logo_mask(cropped)
    logo = cropped.convert("RGBA")
    logo.putalpha(mask)
    silhouette = Image.new("RGBA", cropped.size, (255, 255, 255, 255))
    silhouette.putalpha(mask)
    logo_radius = max_radius(mask)

    for density, factor in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)

        adaptive_px = round(ADAPTIVE_DP * factor)
        safe_px = SAFE_RADIUS_DP * factor
        place(logo, adaptive_px, safe_px, logo_radius).save(folder / "ic_launcher_foreground.png", optimize=True)
        place(silhouette, adaptive_px, safe_px, logo_radius).save(folder / "ic_launcher_monochrome.png", optimize=True)

        legacy_px = round(LEGACY_DP * factor)
        art = place(logo, legacy_px, LEGACY_RADIUS_DP * factor, logo_radius)
        square = Image.new("RGBA", (legacy_px, legacy_px), (255, 255, 255, 255))
        square.alpha_composite(art)
        square.convert("RGB").save(folder / "ic_launcher.webp", "WEBP", lossless=True)

        # Round legacy icon: white disc with the logo, transparent outside, drawn at 4x for smooth edges.
        big = legacy_px * 4
        disc = Image.new("L", (big, big), 0)
        ImageDraw.Draw(disc).ellipse((0, 0, big - 1, big - 1), fill=255)
        disc = disc.resize((legacy_px, legacy_px), Image.LANCZOS)
        rounded = Image.new("RGBA", (legacy_px, legacy_px), (255, 255, 255, 255))
        rounded.alpha_composite(art)
        rounded.putalpha(ImageChops.multiply(disc, rounded.getchannel("A")))
        rounded.save(folder / "ic_launcher_round.webp", "WEBP", lossless=True)

        print(f"{density}: foreground {adaptive_px}px, legacy {legacy_px}px")

    write_login_logo(cropped)


def write_login_logo(cropped: Image.Image) -> None:
    """Full logo, cropped to its content, on a white card with rounded corners."""
    pad = round(max(cropped.size) * 0.08)
    card_w, card_h = cropped.width + 2 * pad, cropped.height + 2 * pad
    card = Image.new("RGBA", (card_w, card_h), (255, 255, 255, 255))
    card.paste(cropped, (pad, pad))
    corners = Image.new("L", (card_w * 2, card_h * 2), 0)
    ImageDraw.Draw(corners).rounded_rectangle(
        (0, 0, card_w * 2 - 1, card_h * 2 - 1), radius=round(pad * 2 * 1.5), fill=255)
    card.putalpha(corners.resize((card_w, card_h), Image.LANCZOS))
    width = LOGIN_LOGO_WIDTH_PX
    card = card.resize((width, round(card_h * width / card_w)), Image.LANCZOS)
    folder = RES / "drawable-nodpi"
    folder.mkdir(parents=True, exist_ok=True)
    card.save(folder / "m1_app_logo.png", optimize=True)
    print(f"login logo: {card.width}x{card.height}px")


if __name__ == "__main__":
    main()
