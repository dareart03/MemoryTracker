import requests
import json
import re
import html
import os

API_URL = "https://lads.wiki/w/api.php"
OUTPUT_FILE = "app/src/main/assets/achievements.json"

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

def parse_achievements(wikitext):
    achievements = []
    category = "Other"
    is_hidden_section = False

    lines = wikitext.split('\n')
    i = 0
    while i < len(lines):
        line = lines[i]

        if line.startswith('===') and line.endswith('==='):
            raw_cat = line.strip('= ').strip()
            category = raw_cat
            is_hidden_section = (raw_cat == "Hidden")
            i += 1
            continue

        if line.startswith('| ') and not line.startswith('|-') and not line.startswith('|}'):
            # Собираем награды
            rewards = []
            j = i + 1
            while j < len(lines):
                next_line = lines[j].strip()
                if next_line.startswith('* '):
                    reward_line = next_line.replace('* ', '').strip()
                    reward_line = html.unescape(reward_line)
                    reward_line = re.sub(r'\{\{IIT\|', '', reward_line)
                    reward_line = re.sub(r'\}\}', '', reward_line)
                    reward_line = re.sub(r'\[\[|\]\]', '', reward_line)
                    reward_line = re.sub(r'<.*?>', '', reward_line)
                    rewards.append(reward_line)
                    j += 1
                elif next_line.startswith('| ') and '||' in next_line:
                    break
                elif next_line.startswith('|-') or next_line.startswith('|}'):
                    break
                elif next_line.startswith('==='):
                    break
                else:
                    j += 1

            if is_hidden_section and '||' in line:
                parts = line.split('||')
                if len(parts) >= 3:
                    hidden_cat = parts[0].replace('| ', '').strip()
                    hidden_title = parts[1].strip()
                    hidden_task = parts[2].strip()
                    hidden_cat = html.unescape(hidden_cat)
                    hidden_title = html.unescape(hidden_title)
                    hidden_task = html.unescape(hidden_task)

                    if hidden_title and hidden_title != "Achievement Name":
                        achievements.append({
                            "id": str(len(achievements) + 1),
                            "title": hidden_title,
                            "description": hidden_task,
                            "category": "Hidden",
                            "hiddenCategory": hidden_cat,
                            "reward": ", ".join(rewards) if rewards else "",
                            "isCompleted": False
                        })
            else:
                parts = line.split('||')
                if len(parts) >= 2:
                    title_raw = parts[0].replace('| ', '').strip()
                    task_raw = parts[1].strip()

                    if 'Achievement Name' in title_raw or 'Memory' in title_raw:
                        i += 1
                        continue

                    title = html.unescape(title_raw)
                    task = html.unescape(task_raw)
                    task = task.replace('<nowiki/>', '').strip()

                    if title and not title.startswith('!'):
                        achievements.append({
                            "id": str(len(achievements) + 1),
                            "title": title,
                            "description": task,
                            "category": category,
                            "reward": ", ".join(rewards) if rewards else "",
                            "isCompleted": False
                        })
        i += 1

    return achievements

def main():
    print("Загружаю достижения с вики...")
    wikitext = get_wikitext("Achievements")
    new_achievements = parse_achievements(wikitext)

    old_achievements = []
    old_map = {}
    if os.path.exists(OUTPUT_FILE):
        with open(OUTPUT_FILE, "r", encoding="utf-8") as f:
            old_achievements = json.load(f)
        old_map = {a["title"]: a.get("isCompleted", False) for a in old_achievements}

    for a in new_achievements:
        if a["title"] in old_map:
            a["isCompleted"] = old_map[a["title"]]

    old_titles = {a["title"] for a in old_achievements}
    new_titles = {a["title"] for a in new_achievements}
    added = new_titles - old_titles
    removed = old_titles - new_titles

    if added or removed or not os.path.exists(OUTPUT_FILE):
        print(f"Изменения найдены: +{len(added)} новых, -{len(removed)} удалено")
        with open(OUTPUT_FILE, "w", encoding="utf-8") as f:
            json.dump(new_achievements, f, ensure_ascii=False, indent=2)
        print(f"Готово! Сохранено {len(new_achievements)} достижений в {OUTPUT_FILE}")
    else:
        print(f"Изменений нет. Всего {len(new_achievements)} достижений.")

if __name__ == "__main__":
    main()