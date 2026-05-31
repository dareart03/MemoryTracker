import requests
import json
import html

API_URL = "https://lads.wiki/w/api.php"
OUTPUT_FILE = "app/src/main/assets/memories.json"

def get_all_memories():
    all_memories = []
    offset = 0

    while True:
        params = {
            "action": "cargoquery",
            "format": "json",
            "limit": "max",
            "tables": "Memory",
            "fields": "_pageName=page,name=name,featuredCharacter,iconArt,portraitArt,stellactrumType,rarity,slotType,baseHp,baseAtk,baseDef,baseCritRate,baseCritDamage,talent,releaseDate",
            "order_by": "releaseDate DESC, rarity DESC, featuredCharacter, slotType DESC, _pageName ASC",
            "offset": str(offset)
        }
        headers = {"User-Agent": "MemoryTracker/1.0"}

        response = requests.get(API_URL, params=params, headers=headers)
        response.raise_for_status()
        data = response.json()

        items = data.get("cargoquery", [])
        if not items:
            break

        for item in items:
            title = item["title"]
            title["name"] = html.unescape(title["name"])
            title.pop("releaseDate__precision", None)
            all_memories.append(title)

        offset += len(items)
        print(f"Загружено {len(all_memories)} карточек...")

        if len(items) < 500:
            break

    return all_memories

def main():
    print("Загружаю карточки из Cargo API...")
    new_memories = get_all_memories()

    # Загружаем старый JSON, если есть
    old_memories = []
    old_by_page = {}
    existing_names = set()
    try:
        with open(OUTPUT_FILE, "r", encoding="utf-8") as f:
            old_memories = json.load(f)
        old_by_page = {m["page"]: m for m in old_memories}
        existing_names = {m["name"] for m in old_memories}
    except:
        pass

    # Для каждой новой карточки:
    # - если она уже есть в старом JSON и в API пустая дата → берём дату из старого
    # - если она новая → используем данные из API
    for mem in new_memories:
        page = mem["page"]
        if page in old_by_page:
            old_mem = old_by_page[page]
            # Сохраняем старую дату, если в API она пустая
            if not mem.get("releaseDate") and old_mem.get("releaseDate"):
                mem["releaseDate"] = old_mem["releaseDate"]

    # Находим добавленные и удалённые
    new_names = {m["name"] for m in new_memories}
    added = new_names - existing_names
    removed = existing_names - new_names

    if added:
        print(f"\n=== Новые карточки ({len(added)} шт.) ===")
        for name in sorted(added):
            print(f"  + {name}")

    if removed:
        print(f"\n=== Удалённые карточки ({len(removed)} шт.) ===")
        for name in sorted(removed):
            print(f"  - {name}")

    if not added and not removed:
        print("\nИзменений нет.")

    # Сортируем: сначала с датой (новые сверху), потом без даты (по алфавиту)
    with_date = [m for m in new_memories if m.get("releaseDate")]
    without_date = [m for m in new_memories if not m.get("releaseDate")]
    with_date.sort(key=lambda m: m["releaseDate"], reverse=True)
    without_date.sort(key=lambda m: m["name"])

    all_sorted = with_date + without_date

    with open(OUTPUT_FILE, "w", encoding="utf-8") as f:
        json.dump(all_sorted, f, ensure_ascii=False, indent=2)

    print(f"\nГотово! Сохранено {len(all_sorted)} карточек в {OUTPUT_FILE}")
    print(f"  С датой: {len(with_date)}, без даты: {len(without_date)}")

if __name__ == "__main__":
    main()