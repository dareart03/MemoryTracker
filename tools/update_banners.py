import requests
import json
import re

API_URL = "https://lads.wiki/w/api.php"
ARCHIVES = [
    "Wish/Archive/2024",
    "Wish/Archive/2025",
    "Wish/Archive/2026",
]
OUTPUT_FILE = "app/src/main/assets/banners.json"

def get_wikitext(page):
    params = {
        "action": "parse",
        "page": page,
        "prop": "wikitext",
        "format": "json"
    }
    headers = {"User-Agent": "MemoryTracker/1.0"}
    response = requests.get(API_URL, params=params, headers=headers)
    response.raise_for_status()
    return response.json()["parse"]["wikitext"]["*"]

def parse_banners(wikitext):
    banners = []
    pattern = r'\{\{Wishing Pool\n(.*?)\}\}'
    matches = re.findall(pattern, wikitext, re.DOTALL)

    for match in matches:
        banner = {}
        fields = ["name", "poolType", "startDate", "endDate", "featuredMemories"]

        for field in fields:
            field_pattern = rf'\|{field}\s*=\s*(.+)'
            field_match = re.search(field_pattern, match)
            if field_match:
                value = field_match.group(1).strip()

                if value.startswith("|") or value.startswith("<"):
                    continue

                if field == "featuredMemories":
                    value = [m.strip() for m in value.split(";;") if m.strip()]
                banner[field] = value

        name = banner.get("name", "")
        if name and not name.startswith("|") and not name.startswith("<"):
            banners.append(banner)

    return banners

def main():
    all_banners = []
    existing_names = set()

    # Загружаем существующие баннеры
    try:
        with open(OUTPUT_FILE, "r", encoding="utf-8") as f:
            old_data = json.load(f)
            existing_names = {b["name"] for b in old_data}
    except:
        pass

    for archive in ARCHIVES:
        try:
            print(f"Загружаю {archive}...")
            wikitext = get_wikitext(archive)
            banners = parse_banners(wikitext)
            print(f"  Найдено баннеров: {len(banners)}")
            all_banners.extend(banners)
        except Exception as e:
            print(f"  Ошибка: {e}")

    all_banners.sort(key=lambda b: b.get("startDate", ""), reverse=True)

    # Находим новые и удалённые
    new_names = {b["name"] for b in all_banners}
    added = new_names - existing_names
    removed = existing_names - new_names

    if added:
        print(f"\n=== Новые баннеры ({len(added)} шт.) ===")
        for name in sorted(added):
            print(f"  + {name}")

    if removed:
        print(f"\n=== Удалённые баннеры ({len(removed)} шт.) ===")
        for name in sorted(removed):
            print(f"  - {name}")

    if not added and not removed:
        print("\nИзменений нет.")

    with open(OUTPUT_FILE, "w", encoding="utf-8") as f:
        json.dump(all_banners, f, ensure_ascii=False, indent=2)

    print(f"\nГотово! Сохранено {len(all_banners)} баннеров в {OUTPUT_FILE}")

if __name__ == "__main__":
    main()