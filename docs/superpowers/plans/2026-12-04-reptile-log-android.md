# Reptile Log (爬宠日志) Android App Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A single-pet reptile care log for Android, installed as a signed APK, that records feeding, eating, shed, poop, temperature/humidity and notes, and keeps all data on the phone.

**Architecture:** One Gradle module `app`. Room database for all records. Pure-Kotlin domain functions for summaries and validation, unit-tested on the JVM. Compose screens backed by one ViewModel per screen, wired through a hand-written `AppContainer` (no DI library). Backup is JSON/CSV written through the Storage Access Framework, so no storage permission is needed.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, Navigation Compose, Room (KSP), DataStore Preferences, kotlinx.serialization JSON, AlarmManager notifications. Tests: JUnit 4, Robolectric, Room in-memory DB, Compose UI test (run under Robolectric), kotlinx-coroutines-test.

**Spec:** `docs/superpowers/specs/2026-12-04-reptile-log-design.md`

## Global Constraints

- Package / applicationId: `com.doidoi.reptilelog`. App label: `doidoi 记录` (both languages). Default pet: name `doidoi`, species 豹纹守宫 / Leopard gecko.
- `minSdk = 26` (Android 8.0, for `java.time`). `compileSdk`/`targetSdk` = 35.
- No Android Studio: project files are hand-written, built with the Gradle wrapper (Gradle 8.11.1, AGP 8.7.3, Kotlin 2.1.0, KSP 2.1.0-1.0.29, Compose BOM 2024.12.01, Room 2.6.1) on Temurin JDK 17 + command-line SDK.
- **No `INTERNET` permission.** The merged manifest must not contain it (checked in Task 1 and Task 13).
- `android:allowBackup="false"` and a `dataExtractionRules` XML excluding everything from both cloud backup and device transfer.
- Exactly one pet (row `id = 1` in table `pet`).
- Every user-visible string lives in `res/values/strings.xml` (English, default) and `res/values-zh/strings.xml` (Simplified Chinese). No hard-coded UI text.
- Room `exportSchema = true`, schemas in `app/schemas/`. Never use `fallbackToDestructiveMigration`. Any schema change after v1 ships needs a `Migration` plus a migration test.
- Timestamps are stored as epoch millis (`Long`). Dates are computed in `ZoneId.systemDefault()` at read time, never stored as strings.
- Temperature range is −10..60 °C. Humidity range is 0..100 %.
- `keystore.jks` and `keystore.properties` are never committed (`.gitignore`).
- Shell is Windows PowerShell. Gradle commands use `.\gradlew.bat`.

## Review Focus

1. **Eaten > offered, or eaten entered with offered empty.** The editor must refuse to save and show an inline error. Covered by tests in Task 4.
2. **A corrupt, truncated or newer-version backup file being imported.** Import must fail with a message and leave the current data untouched. Covered by tests in Task 11.
3. **Entries near midnight, and entries back-dated with the date picker.** They must land under the right day in History and on the Overview strip, computed in local time. Covered by tests in Task 3.
4. **Notes containing commas, quotes, newlines or Chinese text, exported to CSV and opened in Excel.** Columns must stay intact and Chinese must not be garbled (UTF-8 BOM + RFC 4180 quoting). Covered by tests in Task 11.
5. **Temperature typed as `27,5` (comma decimal, common on some keyboards) or with spaces.** Must parse as 27.5. Covered by tests in Task 4.

---

## File Structure

```
app/src/main/java/com/doidoi/reptilelog/
  ReptileLogApp.kt              Application; owns AppContainer
  AppContainer.kt               builds DB, repositories, scheduler
  MainActivity.kt               setContent { ReptileLogRoot() }
  data/db/Enums.kt              ShedStatus, PoopStatus, NoteTag, Sex
  data/db/Entities.kt           LogEntry, FeederType, SupplyItem, Pet
  data/db/Converters.kt         Set<NoteTag> <-> String
  data/db/Daos.kt               LogEntryDao, FeederTypeDao, SupplyDao, PetDao
  data/db/ReptileDatabase.kt    @Database v1 + build()
  data/Repository.kt            ReptileRepository (thin facade over DAOs + seeding)
  data/SettingsRepository.kt    DataStore: reminder enabled/time
  domain/Summaries.kt           day bounds, grouping, DaySummary, stats, EntryKind
  domain/EntryForm.kt           form state + validate()
  domain/Greeting.kt            greetingFor(), weekStrip()
  backup/BackupModels.kt        @Serializable BackupFile + DTOs
  backup/BackupCodec.kt         encode/decode JSON
  backup/BackupRepository.kt    export/import via streams, transactional
  backup/CsvExporter.kt         log -> CSV
  reminder/ReminderScheduler.kt AlarmManager scheduling + nextTrigger()
  reminder/ReminderReceiver.kt  shows notification, reschedules
  reminder/BootReceiver.kt      reschedules after reboot
  ui/theme/{Color,Theme,Type}.kt
  ui/ReptileLogRoot.kt          NavHost + floating bottom bar
  ui/components/*.kt            RoundedCard, SectionHeader, Stepper, EntryCard
  ui/entry/EntryEditorScreen.kt + EntryEditorViewModel.kt
  ui/overview/OverviewScreen.kt + OverviewViewModel.kt
  ui/history/HistoryScreen.kt   + HistoryViewModel.kt
  ui/pet/PetScreen.kt           + PetViewModel.kt
  ui/supplies/SuppliesScreen.kt + SuppliesViewModel.kt
  ui/settings/SettingsScreen.kt + SettingsViewModel.kt
app/src/test/java/com/doidoi/reptilelog/...   mirrors the above
```

---

### Task 1: Toolchain and project skeleton

**Files:**
- Create: whole project via Android Studio wizard in `C:\Users\HP\Downloads\doidoi`
- Modify: `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/values-zh/strings.xml`, `.gitignore`
- Test: `app/src/test/java/com/doidoi/reptilelog/SmokeTest.kt`

**Interfaces:**
- Produces: a building project with every dependency later tasks use.

- [ ] **Step 1: Install tools (one-time, done by the user).** Install Android Studio (stable) from developer.android.com. It bundles a JDK 17+ and the SDK manager. In the first-run wizard choose "Standard" so the Android SDK, platform-tools and an emulator image are installed. Install Git for Windows if `git --version` fails.
- [ ] **Step 2: Create the project.** New Project → *Empty Activity* (Compose). Name `Reptile Log`, package `com.doidoi.reptilelog`, save location `C:\Users\HP\Downloads\doidoi`, language Kotlin, minimum SDK API 26, build config language Kotlin DSL. Keep the existing `docs/` folder.
- [ ] **Step 3: Add dependencies** to `libs.versions.toml` + `app/build.gradle.kts`: `androidx.room:room-runtime`, `room-ktx`, `room-compiler` (via `ksp`), `androidx.navigation:navigation-compose`, `androidx.lifecycle:lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`, `androidx.datastore:datastore-preferences`, `org.jetbrains.kotlinx:kotlinx-serialization-json`, `androidx.compose.material:material-icons-extended`. Plugins: `com.google.devtools.ksp` (version matching Kotlin), `org.jetbrains.kotlin.plugin.serialization`. Test: `junit:junit`, `org.robolectric:robolectric`, `androidx.test:core-ktx`, `androidx.room:room-testing`, `org.jetbrains.kotlinx:kotlinx-coroutines-test`, `androidx.compose.ui:ui-test-junit4` (as `testImplementation`), `androidx.compose.ui:ui-test-manifest` (as `debugImplementation`).
  In `android {}`: `testOptions { unitTests.isIncludeAndroidResources = true }`; `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
- [ ] **Step 4: Manifest privacy.** On `<application>`: `android:allowBackup="false"`, `android:fullBackupContent="false"`, `android:dataExtractionRules="@xml/data_extraction_rules"`, `android:name=".ReptileLogApp"` (class arrives in Task 2; create an empty `class ReptileLogApp : Application()` now). `data_extraction_rules.xml`: `<cloud-backup><exclude domain="root" path="."/><exclude domain="database" path="."/><exclude domain="sharedpref" path="."/><exclude domain="file" path="."/></cloud-backup>` and the same under `<device-transfer>`. Add no `<uses-permission android:name="android.permission.INTERNET"/>`.
- [ ] **Step 5: Strings.** `values/strings.xml` `app_name` = `Reptile Log`; `values-zh/strings.xml` `app_name` = `爬宠日志`.
- [ ] **Step 6: Write the smoke test**

```kotlin
@RunWith(RobolectricTestRunner::class)
class SmokeTest {
    @Test fun appNameResolves() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Reptile Log", ctx.getString(R.string.app_name))
    }
}
```

- [ ] **Step 7: Run and verify**

Run: `.\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleDebug`
Expected: `BUILD SUCCESSFUL` twice. Then open `app/build/intermediates/merged_manifests/debug/.../AndroidManifest.xml` (or Android Studio → Merged Manifest tab) and confirm no `INTERNET` permission.

- [ ] **Step 8: Commit**

```powershell
git init; git add -A; git commit -m "chore: scaffold Compose project with Room, DataStore, serialization"
```
`.gitignore` must include `/keystore.jks`, `/keystore.properties`, `local.properties`, `/build`, `/app/build`, `.gradle/`, `.idea/`.

---

### Task 2: Database layer

**Files:**
- Create: `data/db/Enums.kt`, `data/db/Entities.kt`, `data/db/Converters.kt`, `data/db/Daos.kt`, `data/db/ReptileDatabase.kt`, `data/Repository.kt`, `AppContainer.kt`, `ReptileLogApp.kt` (fill in)
- Test: `data/db/DaoTest.kt`, `data/RepositoryTest.kt`

**Interfaces:**
- Produces:
  ```kotlin
  enum class ShedStatus { NONE, PRE_SHED, COMPLETE, STUCK }
  enum class PoopStatus { NONE, NORMAL, ABNORMAL }
  enum class NoteTag { APPETITE_GOOD, APPETITE_POOR, PUSHED_HIDE, ACTIVE, HIDING }
  enum class Sex { UNKNOWN, MALE, FEMALE }

  @Serializable @Entity(tableName = "log_entry", indices = [Index("timestamp")])
  data class LogEntry(
      @PrimaryKey(autoGenerate = true) val id: Long = 0,
      val timestamp: Long,
      val feederTypeId: Long? = null,
      val offeredCount: Int? = null,
      val eatenCount: Int? = null,
      val calcium: Boolean = false,
      val vitamin: Boolean = false,
      val shed: ShedStatus = ShedStatus.NONE,
      val poop: PoopStatus = PoopStatus.NONE,
      val temperatureC: Double? = null,
      val humidityPct: Int? = null,
      val tags: Set<NoteTag> = emptySet(),
      val note: String = "",
  )
  @Serializable @Entity("feeder_type") data class FeederType(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val archived: Boolean = false)
  @Serializable @Entity("supply_item") data class SupplyItem(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val quantity: Int, val unit: String, val lowThreshold: Int? = null, val note: String = "", val updatedAt: Long)
  @Serializable @Entity("pet") data class Pet(@PrimaryKey val id: Long = 1, val name: String = "", val species: String = "", val sex: Sex = Sex.UNKNOWN, val hatchEpochDay: Long? = null, val acquiredEpochDay: Long? = null, val photoPath: String? = null, val note: String = "")

  interface LogEntryDao {
      @Upsert suspend fun upsert(e: LogEntry): Long
      @Delete suspend fun delete(e: LogEntry)
      @Query suspend fun byId(id: Long): LogEntry?
      @Query fun observeBetween(startMillis: Long, endMillisExclusive: Long): Flow<List<LogEntry>>  // ORDER BY timestamp DESC
      @Query fun observeRecent(limit: Int): Flow<List<LogEntry>>                                     // ORDER BY timestamp DESC
      @Query fun observeAll(): Flow<List<LogEntry>>
      @Query suspend fun getAll(): List<LogEntry>
      @Insert suspend fun insertAll(list: List<LogEntry>)
      @Query("DELETE FROM log_entry") suspend fun deleteAll()
  }
  interface FeederTypeDao { observeActive(): Flow<List<FeederType>>; getAll(); upsert(f): Long; count(): Int; isReferenced(id: Long): Boolean; delete(f); insertAll; deleteAll }
  interface SupplyDao   { observeAll(): Flow<List<SupplyItem>>; getAll(); upsert(s): Long; delete(s); insertAll; deleteAll }
  interface PetDao      { observe(): Flow<Pet?>; get(): Pet?; upsert(p) }

  class ReptileRepository(db: ReptileDatabase, defaultFeederNames: List<String>) {
      val entries: LogEntryDao; val feeders: FeederTypeDao; val supplies: SupplyDao; val pet: PetDao
      suspend fun ensureSeeded()                         // feeder types if count()==0; Pet(id=1) if missing
      suspend fun removeFeederType(f: FeederType)        // archive if referenced by any entry, else delete
  }
  class AppContainer(context: Context) { val db; val repository; val settings; val backup; val reminders }
  ```
  `ReptileDatabase.build(context): ReptileDatabase` names the file `reptile_log.db`. Default feeder names come from `R.array.default_feeders` (en: Crickets, Dubia roaches, Mealworms, Superworms; zh: 蟋蟀, 杜比亚, 面包虫, 大麦虫).

- [ ] **Step 1: Write failing DAO/repository tests** (Robolectric, `Room.inMemoryDatabaseBuilder`, `runTest`):
  - `upsertThenObserveBetween_returnsOnlyEntriesInRange_newestFirst`: insert timestamps 1000, 2000, 3000; `observeBetween(1500, 3000).first()` → ids of `[2000]` only (end is exclusive).
  - `tagsRoundTrip`: save `tags = setOf(PUSHED_HIDE, APPETITE_POOR)`, read back equal.
  - `nullClimateRoundTrip`: `temperatureC = null, humidityPct = null` read back as null.
  - `ensureSeeded_insertsFourFeedersAndPetOnce`: call twice → `feeders.count() == 4`, `pet.get()!!.id == 1L`.
  - `removeFeederType_referenced_archives`: entry with `feederTypeId = f.id` → after remove, `observeActive()` lacks it, `getAll()` still has it with `archived = true`.
  - `removeFeederType_unreferenced_deletes`.
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "com.doidoi.reptilelog.data.*"` → compilation errors.
- [ ] **Step 3: Implement** the files above. `Converters`: `Set<NoteTag>` ↔ comma-joined names (`""` ↔ empty set; unknown names ignored). `ReptileLogApp.onCreate` creates `AppContainer` and launches `repository.ensureSeeded()` on an application `CoroutineScope(SupervisorJob() + Dispatchers.IO)`.
- [ ] **Step 4: Run, expect PASS**, and confirm `app/schemas/com.doidoi.reptilelog.data.db.ReptileDatabase/1.json` was generated.
- [ ] **Step 5: Commit** — `git add -A; git commit -m "feat: Room database, DAOs, seeding"` (include `app/schemas`).

---

### Task 3: Day grouping and summaries (pure domain)

**Files:**
- Create: `domain/Summaries.kt`, `domain/Greeting.kt`
- Test: `domain/SummariesTest.kt`, `domain/GreetingTest.kt`

**Interfaces:**
- Consumes: `LogEntry`, `ShedStatus`, `PoopStatus` (Task 2).
- Produces:
  ```kotlin
  enum class EntryKind { FEEDING, POOP, SHED, CLIMATE, NOTE }
  fun LogEntry.kinds(): Set<EntryKind>
  fun LogEntry.leftoverCount(): Int?          // offered - eaten when both non-null, else null
  fun LogEntry.refused(): Boolean             // offered > 0 && eaten == 0
  fun dayBounds(date: LocalDate, zone: ZoneId): Pair<Long, Long>   // [start, nextDayStart)
  fun monthBounds(month: YearMonth, zone: ZoneId): Pair<Long, Long>
  fun LogEntry.localDate(zone: ZoneId): LocalDate
  fun groupByDay(entries: List<LogEntry>, zone: ZoneId): List<Pair<LocalDate, List<LogEntry>>>  // days desc, entries desc
  data class DaySummary(val date: LocalDate, val fed: Boolean, val offered: Int, val eaten: Int,
      val poop: PoopStatus, val shed: ShedStatus, val latestTempC: Double?, val latestHumidity: Int?, val entryCount: Int)
  fun summarizeDay(date: LocalDate, entries: List<LogEntry>, zone: ZoneId): DaySummary
  data class FeedingStats(val feedings: Int, val offered: Int, val eaten: Int, val refusals: Int, val acceptanceRate: Double?)
  fun feedingStats(entries: List<LogEntry>): FeedingStats
  fun lastMatching(entries: List<LogEntry>, predicate: (LogEntry) -> Boolean): LogEntry?   // newest by timestamp
  fun daysSince(timestamp: Long?, today: LocalDate, zone: ZoneId): Int?

  enum class GreetingPeriod { MORNING, AFTERNOON, EVENING }
  fun greetingFor(time: LocalTime): GreetingPeriod     // 05:00–11:59 MORNING, 12:00–17:59 AFTERNOON, else EVENING
  fun weekStrip(today: LocalDate): List<LocalDate>     // today-3 .. today+3 (7 items, today at index 3, as in the reference)
  ```
  Rules: `kinds()` gives FEEDING if `offeredCount != null`; POOP if `poop != NONE`; SHED if `shed != NONE`; CLIMATE if temp or humidity non-null; NOTE if `note.isNotBlank() || tags.isNotEmpty()`. In `summarizeDay`, `poop` is the most severe of the day (ABNORMAL > NORMAL > NONE), `shed` is the newest non-NONE value, and climate is the newest non-null value. `acceptanceRate = eaten / offered`, or null when offered == 0.

- [ ] **Step 1: Write failing tests** (use `zone = ZoneId.of("Asia/Shanghai")` fixed):
  - `entryAt2359_and_entryAt0001_groupIntoDifferentDays` (Review Focus 3).
  - `groupByDay_ordersDaysDescending_entriesDescending`.
  - `dayBounds_endIsNextMidnight`: `dayBounds(2026-09-06)` second − first == 86_400_000.
  - `leftover_isOfferedMinusEaten`: offered 5, eaten 3 → 2; offered 5, eaten null → null.
  - `refused_trueOnlyWhenOfferedPositiveAndEatenZero`.
  - `summarizeDay_takesWorstPoop_newestShed_newestClimate`.
  - `feedingStats_acceptanceRate`: (5 offered/3 eaten) + (4/0) → feedings 2, offered 9, eaten 3, refusals 1, rate 3/9.
  - `feedingStats_noFeedings_rateNull`.
  - `kinds_detectsEachKind`.
  - `daysSince_yesterday_is1_null_isNull`.
  - `greetingFor`: 05:00→MORNING, 11:59→MORNING, 12:00→AFTERNOON, 18:00→EVENING, 04:59→EVENING.
  - `weekStrip_has7_todayInMiddle`.
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "com.doidoi.reptilelog.domain.*"`.
- [ ] **Step 3: Implement** `Summaries.kt` and `Greeting.kt`.
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit** — `git commit -am "feat: day grouping, summaries, greeting"` (add new files first).

---

### Task 4: Entry form validation

**Files:**
- Create: `domain/EntryForm.kt`
- Test: `domain/EntryFormTest.kt`

**Interfaces:**
- Consumes: `LogEntry`, enums (Task 2).
- Produces:
  ```kotlin
  data class EntryForm(
      val id: Long = 0, val timestamp: Long,
      val feederTypeId: Long? = null, val offered: String = "", val eaten: String = "",
      val calcium: Boolean = false, val vitamin: Boolean = false,
      val shed: ShedStatus = ShedStatus.NONE, val poop: PoopStatus = PoopStatus.NONE,
      val temperature: String = "", val humidity: String = "",
      val tags: Set<NoteTag> = emptySet(), val note: String = "",
  ) { companion object }
  enum class FormError { EMPTY_ENTRY, OFFERED_INVALID, EATEN_INVALID, EATEN_WITHOUT_OFFERED,
      EATEN_EXCEEDS_OFFERED, TEMP_INVALID, TEMP_OUT_OF_RANGE, HUMIDITY_INVALID, HUMIDITY_OUT_OF_RANGE, FUTURE_TIME }
  sealed interface Validation { data class Ok(val entry: LogEntry) : Validation; data class Errors(val errors: Set<FormError>) : Validation }
  fun EntryForm.validate(now: Long): Validation
  fun EntryForm.Companion.from(entry: LogEntry): EntryForm      // for editing; numbers formatted without trailing ".0"
  fun parseDecimal(s: String): Double?                          // trims, accepts ',' or '.', null if blank/invalid
  ```
  Rules: counts are whole numbers 0..999. `FUTURE_TIME` when `timestamp > now + 5 min`. `EMPTY_ENTRY` when the resulting `LogEntry.kinds()` is empty. Calcium/vitamin without offered count are dropped (set false) rather than errors. `note` is trimmed.

- [ ] **Step 1: Write failing tests:**
  - `eatenGreaterThanOffered_error` → `Errors(setOf(EATEN_EXCEEDS_OFFERED))` (Review Focus 1).
  - `eatenWithoutOffered_error` (Review Focus 1).
  - `offeredFiveEatenZero_ok_refused`: `Ok`, and `entry.refused()` true.
  - `temperatureCommaDecimal_parses`: `"27,5"` → 27.5; `" 27.5 "` → 27.5 (Review Focus 5).
  - `temperature61_outOfRange`; `humidity101_outOfRange`; `humidity "abc"` → `HUMIDITY_INVALID`.
  - `allBlank_emptyEntry`.
  - `tagsOnly_ok`; `poopOnly_ok`.
  - `futureTime_error` with timestamp = now + 1 h.
  - `fromEntry_roundTrips`: `EntryForm.from(e).validate(now)` == `Ok(e)` for a fully filled `e`.
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "*EntryFormTest"`.
- [ ] **Step 3: Implement** `EntryForm.kt`.
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit** — `"feat: entry form validation"`.

---

### Task 5: Theme, app shell, navigation, strings

**Files:**
- Create: `ui/theme/Color.kt`, `ui/theme/Theme.kt`, `ui/theme/Type.kt`, `ui/ReptileLogRoot.kt`, `ui/components/RoundedCard.kt`, `ui/components/SectionHeader.kt`, `ui/components/Stepper.kt`, `ui/components/EntryCard.kt`, placeholder `XxxScreen.kt` for 5 tabs
- Modify: `MainActivity.kt`, `res/values/strings.xml`, `res/values-zh/strings.xml`
- Test: `ui/NavigationTest.kt`

**Interfaces:**
- Consumes: `AppContainer` (Task 2), `kinds()`, `leftoverCount()` (Task 3).
- Produces:
  ```kotlin
  object Routes { const val OVERVIEW = "overview"; const val PET = "pet"; const val HISTORY = "history"
      const val SUPPLIES = "supplies"; const val SETTINGS = "settings"
      const val ENTRY = "entry?id={id}&epochDay={epochDay}&focus={focus}"
      fun entry(id: Long = 0, epochDay: Long? = null, focus: EntryKind? = null): String }
  @Composable fun ReptileLogRoot(container: AppContainer)
  @Composable fun RoundedCard(modifier: Modifier = Modifier, tint: Color? = null, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit)
  @Composable fun Stepper(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier)
  @Composable fun EntryCard(entry: LogEntry, feederName: String?, onEdit: () -> Unit, onDelete: () -> Unit)
  ```
- Look (from the reference): background `#F2F3F5`; cards white, corner radius 28 dp, no elevation, 1 dp `#E6E8EB` border; accent pastels: feeding `#FFF4D6`, maintenance/climate `#E3F0FF`, growth/pet `#FDE7EF`, today hero `#E3F5E6` with green progress `#34C759`; selected date chip navy `#2F4A66` with white text; headings 28–34 sp bold. Bottom bar: floating pill (corner 36 dp, white, light shadow), 5 icons with labels 概览 / 宠物 / 过往 / 耗材 / 设置 (`GridView`, `Pets`, `CalendarMonth`, `Inventory2`, `Settings`), selected item gets a grey rounded highlight. Use an original illustration or the pet's own photo, **not** the reference app's mascot art.
- `EntryCard` layout: time column on the left ("11 PM" style hour label via `DateTimeFormatter.ofPattern("h a")` / zh `a h点`), card with a vertical accent bar, title = joined labels of `kinds()` (e.g. 喂食 · 排便), summary line (e.g. `蟋蟀 · 喂 5 · 吃 3 · 剩 2 · 钙粉`, or `不吃` when refused), kind icon chips, clock icon + `HH:mm`, "⋯" menu with Edit / Delete.
- All strings for the whole app are added in this task in both languages (tab labels, kind names, shed/poop/tag labels, form errors, greetings, settings items, dialogs).

- [ ] **Step 1: Write failing Compose test** (`createComposeRule()` under Robolectric, in-memory container): `tappingEachTabShowsItsTitle` — click label "History" (en default locale in tests) → node with text "History" title displayed; repeat for the 5 tabs. Also `@Config(qualifiers = "zh")` variant `chineseLabelsShown`: "概览", "过往" exist.
- [ ] **Step 2: Run, expect FAIL** — `.\gradlew.bat testDebugUnitTest --tests "*NavigationTest"`.
- [ ] **Step 3: Implement** theme, components, root with `NavHost` + bottom bar, placeholder screens. `AppContainer` gets a test constructor taking a prebuilt `ReptileDatabase`.
- [ ] **Step 4: Run, expect PASS.** Also `.\gradlew.bat installDebug` on an emulator/phone and eyeball the bar and colours against the reference screenshots.
- [ ] **Step 5: Commit** — `"feat: theme, bottom navigation, shared components, strings"`.

---

### Task 6: Entry editor screen

**Files:**
- Create: `ui/entry/EntryEditorViewModel.kt`, `ui/entry/EntryEditorScreen.kt`
- Test: `ui/entry/EntryEditorViewModelTest.kt`, `ui/entry/EntryEditorScreenTest.kt`

**Interfaces:**
- Consumes: `EntryForm.validate`, `EntryForm.from`, `FormError` (Task 4); `ReptileRepository` (Task 2); `Routes.entry` (Task 5).
- Produces:
  ```kotlin
  class EntryEditorViewModel(repo: ReptileRepository, entryId: Long, initialEpochDay: Long?, clock: () -> Long = System::currentTimeMillis) : ViewModel {
      val form: StateFlow<EntryForm>; val errors: StateFlow<Set<FormError>>; val feeders: StateFlow<List<FeederType>>
      fun update(transform: (EntryForm) -> EntryForm)
      fun save(onSaved: () -> Unit)      // validates; upserts on Ok; publishes errors otherwise
      fun delete(onDeleted: () -> Unit)
  }
  ```
  New entry: timestamp = now, or the chosen day at the current time of day when `initialEpochDay` is given (from the Overview strip). `focus` scrolls to that section.
- Layout: top bar (back, title 新记录/编辑记录, Save). Sections as rounded cards: **Date & time** (date picker + time picker); **Feeding** (feeder dropdown from active feeder types, `Stepper` offered, `Stepper` eaten, read-only "剩 N" / "不吃" line, switches 钙粉 / 维他命粉); **Shed** segmented buttons (无 / 蓝眼期 / 完整 / 卡皮); **Poop** segmented (无 / 正常 / 异常); **Climate** two numeric fields with °C and % suffix and helper text "温湿度计到货后再填"; **Notes** tag FilterChips + multi-line text. Errors show under the field they concern; `EMPTY_ENTRY` as a snackbar.

- [ ] **Step 1: Write failing tests:**
  - VM `save_valid_persists`: set offered "5", eaten "3" → `save` → repo has 1 entry with leftover 2.
  - VM `save_eatenExceeds_doesNotPersist_exposesError`.
  - VM `editExisting_loadsForm`: given entry id → `form.value.offered == "5"`.
  - VM `initialEpochDay_setsTimestampOnThatDay`.
  - Screen `leftoverLineUpdates`: type 5 and 2 → text "Left 3" visible; type 5 and 0 → "Refused" visible.
- [ ] **Step 2: Run, expect FAIL** — `--tests "com.doidoi.reptilelog.ui.entry.*"`.
- [ ] **Step 3: Implement** VM (factory from `AppContainer`) and screen; register `Routes.ENTRY` in the NavHost.
- [ ] **Step 4: Run, expect PASS.** Manually add an entry on the device.
- [ ] **Step 5: Commit** — `"feat: entry editor"`.

---

### Task 7: Overview (概览) screen

**Files:**
- Create: `ui/overview/OverviewViewModel.kt`, `ui/overview/OverviewScreen.kt`
- Test: `ui/overview/OverviewViewModelTest.kt`

**Interfaces:**
- Consumes: `summarizeDay`, `weekStrip`, `greetingFor`, `dayBounds` (Task 3); `SupplyItem` (Task 2); `isLow()` (Task 10, define it here in `domain/Summaries.kt` as `fun SupplyItem.isLow(): Boolean = lowThreshold != null && quantity <= lowThreshold` and let Task 10 reuse it).
- Produces:
  ```kotlin
  data class OverviewState(val greeting: GreetingPeriod, val pet: Pet?, val week: List<LocalDate>, val selected: LocalDate,
      val today: LocalDate, val summary: DaySummary, val dayEntries: List<LogEntry>, val recent: List<LogEntry>,
      val lowSupplies: List<SupplyItem>, val feederNames: Map<Long, String>)
  class OverviewViewModel(repo: ReptileRepository, clock: Clock = Clock.systemDefaultZone()) : ViewModel {
      val state: StateFlow<OverviewState>; fun select(date: LocalDate) }
  ```
- Layout, top to bottom (as in the reference): round "+" button top-right → new entry; big greeting; **hero card** (green tint): "今天" / pet name, status line chips (✓ 已喂食 or 未喂食, 排便 正常/异常/—, shed state if not NONE, `27.5°C · 45%` or "—"), pet photo (or a neutral gecko silhouette vector) on the right; **7-day strip** (selected = navy chip with dot under today); section "今日照料" with a 2×2 grid of quick-action tiles: 喂食 (yellow), 排便, 换皮, 温湿度 (blue), each opening `Routes.entry(epochDay = selected, focus = kind)`; **Supplies card** (pink) listing low items, or "库存充足"; **最近动态**: last 5 `EntryCard`s.
- Selecting a past day swaps the hero card to that day's `DaySummary` and the card title to the date.

- [ ] **Step 1: Write failing VM tests** (fixed `Clock` at 2026-09-07 22:14 Asia/Shanghai): `greetingIsEvening`; `selectYesterday_showsYesterdaysEntriesOnly`; `lowSuppliesOnlyIncludesItemsAtOrBelowThreshold`; `recentIsCappedAt5`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** `state` combines `observeBetween(dayBounds(selected))`, `observeRecent(5)`, `supplies.observeAll()`, `pet.observe()`, `feeders.observeActive()` (names for archived feeders come from `getAll()` once).
- [ ] **Step 4: Run, expect PASS**; check on the device against screenshot 1.
- [ ] **Step 5: Commit** — `"feat: overview screen"`.

---

### Task 8: History (过往) timeline

**Files:**
- Create: `ui/history/HistoryViewModel.kt`, `ui/history/HistoryScreen.kt`
- Test: `ui/history/HistoryViewModelTest.kt`

**Interfaces:**
- Consumes: `monthBounds`, `groupByDay`, `kinds()`, `EntryKind` (Task 3); `EntryCard` (Task 5).
- Produces:
  ```kotlin
  data class HistoryState(val month: YearMonth, val filter: EntryKind?, val days: List<Pair<LocalDate, List<LogEntry>>>, val feederNames: Map<Long, String>)
  class HistoryViewModel(repo: ReptileRepository, clock: Clock) : ViewModel {
      val state: StateFlow<HistoryState>; fun setMonth(m: YearMonth); fun setFilter(k: EntryKind?); fun delete(e: LogEntry) }
  ```
- Layout as in screenshot 2: top row with month pill (calendar icon + "9月", opens a month/year picker dialog), centred title 过往, round filter button (opens a menu: 全部 / 喂食 / 排便 / 换皮 / 温湿度 / 备注). Day header: bold weekday + grey date, right-aligned grey pill "N 项". `EntryCard`s under it. Empty month shows a friendly empty state. Delete asks for confirmation first.

- [ ] **Step 1: Write failing VM tests:** `onlyCurrentMonthEntries`; `filterFeeding_dropsPoopOnlyEntries`; `daysDescending`; `delete_removesEntry`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS**; compare on the device with screenshot 2.
- [ ] **Step 5: Commit** — `"feat: history timeline"`.

---

### Task 9: Pet profile (宠物)

**Files:**
- Create: `ui/pet/PetViewModel.kt`, `ui/pet/PetScreen.kt`, `ui/pet/PetPhoto.kt`
- Test: `ui/pet/PetViewModelTest.kt`

**Interfaces:**
- Consumes: `PetDao`, `LogEntryDao.observeAll()` (Task 2); `feedingStats`, `lastMatching`, `daysSince` (Task 3).
- Produces:
  ```kotlin
  data class PetStats(val daysSinceFeeding: Int?, val lastShed: LogEntry?, val daysSinceShed: Int?, val lastPoop: LogEntry?,
      val daysSincePoop: Int?, val last30: FeedingStats, val latestTempC: Double?, val latestHumidity: Int?, val totalEntries: Int)
  class PetViewModel(repo: ReptileRepository, filesDir: File, clock: Clock) : ViewModel {
      val pet: StateFlow<Pet>; val stats: StateFlow<PetStats>
      fun save(p: Pet); fun setPhoto(input: InputStream) }
  ```
  `setPhoto` copies the picked image (via `ActivityResultContracts.PickVisualMedia`, no permission needed) into `filesDir/pet_photo.jpg`, downscaled so the longest side is at most 1024 px, and stores that path. "Last shed" counts only `COMPLETE` or `STUCK`.
- Layout: big round photo (tap to change), name, species · sex · age (from hatch date) · "到家 N 天"; edit button opens a form dialog. Stats as pastel cards: 上次喂食 N 天前; 上次蜕皮 date (卡皮 highlighted red); 上次排便; 近 30 天: 喂 X 只 / 吃 Y 只 / 拒食 Z 次 / 进食率 %; 最新温湿度.

- [ ] **Step 1: Write failing VM tests:** `statsDaysSinceFeeding`; `lastShedIgnoresPreShed`; `last30ExcludesOlderEntries`; `saveUpdatesPetRow1`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run, expect PASS**; pick a photo on the device and confirm it appears on Overview.
- [ ] **Step 5: Commit** — `"feat: pet profile and stats"`.

---

### Task 10: Supplies (耗材) and feeder types

**Files:**
- Create: `ui/supplies/SuppliesViewModel.kt`, `ui/supplies/SuppliesScreen.kt`, `ui/settings/FeederTypesSection.kt`
- Test: `ui/supplies/SuppliesViewModelTest.kt`

**Interfaces:**
- Consumes: `SupplyDao`, `ReptileRepository.removeFeederType` (Task 2); `SupplyItem.isLow()` (Task 7).
- Produces:
  ```kotlin
  class SuppliesViewModel(repo: ReptileRepository, clock: () -> Long) : ViewModel {
      val items: StateFlow<List<SupplyItem>>       // low items first, then by name
      fun adjust(item: SupplyItem, delta: Int)    // clamps at 0, updates updatedAt
      fun save(item: SupplyItem); fun delete(item: SupplyItem) }
  @Composable fun FeederTypesSection(feeders: List<FeederType>, onAdd: (String) -> Unit, onRename: (FeederType, String) -> Unit, onRemove: (FeederType) -> Unit)
  ```
- Layout: list of rounded cards (name, `quantity unit`, red "库存低" badge when low, − / + buttons), FAB/"+" to add (dialog: name, quantity, unit, low threshold, note). Feeding never changes stock (the user chose manual stock).

- [ ] **Step 1: Write failing tests:** `adjustBelowZeroClampsToZero`; `lowItemsSortedFirst`; `isLow_nullThreshold_false`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** (FeederTypesSection is rendered in Settings in Task 11).
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit** — `"feat: supplies and feeder type management"`.

---

### Task 11: Settings: JSON backup/restore and CSV export

**Files:**
- Create: `backup/BackupModels.kt`, `backup/BackupCodec.kt`, `backup/BackupRepository.kt`, `backup/CsvExporter.kt`, `ui/settings/SettingsViewModel.kt`, `ui/settings/SettingsScreen.kt`
- Test: `backup/BackupCodecTest.kt`, `backup/BackupRepositoryTest.kt`, `backup/CsvExporterTest.kt`

**Interfaces:**
- Consumes: entities + DAOs (Task 2), `FeederTypesSection` (Task 10).
- Produces:
  ```kotlin
  const val BACKUP_SCHEMA_VERSION = 1
  @Serializable data class BackupFile(val app: String = "com.doidoi.reptilelog", val schemaVersion: Int, val exportedAt: Long,
      val pet: Pet?, val petPhotoBase64: String? = null, val feederTypes: List<FeederType>, val supplies: List<SupplyItem>, val entries: List<LogEntry>)
  object BackupCodec { fun encode(b: BackupFile): String; fun decode(text: String): Result<BackupFile> }
  sealed interface ImportResult { data class Success(val entries: Int) : ImportResult; data class Failure(val reason: ImportError) : ImportResult }
  enum class ImportError { NOT_A_BACKUP, NEWER_VERSION, CORRUPT }
  class BackupRepository(db: ReptileDatabase, filesDir: File, clock: () -> Long) {
      suspend fun export(out: OutputStream); suspend fun import(input: InputStream): ImportResult }
  object CsvExporter { fun toCsv(entries: List<LogEntry>, feederNames: Map<Long, String>, zone: ZoneId): String }
  ```
  `decode` uses `Json { ignoreUnknownKeys = true }`; wrong `app` → `NOT_A_BACKUP`; `schemaVersion > BACKUP_SCHEMA_VERSION` → `NEWER_VERSION`; parse failure → `CORRUPT`. `import` decodes **fully before** touching the DB, then replaces all tables inside `db.withTransaction { deleteAll…; insertAll… }` (IDs preserved), and restores the photo file. CSV: starts with UTF-8 BOM `\uFEFF`, `\r\n` line endings, header `date,time,feeder,offered,eaten,leftover,calcium,vitamin,shed,poop,temperature_c,humidity_pct,tags,note`, enums written as names, fields quoted per RFC 4180 (wrap in `"` when containing `,` `"` `\r` `\n`; double inner quotes).
- Settings layout: sections in rounded cards: **饲料种类** (FeederTypesSection); **提醒** (Task 12 fills it); **数据**: 导出备份 (`ActivityResultContracts.CreateDocument("application/json")`, default name `reptile-log-YYYYMMDD.json`), 导入备份 (`OpenDocument(arrayOf("application/json", "text/plain", "*/*"))`, then a confirm dialog "会覆盖当前所有记录" before importing), 导出 CSV (`CreateDocument("text/csv")`); **关于**: version, "数据只保存在本机" line, a reminder to export before uninstalling or switching phones.

- [ ] **Step 1: Write failing tests:**
  - `encodeDecodeRoundTrip` with every field populated, Chinese note included.
  - `decode_truncatedJson_corrupt`; `decode_otherApp_notABackup`; `decode_version2_newerVersion` (Review Focus 2).
  - `import_corruptFile_leavesExistingDataUntouched`: DB has 3 entries → import garbage → `Failure(CORRUPT)` and still 3 entries (Review Focus 2).
  - `exportThenImportIntoEmptyDb_restoresEverything` (entries, feeders incl. archived, supplies, pet).
  - `csv_quotesCommasQuotesNewlines`: note `他说"好", 然后\n睡了` → field is `"他说""好"", 然后\n睡了"`, and the parsed row has exactly 14 columns (Review Focus 4).
  - `csv_startsWithBom_usesCrlf`.
- [ ] **Step 2: Run, expect FAIL** — `--tests "com.doidoi.reptilelog.backup.*"`.
- [ ] **Step 3: Implement** backup classes, Settings VM and screen.
- [ ] **Step 4: Run, expect PASS.** On the device: export → uninstall app → reinstall → import → all records back.
- [ ] **Step 5: Commit** — `"feat: JSON backup/restore and CSV export"`.

---

### Task 12: Daily reminder notification

**Files:**
- Create: `data/SettingsRepository.kt`, `reminder/ReminderScheduler.kt`, `reminder/ReminderReceiver.kt`, `reminder/BootReceiver.kt`
- Modify: `AndroidManifest.xml`, `ui/settings/SettingsScreen.kt`, `ui/settings/SettingsViewModel.kt`, `ReptileLogApp.kt`
- Test: `reminder/ReminderSchedulerTest.kt`, `data/SettingsRepositoryTest.kt`

**Interfaces:**
- Consumes: `AppContainer` (Task 2).
- Produces:
  ```kotlin
  class SettingsRepository(dataStore: DataStore<Preferences>) {
      val reminderEnabled: Flow<Boolean>          // default false
      val reminderTime: Flow<LocalTime>           // default 20:00
      suspend fun setReminder(enabled: Boolean, time: LocalTime) }
  class ReminderScheduler(context: Context) {
      fun schedule(time: LocalTime); fun cancel()
      companion object { fun nextTrigger(now: ZonedDateTime, time: LocalTime): ZonedDateTime } }
  ```
  `nextTrigger`: today at `time` if strictly after `now`, else tomorrow at `time`. `schedule` uses `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, …)` (inexact, so no exact-alarm permission is needed); `ReminderReceiver` posts the notification on channel `daily_reminder` (title 爬宠日志, text "今天记录了吗？喂食 / 排便 / 温湿度"; tap opens `MainActivity`) and then schedules the next one. `BootReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`) reschedules if enabled. Manifest adds `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` only. Turning the switch on requests `POST_NOTIFICATIONS` on API 33+; if denied, the switch turns back off and a snackbar explains how to allow it in system settings.

- [ ] **Step 1: Write failing tests:** `nextTrigger_laterToday`; `nextTrigger_alreadyPassed_tomorrow`; `nextTrigger_exactlyNow_tomorrow`; `nextTrigger_acrossDstGap_isValid` (zone `Europe/Berlin`, 2026-03-29, time 02:30 → result is a real instant on that day); `settingsDefaults_disabled_2000`; Robolectric `schedule_setsAlarm` via `shadowOf(alarmManager).nextScheduledAlarm` non-null, `cancel_clearsAlarm`.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement** and add the reminder card in Settings (switch + time picker).
- [ ] **Step 4: Run, expect PASS.** On the device set the time 2 minutes ahead, lock the phone, and confirm the notification arrives; reboot and confirm the next day's alarm is still set (`adb shell dumpsys alarm | Select-String reptilelog`).
- [ ] **Step 5: Commit** — `"feat: daily reminder notification"`.

---

### Task 13: Signed release APK and install on the phone

**Files:**
- Create: `keystore.properties` (not committed), `keystore.jks` (not committed), `docs/BUILD.md`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- Consumes: everything above.
- Produces: `app/build/outputs/apk/release/app-release.apk`.

- [ ] **Step 1: Create the signing key (once, the user keeps it forever).** In the project root, using Android Studio's JDK:
  ```powershell
  & "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore keystore.jks -alias reptilelog -keyalg RSA -keysize 2048 -validity 10000
  ```
  The user types the passwords themselves. Copy `keystore.jks` + the passwords to a safe place (e.g. a USB drive / password manager). **Losing it means future versions can't install over the old one, and the app has to be uninstalled, which deletes its data unless it was exported first.**
- [ ] **Step 2: `keystore.properties`** with `storeFile=../keystore.jks`, `storePassword=…`, `keyAlias=reptilelog`, `keyPassword=…`. In `app/build.gradle.kts` read it with `java.util.Properties()` if the file exists, define `signingConfigs.create("release")`, and in `buildTypes.release` set `signingConfig`, `isMinifyEnabled = true`, `isShrinkResources = true`, `proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")`. Add keep rules for kotlinx.serialization `@Serializable` classes (`-keepclassmembers class com.doidoi.reptilelog.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }`, `-keep,includedescriptorclasses class com.doidoi.reptilelog.**$$serializer { *; }`). Set `versionCode = 1`, `versionName = "1.0"`; increase `versionCode` on every later release.
- [ ] **Step 3: Build**
  Run: `.\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleRelease`
  Expected: all tests pass, `BUILD SUCCESSFUL`, file `app\build\outputs\apk\release\app-release.apk` exists.
- [ ] **Step 4: Verify the APK**
  Run: `& "$env:LOCALAPPDATA\Android\Sdk\build-tools\<version>\apksigner.bat" verify --print-certs app\build\outputs\apk\release\app-release.apk` → prints the certificate (signed).
  Run: `& "$env:LOCALAPPDATA\Android\Sdk\build-tools\<version>\aapt2.exe" dump permissions app\build\outputs\apk\release\app-release.apk` → lists only `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` (plus any `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` AndroidX adds), and **no `INTERNET`**.
- [ ] **Step 5: Release smoke test on a real phone.** Copy the APK to the phone (USB / cable file transfer), open it, allow "Install unknown apps" for the file manager when Android asks, install. Or with USB debugging on: `adb install -r app\build\outputs\apk\release\app-release.apk`. Check: add one entry of each kind, view History, edit and delete one, export JSON + CSV, open the CSV in Excel (Chinese readable), set a reminder, and switch the phone language to English and back.
- [ ] **Step 6: Write `docs/BUILD.md`**: the commands from Steps 3–5, the version-bump rule, "export a backup before installing an update signed with a different key", and where the keystore backup is.
- [ ] **Step 7: Commit** — `git add app/build.gradle.kts app/proguard-rules.pro docs/BUILD.md; git commit -m "build: signed release APK"`, then confirm `git status` doesn't list `keystore.jks` or `keystore.properties`.

---

## Later (not in v1)
Weight tracking with a growth chart, per-entry photos, multiple pets, automatic stock deduction, home-screen widget. The schema leaves room: these are new tables or nullable columns behind a Room `Migration`.
