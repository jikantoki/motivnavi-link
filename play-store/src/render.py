"""Play ストア用の画像を作り直す: python3 play-store/src/render.py
必要なもの: pip install playwright pillow ／ Google Chrome（または playwright install chromium）"""
import asyncio
from pathlib import Path
from playwright.async_api import async_playwright
from PIL import Image

SRC = Path(__file__).resolve().parent
OUT = SRC.parent
SHOTS = [("main", "01-main"), ("shade", "02-background"), ("setup", "03-setup"),
         ("chooser", "04-choose-tablet"), ("apps", "05-radar"), ("lower", "06-privacy")]


async def main():
    (OUT / "screenshots" / "raw").mkdir(parents=True, exist_ok=True)
    async with async_playwright() as p:
        b = await p.chromium.launch()
        icon = await b.new_page(viewport={"width": 512, "height": 512})
        await icon.goto((SRC / "icon.svg").as_uri())
        await icon.screenshot(path=OUT / "icon-512.png")
        fg = await b.new_page(viewport={"width": 1024, "height": 500})
        await fg.goto((SRC / "feature.html").as_uri())
        await fg.wait_for_timeout(400)
        await fg.screenshot(path=OUT / "feature-graphic.png")
        pg = await b.new_page(viewport={"width": 360, "height": 640}, device_scale_factor=3)
        for s, name in SHOTS:
            for promo, path in ((1, OUT / "screenshots" / f"{name}.png"), (0, OUT / "screenshots" / "raw" / f"{name}.png")):
                await pg.goto((SRC / "screens.html").as_uri() + f"?s={s}&promo={promo}")
                await pg.wait_for_timeout(300)
                await pg.screenshot(path=path)
        await b.close()
    # アイコンは 32 ビット PNG、フィーチャー グラフィックは透過なし
    Image.open(OUT / "icon-512.png").convert("RGBA").save(OUT / "icon-512.png")
    Image.open(OUT / "feature-graphic.png").convert("RGB").save(OUT / "feature-graphic.png")


asyncio.run(main())
