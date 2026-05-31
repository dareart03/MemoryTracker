import json
import os
import requests
import time

API_URL = "https://lads.wiki/w/api.php"
ICONS_DIR = "app/src/main/assets/icons"
MEMORIES_FILE = "app/src/main/assets/memories.json"

EXTRA_ICONS = [
    # Стеллактрумы
    "Ruby icon.png", "Amber icon.png", "Emerald icon.png",
    "Sapphire icon.png", "Violet icon.png", "Pearl icon.png",
    # Слоты
    "Solar icon.png", "Lunar icon.png",
    # Редкость
    "3 star.png", "4 star.png", "5 star.png",
    # Кристаллы N
    "Ruby Crystal N icon.png", "Amber Crystal N icon.png", "Emerald Crystal N icon.png",
    "Sapphire Crystal N icon.png", "Violet Crystal N icon.png", "Pearl Crystal N icon.png",
    # Кристаллы R
    "Ruby Crystal R icon.png", "Amber Crystal R icon.png", "Emerald Crystal R icon.png",
    "Sapphire Crystal R icon.png", "Violet Crystal R icon.png", "Pearl Crystal R icon.png",
    # Кристаллы SR
    "Ruby Crystal SR icon.png", "Amber Crystal SR icon.png", "Emerald Crystal SR icon.png",
    "Sapphire Crystal SR icon.png", "Violet Crystal SR icon.png", "Pearl Crystal SR icon.png",
    # Золото и алмазы
    "Gold icon.png",
    "Diamond icon.png",
    "Title icon.png",
]

def get_image_url(filename):
    params = {
        "action": "query",
        "titles": f"File:{filename}",
        "prop": "imageinfo",
        "iiprop": "url",
        "format": "json"
    }
    headers = {"User-Agent": "MemoryTracker/1.0"}

    try:
        response = requests.get(API_URL, params=params, headers=headers, timeout=30)
        data = response.json()
        pages = data.get("query", {}).get("pages", {})
        for page_info in pages.values():
            if "imageinfo" in page_info:
                return page_info["imageinfo"][0]["url"]
    except Exception as e:
        print(f"  API error: {e}")
    return None

def download_file(filename, total, current, subfolder=""):
    safe_name = filename.replace(" ", "_")
    dest_dir = os.path.join(ICONS_DIR, subfolder) if subfolder else ICONS_DIR
    os.makedirs(dest_dir, exist_ok=True)
    filepath = os.path.join(dest_dir, safe_name)

    if os.path.exists(filepath):
        return "skip"

    url = get_image_url(filename)
    if not url:
        return "no_url"

    try:
        response = requests.get(url, headers={"User-Agent": "MemoryTracker/1.0"}, timeout=30)
        if response.status_code == 200:
            with open(filepath, "wb") as img_file:
                img_file.write(response.content)
            return "downloaded"
        else:
            return f"error_{response.status_code}"
    except Exception as e:
        return f"error_{e}"
    finally:
        time.sleep(0.3)

def main():
    os.makedirs(ICONS_DIR, exist_ok=True)

    stats = {"downloaded": 0, "skip": 0, "no_url": 0, "error": 0}
    new_downloads = []

    # 1. Иконки карточек в icons/cards/
    with open(MEMORIES_FILE, "r", encoding="utf-8") as f:
        memories = json.load(f)

    total_memories = len(memories)
    print(f"=== Иконки карточек ({total_memories} шт.) ===")
    for i, mem in enumerate(memories, 1):
        result = download_file(mem["iconArt"], total_memories, i, "cards")
        if result == "downloaded":
            stats["downloaded"] += 1
            new_downloads.append(f"  [icon] {mem['iconArt']}")
        elif result == "skip":
            stats["skip"] += 1
        elif result == "no_url":
            stats["no_url"] += 1
            print(f"[{i}/{total_memories}] Не найден URL: {mem['iconArt']}")
        else:
            stats["error"] += 1
            print(f"[{i}/{total_memories}] Ошибка: {mem['iconArt']} - {result}")

    # 2. Портреты карточек в icons/portraits/
    print(f"\n=== Портреты карточек ({total_memories} шт.) ===")
    for i, mem in enumerate(memories, 1):
        if "portraitArt" in mem and mem["portraitArt"]:
            result = download_file(mem["portraitArt"], total_memories, i, "portraits")
            if result == "downloaded":
                stats["downloaded"] += 1
                new_downloads.append(f"  [portrait] {mem['portraitArt']}")
            elif result == "skip":
                stats["skip"] += 1
            elif result == "no_url":
                stats["no_url"] += 1
                print(f"[{i}/{total_memories}] Не найден URL портрета: {mem['portraitArt']}")
            else:
                stats["error"] += 1
                print(f"[{i}/{total_memories}] Ошибка портрета: {mem['portraitArt']} - {result}")
        else:
            stats["skip"] += 1

    # 3. Дополнительные иконки в icons/
    total_extra = len(EXTRA_ICONS)
    print(f"\n=== Дополнительные иконки ({total_extra} шт.) ===")
    for i, filename in enumerate(EXTRA_ICONS, 1):
        result = download_file(filename, total_extra, i)
        if result == "downloaded":
            stats["downloaded"] += 1
            new_downloads.append(f"  [extra] {filename}")
        elif result == "skip":
            stats["skip"] += 1
        elif result == "no_url":
            stats["no_url"] += 1
            print(f"[{i}/{total_extra}] Не найден URL: {filename}")
        else:
            stats["error"] += 1
            print(f"[{i}/{total_extra}] Ошибка: {filename} - {result}")

    print(f"\n=== Итого ===")
    print(f"  Скачано: {stats['downloaded']}")
    print(f"  Пропущено (уже есть): {stats['skip']}")
    print(f"  URL не найден: {stats['no_url']}")
    print(f"  Ошибок: {stats['error']}")

    if new_downloads:
        print(f"\n=== Новые скачанные файлы ({len(new_downloads)} шт.) ===")
        for item in new_downloads:
            print(item)

    print(f"\nГотово! Все иконки в {ICONS_DIR}")

if __name__ == "__main__":
    main()