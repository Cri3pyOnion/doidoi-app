# Reptile Log (爬宠日志) — Design Spec

Date: 2026-12-04. Source: user request + two reference screenshots (概览 home, 过往 timeline) + answers to design questions.

## Purpose
A personal Android app to keep a care log for **one** reptile. All data stays on the phone. No account, no cloud, no internet.

## Decisions (from the user)
| Topic | Decision |
|---|---|
| App name | **doidoi 记录** (same label in both languages) |
| Personalisation | Made for a gecko: default pet name "doidoi", default species 豹纹守宫 / Leopard gecko, gecko illustration |
| Repo / release | https://github.com/Cri3pyOnion/doidoi-app — signed APK attached to a GitHub release |
| Platform | Android only, delivered as a sideloaded APK |
| Stack | Kotlin + Jetpack Compose, Room (SQLite) |
| Pets | Exactly one pet |
| Screens | Overview (概览), Pet profile (宠物), History (过往), Supplies (耗材), Settings (设置): bottom nav with 5 tabs, as in the reference |
| Backup | Manual export/import of a JSON file (user picks the location), plus CSV export of the log |
| Feeder type | Picked from an editable list (defaults: 蟋蟀, 杜比亚, 面包虫, 大麦虫) |
| Supplies stock | Manual only; feeding does **not** deduct stock |
| Extras | One daily reminder notification at a user-set time. No weight tracking, no per-entry photos |
| Language | English + Simplified Chinese, follows the phone language |

## What one log entry records (the user's list)
1. **Date** (and time; defaults to now, editable, multiple entries per day allowed)
2. **Feeding**: feeder type, how many offered (几只), dusted with calcium (钙粉) yes/no, vitamin powder (维他命粉) yes/no
3. **Eaten / left over**: how many eaten; leftover = offered − eaten; eaten = 0 with offered > 0 means "refused" (不吃)
4. **Shed (换皮)**: none / pre-shed (蓝眼期) / complete / stuck (卡皮)
5. **Poop (排便)**: none / normal / abnormal
6. **Temperature °C / humidity %**: optional; hygrometer not bought yet, so both may stay empty forever
7. **Notes (备注)**: quick tags (appetite good, appetite poor, pushed the hide (推躲避屋), active, hiding) plus free text

Every field is optional, but an entry must contain at least one of them.

## Screens (reference look: light grey background, large rounded white cards, soft pastel accent cards, bold headings, floating pill-shaped bottom bar)
- **Overview**: greeting by time of day (早上好/下午好/晚上好), "+" button for a new entry; hero card for today with the pet's name and photo, today's status (fed?, poop?, shed state, latest temp/humidity); a 7-day strip centred on today where tapping a day shows that day; quick-action tiles (喂食 / 排便 / 换皮 / 温湿度) that open the editor; a low-stock supplies card; "最近动态" recent entries.
- **History**: month picker, filter by kind, entries grouped by day under headers like "星期日 9月6日 · 2 项", each card with time, title and summary line; the "⋯" menu edits or deletes.
- **Pet profile**: photo, name, species, sex, hatch date, acquired date; derived stats: days since last feeding, last shed, last poop, 30-day feeding stats, latest temp/humidity.
- **Supplies**: items with quantity, unit, low-stock threshold, +/− buttons.
- **Settings**: feeder type list, reminder on/off + time, export JSON, import JSON, export CSV, about.

## Privacy constraints
No `INTERNET` permission. Android auto-backup to Google Drive is disabled. Export happens only when the user chooses it.
