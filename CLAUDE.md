# Coach — Android

Native Android app (Jetpack Compose) for a coach to import a lifter's shared
link and review their training. Local to the device; no backend of its own —
matches Coach iOS's own "no backend, no accounts" design exactly. It makes no
network calls **except a street-map download the coach starts** (see "Street
maps" below).

## Build and test

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:testDebugUnitTest --rerun
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:assembleDebug
```

Where Android Studio is not installed, `JAVA_HOME=/opt/homebrew/opt/openjdk@17`
works as well. The `JAVA_HOME` prefix is required — this machine's default `java` is not the
one Android Studio's Gradle plugin expects, and the build fails with a
confusing toolchain error without it. `--rerun` on the test task is worth
using whenever you've touched timing-sensitive code (e.g. `RosterLoader`):
Gradle will happily report `UP-TO-DATE` for a test class it thinks it already
ran, which hides a flake instead of surfacing it. Always run these in the
foreground — nothing here is safe to background, and a 15-minute timeout is
routine for a from-scratch build.

## CI

`.github/workflows/ci.yml` runs the same unit tests, `lintDebug`, and
`assembleDebug` on GitHub-hosted `ubuntu-latest` for every PR and push to
`main`; the `main` ruleset requires that check to pass before a PR merges.
Never run CI or a runner on this Mac. Actions are pinned by commit SHA and
Dependabot bumps them weekly; the exact kit pin is deliberately excluded from
Dependabot.

There is no Compose UI test harness in this repo. Coordination and business
logic that would otherwise only be reachable from a `@Composable` gets
extracted into a plain Kotlin class so it can be unit tested directly — see
`RosterLoader` below for the pattern.

## Releases

A pushed `v*` tag runs `.github/workflows/release.yml`. Tests and lint run on
a GitHub-hosted runner; the `sign` job then waits for approval on the `release`
environment and runs on the self-hosted signer, where the keystore lives. It
builds `:app:assembleRelease`, then `:app:bundleRelease` in a second Gradle
run, with the one signing config, and publishes both to the tag's GitHub
Release. **They cannot be one run**: AGP will not split APKs beside R8's
resource shrinking in an App Bundle (issuetracker 402800800), so a run that
names a bundle task turns the APK splits off (`app/build.gradle.kts`, which
refuses both in one run). CI builds both, unsigned, on every pull request.

The two files:

- **`coach-android.apk`** — the sideload download the website links to. Keep
  its name; checked with `apksigner verify --print-certs`.
- **`coach-android.aab`** — the App Bundle for Google Play, which accepts only
  `.aab`. An AAB has a JAR signature that `apksigner` does not read, so it is
  checked with `jarsigner -verify -strict` (only exit bit 4, "self-signed", is
  allowed) and `keytool -printcert -jarfile` (exactly one signer).

Both must carry `RELEASE_CERT_SHA256` or nothing is published, and
`SHA256SUMS` lists both files. Locally, with no `keystore.properties`,
`./gradlew :app:bundleRelease` builds an unsigned bundle; a `keystore.properties`
whose `storeFile` does not exist on this Mac fails `validateSigningRelease`
instead, so build from a clean checkout to check the bundle.

**The release is shrunk** (`optimization { enable = true }`, R8; Doug, 2026-12-03). It took the
arm64 APK from 32.2 MB to 23.6 MB, where native code (MapLibre,
Tesseract) is most of what is left. The app reads and writes JSON with `org.json` by hand, so R8 has no
reflection to break; Tesseract4Android ships no keep rules, but its native methods bind by name and
R8's default rules keep `native` methods, and its one callback, `onProgressValues`, survives too.
Debug builds are not shrunk, so CI's tests never run R8 code: a library that reads a class by name,
or JSON by reflection, needs its keep rule checked on a release build. Checked on an emulator on
2026-12-03: 3,000 monkey events without a crash, and Import from a photo reading a page in full.
A release's stack traces are renamed; `app/build/outputs/mapping/release/mapping.txt` from the same
build reads them.

## Uploading to Google Play

```bash
gh release download v1.6 -p coach-android.aab
fastlane android upload aab:coach-android.aab            # internal testing, as a draft
fastlane android upload aab:coach-android.aab track:alpha # closed testing
```

`fastlane/Fastfile`'s one lane runs `supply` with the signed bundle from the
tag's GitHub Release (it never builds or signs) and everything under
`fastlane/metadata/android`: title, descriptions, graphics, screenshots, and
`changelogs/<versionCode>.txt`, which it refuses to go without. Options:
`track:internal|alpha|beta` (alpha is closed testing), `status:draft|completed`,
`validate:true` to have Play check the upload without committing it.
**Production is refused**; promote a tested release in Play Console. A release
arrives as a draft and is rolled out by hand there.

- **The key is never in this repo.** `fastlane/Appfile` reads the service
  account's JSON key from `PLAY_JSON_KEY_PATH`, falling back to
  `~/keystores/play-publisher.json`; `*.json` under `fastlane/` is gitignored.
  The service account needs release permission for this app under Play Console's
  Users and permissions.
- **The very first upload of a brand-new app goes through the browser.** The
  Publishing API refuses an app that has never had a release, so the first AAB is
  uploaded by hand in Play Console. Then `fastlane android upload listing_only:true`
  sends the text and graphics without a bundle (that versionCode is already
  taken), and every later version goes up with its `aab:`. Until the first
  release is published, Play also accepts only `status:draft`, which is why
  draft is the default.
- **Store screenshots**: phone shots are 1080×1920, no alpha, captioned and
  framed like the rest of the set, at most eight, numbered in carousel order with
  no gaps; renumber the set when inserting. Tablet shots are raw captures, 7-inch
  at `wm size 1080x1920` / `wm density 216` and 10-inch at `2560x1440` / `320`.
- **Tap-to-import depends on the signing key.** The listing says a client's link
  opens *in* Coach, which holds either way, but it opens *straight* into Coach
  only while `assetlinks.json` names the certificate Play signs with. Upload the
  existing key to Play App Signing, or add Play's certificate to the site file.

## Shared code lives in dugcanlift-kit-android

The share-link wire codec, local day keys, and the DUGCANLIFT palette live in
`dugcanlift-kit-android` (module `:liftcore`, package `com.dugcanlift.kit`) —
the same code LIFT Android, the iOS build, and the coach site's link decoder
depend on. A change there reaches every consumer, so it stays boring and
covered by the kit's own tests.

- `DayKey` — local `yyyy-MM-dd` day keys and `daysBetween` arithmetic, used by
  `Client.daysSinceLastLoggedDay`.
- `DclPalette` — the ARGB constants `ui/theme/Color.kt`'s `DclBg`/`DclAccent`/…
  wrap. Theme colors always come from here, never from fresh hex literals.
- `ShareLinkCodec` / `ShareDay` / `ShareFood` / … — the SHARE-FORMAT link
  decoder, including `fx`/`fe` (`ShareNutrientTotals`, `NutrientDetails`).
- `PlanLinkCodec` (decode only — `CookPlanEncoder` is Coach's own encoder),
  `RecipeNutrition`, `ShareNutrients` (the `fe`/`ux` tuple and its rounding).
  See "The wire format is a contract" below before touching anything
  that reads a `Share*` type.

The app depends on it per module, `com.github.dougray.dugcanlift-kit-android:liftcore`
`…:liftmap` and `…:liftocr` (never the repo-level `com.github.dougray:dugcanlift-kit-android`,
which from 1.11.0 is an aggregate that pulls both modules), pinned
to an **exact release tag** in `app/build.gradle.kts` — never a branch, never
`SNAPSHOT`, never a version range — resolved through JitPack. A range or a
branch dependency means Coach's behavior can change on a rebuild with no
commit in this repo to point at, which is exactly the failure mode exact
pins exist to rule out.

For local development against a kit checkout instead of the published tag,
put

```
kitPath=../dugcanlift-kit-android
```

in `local.properties` (gitignored, not committed) — path is relative to this
Gradle root. `settings.gradle.kts` turns that into an `includeBuild` with a
dependency substitution, so the local `:liftcore`, `:liftmap` and `:liftocr` projects win over the
JitPack artifacts with no network resolution. Remove the line (or delete the
file) to go back to building against the pinned tag.

## The wire format is a contract with three independent encoders

`ShareLinkCodec` decodes SHARE-FORMAT links, but Coach does not control who
*produces* them: LIFT Android, LIFT iOS, and the LIFT web app (the PWA) each
ship their own encoder, written independently, and Coach must decode all
three correctly. When behavior here looks wrong, check whether it's actually
correct for two of the three encoders and merely surprising for the third
before "fixing" it — see `ShareLinkImporter.kt`'s comment for the concrete
case this bit us.

**Per-serving on the wire, as-eaten in the store — the easiest thing here to
get wrong.** `ShareFood` carries per-serving macros plus a `servings` count.
`ShareLinkImporter.toDay` multiplies on decode: `f.calories * f.servings`,
and likewise for protein/fat/carbs/fiber. `ClientFoodEntry.calories` etc. are
already-multiplied, as-eaten totals — that's what the rest of the app (Stats,
the fuel charts) assumes. LIFT iOS's encoder always sends `servings: 1` with
already-multiplied totals baked in, so multiplying is a no-op for its
payloads and the bug hides completely if you only test against an iOS-shared
link. LIFT Android's encoder sends true per-serving macros and a real
servings count, so skipping the multiply (or multiplying twice, e.g. if a
future refactor moves the multiply into a display layer that also
multiplies) is silently wrong only for Android-shared links. Test against
both.

## Replace-the-day merge rule

`ShareLinkImporter.import` finds-or-creates the client by id, the incoming
goal (if any) replaces the stored one, and **each day in the wire payload
replaces the stored day with the same `dayKey` wholesale** — it does not
merge fields within a day. Days already on the client that the incoming
payload doesn't mention are left untouched. This is Coach iOS's rule,
matched rule for rule; don't "improve" it into a field-level merge without
checking iOS first, since a coach moving between Connect-synced phone and
Android backups depends on both sides agreeing on what an import does.

## Outdoor: all-time parts follow the newest send, not the day

A day's `o` (runs, walks, hikes) is part of the day and is replaced with it, like
everything else in a day. The top-level `ob` (bests) and `lr` (last route) are
all-time, so they follow SHARE-FORMAT "Outdoor" and Coach web's `absorb` instead:
a payload whose `z` is at least `Client.exportedAtEpochSec` replaces both, and an
**absent** one clears it -- a client who turned route sharing off expects the
route gone. An older link opened late changes neither. Name, unit, platform and
goal follow the same rule (an absent goal keeps the stored one), as they do on
Coach iOS and Coach web; days do not -- each link is the truth for the days it
covers, whenever it arrives.

The route is drawn on a `Canvas` (`ui/charts/RouteCanvas.kt`, LIFT Android's
projection), never on live map tiles fetched while viewing: a tile server would learn where the
client runs every time a route is opened. (A coach can download the streets around a route on
purpose; see "Street maps".) `outdoor-share-link.txt` / `outdoor-share-expected.json` were written by
LIFT web -- never regenerate them from this code or the kit.

## App Links depend on the site

The `VIEW` intent filter in `AndroidManifest.xml` has `android:autoVerify=
"true"` for `https://www.dugcanlift.com/coach/#...`, which is what lets a
tapped link open Coach directly instead of a disambiguation sheet. That
verification depends entirely on `.well-known/assetlinks.json` being served,
correctly, by the live site (`dugcanlift-site`) — it is not something this
repo controls or can test in isolation. If tap-to-import silently falls back
to "open in Chrome" on a real device, check the site's `assetlinks.json`
before assuming the manifest or the intent filter is broken. The share-sheet
target (`SEND` / `text/plain`) has no such dependency and always works.

## The backup file is Coach iOS's file

`BackupCodec` reads and writes the same v2 backup file Coach iOS's own
Connect screen produces (`coach-ios/Sources/Shared/BackupCodec.swift`), so a
coach can move between phone and Android without losing anything. Two things
about it are easy to get backwards:

- **`lastImportedAt` is seconds since the Foundation reference date
  (2001-01-01), not Unix epoch seconds.** `FOUNDATION_EPOCH_OFFSET_SECONDS`
  (978,307,200) is added on read and subtracted on write. Getting the sign
  backwards shifts every client's import date by 31 years and the resulting
  number still looks like a plausible timestamp — it doesn't crash, it just
  quietly lies. Both directions are pinned by `BackupCodecTest`.
- **Every top-level key this codec does not model is carried opaquely** —
  anything outside `v`, `clients`, `recipes`, `meals`, `routines`,
  `sessions`, `roadPicks`, `sentPlans`, `shoppingItems` and `shoppingNotes` (`ENVELOPE_KEYS`): the web build's `plans`/`workouts`/`settings`,
  and anything a newer Coach iOS file adds. Preservation is by *exclusion*,
  not by an enumerated list: a list only protects the keys someone remembered
  to add to it, and a `programs` array from a future iOS build would be read,
  dropped, and then written away permanently by the next Save Backup.
  `PreservedLibraryStore` merges over the union of both sides' keys for the
  same reason. `v` is still written as 2 — echoing back an unknown version
  would claim a compatibility this codec does not have.
- **The preserved-library cache is written atomically and its corruption is
  visible.** `PreservedLibraryStore.load` *throws* on an unreadable cache
  rather than returning null, because "no library" and "the library is on disk
  but unreadable" have opposite correct responses: the first exports a file
  with no library keys, the second must refuse to export at all. That file
  holds the one thing this app cannot regenerate.
- **The library is modelled now, and still lossless.** Coach Android has
  Cook (`data/Cook.kt`, `CookRepository`) and Train (`data/Train.kt`,
  `TrainRepository`), so `recipes`, `meals`, `routines` and `sessions` decode
  into models. Being modelled is not permission to be lossy: `recipeFromJson`
  and `plannedMealFromJson` keep every key they have no field for
  (`unknownKeys`, `nutritionUnknownKeys`) and write it back, the same
  preservation-by-exclusion rule one layer down. A v1 backup file (no library
  at all) must round-trip to "no library keys," not "library deleted." Clients
  themselves restore by full **replace** (`ClientRepository.replaceAll`) —
  deliberately inconsistent with the library, matching iOS's own split between
  "the roster is replaced" and "the library is never destroyed by an older
  file."

## Saturated fat, sugar and sodium

Tracked and shown, **never targeted**: no goal, no bar, no colour. Spec:
SHARE-FORMAT "Saturated fat, sugar and sodium" (`fx`, `fe`), PLAN-FORMAT `ux`,
BACKUP-FORMAT `nutritionPerServing`. Kit 1.4.0 decodes the wire.

- **Import.** A day's `fx` is stored as `TrainingDay.nutrientTotals`
  (`DayNutrientTotals`) exactly as sent — never re-added from the foods. `fe`
  is per serving on the wire and **as eaten in the store**, multiplied by
  servings like the macros beside it (see "Per-serving on the wire" above).
  Null stays null: an unrecorded value is never zero, and a totals object with
  nothing known is stored as no totals. Days are replaced whole, so a resend
  without `fx` clears the day's totals.
- **Display** (`ui/NutrientDisplay.kt`, pure and tested). A day's line says its
  coverage when partial — "Sodium 1,840 mg · from 3 of 5 foods" — because a
  partial total is a floor, not a day. The 7-day and 4-week averages
  (`Stats.nutrientAverages`) count only days that recorded each nutrient and
  always say how many days, and how many of those were partial.
- **Recipes.** The three are `RecipeNutrition.saturatedFatG` / `sugarG` /
  `sodiumMg`. Earlier builds kept them in `nutritionUnknownKeys`; they are
  promoted on read, and a non-numeric value stays in the bag rather than being
  dropped. A recipe can hold them with **no macros entered** — the five macros
  are then placeholder zeros, the shape iOS's `NutritionFacts` has, and
  `RecipeNutrition.hasMacros` is false: the editor reopens them blank and
  `CookPlanEncoder` omits `u` (never zeros) while still sending `ux`.
- **`ux`** is built with the kit's `ShareNutrients.itemRow`: per serving,
  grams to one decimal and sodium whole (half-up), only trailing nulls
  trimmed, omitted when none is known. Coach web's `encodePlan` does not write
  `ux` yet; the spec is the authority, not that encoder.

**Backup field names — Coach iOS must match these exactly.** They are the
client-file names too, since the backup reuses `TrainingDay.toJson`:

```jsonc
// on a day (clients[].days[]), omitted when nothing was recorded
"nutrientTotals": { "saturatedFatG": 21.5, "sugarG": null, "sodiumMg": 2310,
                    "foods": 6, "withSaturatedFat": 4, "withSugar": 0, "withSodium": 6 }
// on a food (clients[].days[].foodEntries[]), AS EATEN, each key omitted when unknown
"saturatedFatG": 3.1, "sugarG": 2, "sodiumMg": 540
```

and on a recipe's `nutritionPerServing` / a meal's `snapshotNutrition`,
`saturatedFatG`, `sugarG`, `sodiumMg` per serving, omitted when unknown. Older
files without any of these load with them unknown.

## Per-limb sets: left, right, and both

A set may name a limb. **Null is both**, which is what every set written before this means and what
every set of a two-sided lift means now, so absence is never guessed at and a side is never inferred
from an exercise's name. Spec: SHARE-FORMAT "flags" and "The imbalance figure", BACKUP-FORMAT
`side`, and LIFT web's `lift/sides.js`, which is the canonical rule all four apps port.

- **The wire is the kit's, not this app's.** Kit 1.5.0 reads the set tuple's flags bits 1-2 into
  `ShareSet.side`; Coach maps it to its own `SetSide` in `ShareLinkImporter` and never touches a
  bit. If that ever changes, **mask, never compare**: `flags == 1` was a correct warmup test while
  warmup was the only bit and calls a left-side warmup (`3`) a working set today. Bits 1-2 holding
  `3` reads as both, not as a side a decoder invented, and `0`..`5` are all legal from some encoder
  (LIFT Android has no warmup flag and writes only `0`, `2`, `4`). `PerLimbSetsTest` pins every
  value against hand-built raw payloads rather than this app's own encoder.
- **The backup is a named field**, `"side": "left" | "right"`, **omitted when both** -- not
  `"both"`, not null. A roster with no per-limb sets therefore writes the file it always wrote, and
  an unrecognised string restores as both rather than failing the import, the leniency
  BACKUP-FORMAT asks for everywhere. Coach iOS must match this spelling exactly.
- **Side is in the grouping key.** `Stats.liftKey` is `"name|equipment|side"` (empty for both), for
  the same reason equipment joined it: reading the bits and then charting as before gives a *worse*
  chart than ignoring them, because the two limbs are now genuinely interleaved and the line
  zig-zags set for set. `Stats.matchKey` is the first two thirds -- one lift, whichever limbs.
- **`SideBalance` is a port of `sides.js`, function for function** (by way of LIFT Android's own
  `SideBalance.kt`), and a port rather than a second opinion on purpose: four apps printing
  different percentages from one log is worse than any of them printing a slightly better number.
  Mean of each side's last three sessions, three a side for a figure, four for a trend, half a
  percentage point of movement before the gap has done anything. If the rule changes it changes in
  `sides.js` first and is ported again. `SideBalanceTest` carries LIFT Android's cases.
- **The wording is Coach web's `imbalanceLines`, word for word** -- `Right ahead by 5.3%` over
  `Mean estimated 1RM of the last 3 sessions each · gap closing`, `Sides level` when they match,
  and `—` over `Needs 3 sessions a side · 2 left, 2 right so far` below the threshold. It lives in
  `ClientDisplay.imbalanceLines`, not on `SideImbalance`: three Coach builds printing different
  *sentences* from one log is the same failure as printing different numbers. One decimal, trailing
  `.0` dropped -- `5%`, never `5.0%` -- which is what the browser's
  `Math.round(percent * 1000) / 10` prints.
- **The figure appears only when both limbs exist** (`LiftProgression.hasBothLimbs`, web's
  `if (left && right)`). A client who has only ever logged one limb gets a named series and no
  figure -- no standing reminder of a limb they never said they were training. "Needs 3 sessions a
  side" is for a client who trains both and is short on one.
- **The series are web's `splitSessions`: left, right, then the unmarked sets**, and the unmarked
  ones are *drawn*, not dropped -- muted beside a limb, the ordinary accent when they are the only
  line (`seriesColour`). `LiftProgression.sided` decides whether the lines are named at all. A
  series with fewer than two points is left off the chart and the legend, because one point is not
  a trend -- but it still counts in the session counts, because the client did train it.
- **Every e1RM series is one point per day**, the day's best working set (`Stats.perLiftE1rm`) --
  including a two-sided lift's, which did once plot every set. A point on a chart and a "session"
  in the imbalance rule have to be the same thing, and the same lift must not change shape
  depending on whether its client happens to log limbs. `Stats.sideSessions` reads straight off
  that series, so the number under a chart and the chart itself cannot disagree.
- **Tracked and shown, never targeted**, the discipline saturated fat, sugar and sodium are held
  to: no threshold, no colour, no advice. The line states the gap and its direction and stops.
- **Volume, set counts and the weekly summary count both sides**, unchanged -- they only ever
  needed weight and reps, which is why a Coach build predating the bits decodes them correctly and
  only the chart was wrong.
- **A coach's prescription can carry sides too** -- see "Per-side prescriptions" below.

## Per-side prescriptions

A routine's exercise can be **each side** (`RoutineExercise.eachSide`: every set done on both
sides, so "3 x 8 each side" stays three sets) and a set can name **one side**
(`PrescribedSet.side`, done on that side once -- an extra set on the left, rehab side only).
PLAN-FORMAT "Sides"; spec `dugcanlift-wip-backups/coach-per-side-prescriptions-spec.md`. The rules
are `PrescriptionSides`, a port of Coach web's `coach/prescriptions.js` -- change them there first.

- **The editor** (`RoutineEditor`): under the text box, each exercise shows what it asks for
  (`3 × 30 × 8 each side + 1 L`), an "Each side" toggle, and -- once each side, once a set names a
  side, or after "Set a side" -- a row per set reading `30 × 8 L` with Both / L / R. A bench press
  looks as it always did. The box cannot hold sides, so `RoutineEditing` keeps them beside it,
  keyed `name|equipment#occurrence`, and puts them back on save.
- **"Each side" starts ticked by LIFT's unilateral-name guess** (the same term list as LIFT
  Android's `PerSideLogging` and both `sides.js`), and the coach's own answer is remembered per lift
  (`coach_settings`, `each_side|name|equipment`) and wins from then on. A saved exercise keeps what
  it stored; no guess touches it. A named set on a two-sided lift is allowed: it means a single-arm
  variation of that set.
- **The backup is Coach web's and Coach iOS's spelling**: `eachSide: true` on an exercise, omitted
  when false; `side: "left" | "right"` on a set, omitted when both. A routine without sides writes
  the object it always did; an unknown side string reads as both and is not written back.
- **The wire is `TrainPlanEncoder`**: `b: 1` (never `0`) and a sixth tuple position with the flags
  bits (`2` left, `4` right); a both-sides set writes no sixth position, and only trailing nulls are
  trimmed. Train's Send calls it (see "Sending a week from Train"), and it is checked against
  `fixtures/web-plan-per-side.txt` and `fixtures/web-plan-link.txt` (both written by Coach web's own
  encoder -- never regenerate them) and read back through the kit's `PlanLinkCodec`, the decoder
  LIFT Android ships. Pounds on the wire, rounded to six places only to drop kilogram round-trip
  noise.
- Tracked and prescribed, never judged: nothing comments on an extra left set.

## Set types: supersets, drop sets, rest-pause

A routine's exercises can be **grouped** (`RoutineExercise.group`: adjacent exercises sharing a
positive number are done round by round -- two a superset, three or more a circuit) and a set can
have a **kind** (`PrescribedSet.kind`: `SetKind.DROP`, no rest before it, or `REST_PAUSE`, a short
pause). PLAN-FORMAT "Set types"; spec `LIFT/docs/superpowers/specs/2026-10-28-set-types-design.md`.
The rules are `PrescriptionTypes`, a port of Coach web's `coach/prescriptions.js` -- change them
there first.

- **Adjacency makes a group, not the number.** `PrescriptionTypes.runs` turns stored numbers into the
  wire's: runs of two or more renumbered 1, 2, 3... in order, everything else null, so a group of
  one is no group. Storage holds groups that way too: `routineFromJson`, `Routine.toJson` and
  `RoutineEditing.apply` all regroup, so a line moved away from its partner leaves nothing behind.
- **The first set of an exercise is always straight** -- there is nothing before it to drop from.
  It is dropped on read (`routineExerciseFromJson`), on write (`RoutineExercise.toJson`), on the
  wire (`TrainPlanEncoder.exerciseWire`) and in the editor (`RoutineEditing.apply`).
- **The editor**: "Superset with next" beside "Each side" on every exercise but the last (joining
  onto a superset makes a circuit, joining two groups makes one; tapping again splits, keeping the
  exercises before the split grouped); a "Superset A · A1" / "Circuit A · A1" line over a grouped
  exercise and "A1 Bench Press" in the routine list; and a Straight / Drop / Rest-pause control on
  every set but the first, out of sight until a set has a kind or the coach taps "Drop /
  rest-pause". The box holds none of it, so `RoutineEditing.ExerciseSides` carries `group`,
  `kinds` and `askedKinds` beside the sides, under the same keys.
- **The text is Coach web's**: the side, then the kind -- `30 × 12 L drop`, `65 × 4 rest-pause`.
- **The backup is Coach web's and Coach iOS's spelling**: `group: <positive integer>` on an
  exercise and `kind: "drop" | "restPause"` on a set, each omitted otherwise, read leniently (a
  string, fraction, zero or boolean `group` is none; `"straight"` or junk is straight) and not
  written back when junk.
- **The wire is `TrainPlanEncoder`**: `g` only on a run of two or more (key order `n q b g s c`);
  the kind in flags bits 3-4, OR'd with the side (drop 8, rest-pause 16, left drop 10). A straight
  both-sides set writes no sixth position, so a plan without types is byte for byte what main
  wrote -- `SetTypesTest` pins that against a frozen copy of the old encoder. **Read the kind only
  through `PrescriptionTypes.kindFromFlags`, masked.** Checked against
  `fixtures/web-plan-set-types.txt` (Coach web's own encoder; never regenerate it): Coach Android
  builds the same templates and must write the same payload, less web's empty `r`/`m`.
- The kit's `PlanLinkCodec` (LIFT Android's decoder) knows neither `g` nor bits 3-4 and reads the
  fixture's sides correctly through them -- the "old decoder" check. `PlanLog` (the Booked card)
  masks sides the same way and counts sets, so a set type changes no count there.

## Tape measurements

A client's tape measurements arrive on the day they were taken, as a day's `tm` (SHARE-FORMAT "Tape
measurements"; spec: LIFT superproject
`docs/superpowers/specs/2026-12-02-train-from-alpha-progression-design.md`, item 25). The kit reads
`tm` (`ShareDay.tape`, `TapeSite`) leniently: a `tm` that is not an object, a code it does not know,
or a value that is not a finite number above 0 drops only itself, and the rest of the day stays.
`data/Tape.kt` is a port of Coach web's `coach/tape.js`.

- **Inches, always, as sent.** `TrainingDay.tape` holds what the wire said; a kilogram client reads
  centimeters to one decimal, trimmed ("78 cm"), at the point of display and nowhere else -- the
  rule weights follow.
- **A day holding only `tm` is still a day**, and days are replaced whole, so a reading the client
  deleted goes with its day. It is not a session (the Session Log lists sets and outdoor days) and
  not food. It does count as the client reporting in for the roster's "days since", as a
  bodyweight-only day already does here and on Coach iPhone (Doug's call, 2026-09-13); Coach web's
  `lastLogged` counts neither.
- **In a backup** a day carries `tape`, the backup's site names (`waist`, `leftArm`, ...) to inches,
  omitted when none, never `{}` (BACKUP-FORMAT "The Coach backup's tape"). Read as leniently as the
  wire; a file written before tape restores unchanged.
- **The card** is "Tape measurements", beside Bodyweight, only when a day has tape: one line per site
  measured, in site order, `Waist 32.5 in · Nov 28 (33.5 in · Nov 3)` -- the latest, and the earliest
  in the log beside it. **Shown, never graded**: plain text, no color, no arrow, no "lost", no roster
  column. `TapeTest` checks the words and scans the card's and the roster's source for all of that.
- `tape-share-link.txt` / `tape-share-expected.json` were written by LIFT web's encoder and copied
  from Coach web unchanged; `tape-sites.json` is the kit's, pinned by its `.sha256`. Never regenerate
  them.

## Effort as RIR

Connect → Training → "Show effort as RIR", off by default (spec item 27), stored per device in
`EffortStore` (`coach_settings`, `effort`), not in the backup. The footer is Coach web's sentence.
Every place Coach prints effort goes through the kit's `Effort`: a logged set's `@ RPE 8` becomes
`@ RIR 2` (`formatSetLine`), and a prescription's or a Booked row's `@8` becomes `RIR 2`
(`PrescriptionSides`, `PlanLog`, the printout). An RPE outside 0 to 10 keeps its RPE text. **Only
the words change**: storage, the backup, every link and every encoder stay RPE, and
`EffortDisplayTest` fails if an encoder, the backup or the importer so much as names `Effort`.
Coach Android's template editor has no RPE field (a routine is typed as text), so there is no
typed-RIR path to convert. `effort-cases.json` is the kit's, pinned by its `.sha256`.

## The recipe catalogue

Cook's new-recipe editor offers **From the catalogue** beside "Paste a recipe"
(only while the form is untouched): 622 bundled recipes a coach can browse,
search and copy into the library. A port of Coach iOS's `RecipeCatalogView`,
wording and all; the rules are `data/RecipeCatalog.kt`, the screen
`ui/RecipeCatalogDialog.kt`, and `RecipeCatalogTest` pins both.

- **The data is `app/src/main/assets/recipes.json`**, the kit's export of the
  `recipes.db` the iPhones read (`dugcanlift-kit/Tools/export_recipes_json.py`),
  with `recipes.sha256` beside it. Copy both from `dugcanlift-kit/data/`
  together, byte for byte; never edit either here or write the hash by hand.
  `RecipeCatalogTest` hashes the bundled bytes, as `RoadPicksTest` does for
  `road-food.json`.
- **Nothing is re-costed.** A copy takes the file's macros exactly.
- **A null `servings` is a source that stated no yield**: the stepper (1-48,
  default 4) shows for every such recipe, macros or not, and its count is the
  copy's yield. Where the row carries whole-dish totals, per serving is the totals
  divided by it, **stored as the raw quotient** (149.68333...). A stated yield
  uses the `*PerServing` figures and ignores the stepper.
- **Whole numbers on screen round half away from zero** (`RecipeCatalog.whole`),
  never truncate: Beef Pot Pie at 4 servings is 225 kcal. Display only.
- The four rules above (all 622, rounding, stepper, raw quotient) are shared by
  every Coach build as of 2026-10-28; change them everywhere or nowhere.
- **Search is iOS's FTS5 match, approximated in memory**: every word must begin
  a word of the name, summary or country (not category), case and accents
  ignored, two characters at least, 40 results; ranked name matches first, then
  the shorter name. No Porter stemming. Before typing, **all 622** by name in
  a lazy list.
- **A copy is an ordinary recipe** saved by the editor's own Save. Ingredient
  lines go in raw. The credit and the costing note ride in `Recipe.unknownKeys`
  under BACKUP-FORMAT's recipe names (`sourceAuthor`, `sourceUrl`,
  `sourceTranscript`, `prepMinutes`, `cookMinutes`), because `Recipe` has no
  fields for them; Coach iOS's backup ignores those keys.
- **Attribution does not travel on the plan wire**, on either build: PLAN-FORMAT
  has no field for it, so a CC BY-SA recipe sent to a client arrives uncredited.
  That is an open wire-format question; do not patch it here.

## Recipes sent from the browser

The "Send to Coach" bookmarklet reads a recipe page's schema.org JSON-LD in the
browser and opens `dugcanliftcoach://recipe#r1…` -- the scheme Coach iPhone
owns -- carrying the page address and the raw blocks. **The contract is the
kit's `dugcanlift-kit/bookmarklet/README.md`**, its "Rules every build follows"
binding: review then save, never fetch. `data/RecipeLink.kt` is a port of the
kit's `recipe-link.mjs`, refusal for refusal, checked against its fixture pair
(`fixtures/recipe-link.txt`, `recipe-link-expected.json` -- never regenerate
them); the blocks go to the kit's `RecipeJsonLd` and open Cook's own recipe
editor, filled (`RecipeLinkImport`). Nothing saves until Save; a page with no
yield leaves Serves blank and Save waits for it. The page address is the
recipe's `sourceUrl`. `inboundLink` is the one place a log link and a recipe
link are told apart (a log fragment starts `1z`/`1u`, a recipe one `r1`). Cook
offers the bookmarklet as "Send recipes from your browser":
`assets/bookmarklets.json` and `bookmarklets.sha256` are the kit's bytes,
copied together and pinned by `BookmarkletsTest`. The wording is shared with
every build; change it everywhere or nowhere.

## Sending a week from Train

Train's Schedule shows one client's week -- seven days from a start the coach moves with
Earlier/Later, `PlanWeek`, Coach iOS's own -- and sends it: `TrainPlanSend.build` picks what goes
and `TrainPlanEncoder.encode` writes it, `PlanEnvelope` wraps it, and the screen hands the link to
the system chooser as a plain-text `ACTION_SEND`, the mechanism Cook's Send already used.

- **One client, one week, training only.** Three rules and the other two builds disagree about two
  of them, so they are choices, not accidents. Coach web's `encodePlan` sends *every* session and
  meal a client has, from either screen, in one link; Coach iOS sends the week on screen, training
  from Train and food from Cook. Android follows iOS: each screen sends what it shows, the coach
  can see the whole of it before they send it, and Cook's Send is left exactly as it was rather
  than gaining a silent second payload. Both Sends *file* what they sent, though -- see "What you
  booked, and what they logged".
- **Only the routines that week books are inlined**, and a booking whose routine is gone is
  dropped, never pointed at whichever template happens to sit at that index -- `x` indexes into
  `w`. The day says "Removed workout" (iOS's name) and the note counts them, Coach web's warning in
  the same place.
- **Nothing bookable means no button**, not a button that ships an import prompt offering nothing.
  The note then says so.
- **The note is Coach web's `updateTrainPlanSize`**: what the link contains and about how much
  email it is, and over `PlanEnvelope.RISKY_LINK_LENGTH` (16,000 characters, PLAN-FORMAT "Size")
  that some mail apps will break it. It is measured on the finished link, after DEFLATE.
- **`TrainPlanSend` is a plain value with no Compose in it**, for the reason `RosterLoader` is one:
  there is no Compose harness here, and what a coach ships to a client is not a thing to leave in a
  lambda. The screen computes it into `remember`, keyed on the client, the week and the library's
  revision, so the button, the note and the tap cannot read three different answers.
- **Kilograms out, pounds on the wire.** `TrainPlanEncoder.kgToLb` does it and
  `TrainPlanSendTest` pins 100 kg leaving as 220.46 lb, in the decoded payload and in the raw
  tuple. Nothing fails when the conversion goes missing; the client just trains 2.2x wrong.
- **A Send files what it sent** (`SentPlan`, see "What you booked, and what they logged"): the
  link is built fresh on every render, so a routine edited tomorrow would otherwise leave the store
  no longer saying what the client got. `TrainPlanEncoder.payload` is the split that lets the link
  and the record be one encode.
- Booking used to be "today or nowhere" -- every session landed on `DayKey.today()`. The week is
  what made a Send mean anything.

### A week can be printed

"Print or save as PDF", under Send, lays the week out on US Letter pages and opens the system print
dialog, whose destinations always include every printer and "Save as PDF". Coach iOS writes the
same PDF and opens the share sheet, where Print and Save to Files are always offered; Android's
share sheet has neither unless some app claims a PDF, so the print dialog is the one place that
reaches both on every device. It shows for any booking in the week, a removed one included.

- **The lines are Coach iOS's `PlanPrintout`, line for line, and Coach web prints the same**: the
  client's name; "Week of Mon, Oct 26", with " · from <coach>" only when Connect has a name; then
  each day with a booking, in order, headed the same way; each booking's routine name ("Removed
  workout" when its template is gone, with nothing under it); one line an exercise,
  "Back Squat (Barbell): 3 × 100 × 5", read by `PrescriptionSides.summary` exactly as the workout
  cards read it (kilograms, as this app stores them); and the exercise's note under it. A week with
  nothing booked says "Nothing is booked this week." Change these lines in all three builds or in
  none.
- **`PlanPrintout` is a value with no Android in it**, and so is the page: `data/TextPrint.kt`'s
  `paginate` (which `PlanPrintout.paginate` now calls) puts a block that does not fit on a new
  page. Every Coach printout -- the week, a recipe, a dough -- goes through it and through
  `ui/TextPrintDocument.kt`, which only measures with `StaticLayout` and draws with `PdfDocument`,
  which Robolectric cannot run natively -- check a change there on a device. `PlanPrintoutTest`
  pins the week's lines and that 80 exercises run onto a second page; `TextPrintTest` that a long
  recipe does, with no line lost.
- **Dates are the reader's locale**, from `getBestDateTimePattern(locale, "EEEdMMM")`;
  `PlanPrintoutDocumentTest` checks what en-US gets so the pinned words are real ones.
- **Printing records nothing.** No `SentPlan` row: a printout is not a plan the client's app
  received.

## Dough, recipe search, and a recipe as text

Spec: LIFT superproject `docs/superpowers/specs/2026-11-13-dough-and-shopping-list-design.md`
sections 2 and 3 and the plan beside it (Phase A). Coach web's `coach/dough.js` and its Dough
section in `app.js` are the sibling build this matches in behavior and wording.

- **Cook -> Dough, after Road** (`ui/DoughSection.kt`): baker's percentages for pizza and bread.
  The maths, the style table and every string -- the table, the summary, the shared text, the
  saved lines and steps -- are the kit's `DoughFormula` / `DoughStyles` (1.12.0), checked here
  against `fixtures/dough-cases.json`, a copy of `dugcanlift-kit/data/`'s file pinned by its
  `.sha256` (`DoughSaveTest`). Copy both over together; never regenerate them.
- **The form's rules are `DoughForm`** (`data/DoughSave.kt`), a value with no Compose in it: a
  style resets pieces, weight, size and percentages and keeps the yeast and fermentation; a new
  yeast type or fermentation keeps edited water, salt, oil and sugar and converts the style's yeast
  again; a blank, junk or negative percentage reads as 0; typing a weight unpicks the size. State is
  in memory only, from Neapolitan's defaults. The piece weight is held in grams and shown in the
  recipe editor's own `recipeWeightUnit` preference; switching converts through grams. The dough
  converts ounces with the kit's 28.349523125 g -- `RecipeWeightUnit` still has its own 28.3495 for
  the editor's dish weight, a display-only difference of under 0.0001%.
- **Save as recipe is `DoughSave`**: an ordinary recipe written by `CookRepository.upsertRecipe`,
  its lines through `editorLines`, the function the editor's own Save uses -- grams, no grouping,
  so `IngredientParser` reads back the table's grams in any locale (`DoughSaveTest` runs en-US and
  de-DE). No nutrition; the editor opens on it so the coach can cost it.
- **Search** sits over the recipe list: a substring of the title or any ingredient line, any case
  (`RecipeSearch`). Nothing is stored; changing section clears it.
- **Share and Print on every recipe card**, through the kit's `RecipeText`: Share is a plain-text
  `ACTION_SEND`, Print the system print dialog. Dough has the same two over `DoughFormula.text`.
  Neither is a send and nothing is recorded.
- **Five tabs do not fit a phone**, so below `AdaptiveLayout.sectionTabsScroll` (96 dp a tab) Cook's
  tab row scrolls; from a tablet's width it is the fixed row it always was.
- **The shopping list prints amounts with the kit's `ShoppingAmountFormat`** since Phase B (see
  the next section): two decimals, units sorted, and a line that never parsed in its own words.

## The shopping list you can write on

Spec: the same design, section 1 and "Storage"; the plan's Phase B and its **"Shared details,
settled 2026-11-30"**, which fix the words, the backup shape, the tick keys and the order for all six
Cook builds. The rules are `data/ShoppingAdded.kt`, values with no Compose in them, pinned by
`ShoppingListTest` (whose test names are the plan's, so the six suites read side by side). Coach has
no Scan.

- **One list per client** (Cook -> Shopping, with its own "Shopping for" chips on the same
  `planClientId` as Plan and Road): the week's derived lines (`CoachShoppingList.build`) and the
  client's added items, sorted by lowercased name, a derived line before an added one of the same
  name, added ones by `addedAt`. An added item is just text and an optional note, and is **not
  week-scoped**: it stays until removed (Remove, or a swipe) or ticked and cleared.
- **Ticks are per client** and keyed by the derived line's `ShoppingLine.key` (lowercased, trimmed
  name) or `added:<lowercase id>`, so an added "oats" never ticks the planned oats. **Clear ticks**
  is the selected client's only: it unticks everything and deletes their ticked added items, with
  the footnote "Ticked items you added are removed." Coach Android had no ticks before this.
- **A note** on a derived line is keyed as its tick is; it is hidden, never deleted, while the plan
  does not make the line. A note on an added line is part of the item. An empty note removes it.
- **"Add ingredients to the list"** on every recipe card: a stepper from the recipe's servings, by
  0.5, never below 0.5, then Add, to the plan's client (chips in the dialog when none is picked; the
  action is off with "Add a client first." when there are no clients). It uses
  `CoachShoppingList.build(recipe, servings)`, **the same aggregate the plan's list uses** (a port of
  the iOS kit's `ShoppingList.aggregate`), and stores each line as `addedItemText`: "chicken thigh,
  600 g", the name alone with no amounts. Adding twice adds twice.
- **Share and Print** write the kit's `ShoppingListText`, ungrouped, in the screen's order, with
  notes; the screen line is the same text without its box (`ShownShoppingLine.text`). **An
  unparsed line reads once** (kit 1.12.1): unparsed text whose trimmed, case-insensitive value is
  the line's own name is left out, so a line that never parsed reads "salt to taste", not "salt to
  taste, salt to taste", and "1 tbsp olive oil" plus a bare "olive oil" reads "olive oil, 1 tbsp".
  The kit does it for the shared text; this app owns the screen line and `addedItemText`, and both
  go through `CoachShoppingList.unparsedBesidesName`, so the list and an added item never read
  differently (`anUnparsedLineReadsOnce`). **Nothing here reaches the plan link**
  (`planLinkByteIdenticalWithNotesAndItems`).
- **Storage is the cook library file**: `shoppingItems`, `shoppingNotes` and `shoppingTicks`, flat
  arrays whose rows name their `clientId`, each left out when empty, so an older file loads
  unchanged. `CookRepository.save(recipes, meals)` keeps whatever list is on disk; edits go through
  `updateShopping`, which refuses an unreadable file as every other write does.
- **The backup** has top-level `shoppingItems: [{id, text, note?, addedAt, clientId}]` (epoch ms)
  and `shoppingNotes: [{key, text, clientId}]`, omitted when empty; ticks are not backed up. Ids are
  written lowercase and read case-insensitively; a row with no id, blank text or no client is
  skipped; a missing `addedAt` reads as the restore's time. A restore **merges** (items by id, notes
  by `(key, clientId)`, this device's copy winning, an older file deleting nothing) and then, since
  the roster was replaced, sweeps items, notes and ticks whose client is not on the device and
  `added:` ticks whose item is gone. Both keys are in `ENVELOPE_KEYS`.
- **A client removal takes their items, notes and ticks** in the same write as their meals. The
  confirmation sentence does not change.

## Day totals in the plan

Spec: LIFT superproject `docs/superpowers/specs/2026-11-30-plan-day-totals-design.md`. Each day card
in Cook -> Plan shows, under its date, two lines in the secondary text style (`bodySmall`,
`onSurfaceVariant`, wrapped, never cut short) -- "1640 of 1748 kcal · from 3 of 4 meals" and
"Protein 120 of 160 g · Carbs 150 of 167 g · Fat 55 of 49 g" -- or nothing.

- **The words, sums and rounding are the kit's `PlanDayTotals`** (1.13.0): a meal without
  nutrition, or with the all-zero "macros not set" shape, is left out and counted in "from N of M
  meals", never added as zero; each number is rounded once, last, half-up, with no grouping.
  `fixtures/plan-day-totals-cases.json` is the kit's file, pinned by its `.sha256`
  (`CookDayTotalsTest`); copy both over together, never regenerate them.
- **What goes in is `data/CookDayTotals.kt`**, values with no Compose in it. A meal's figures are
  its recipe's **current** per-serving nutrition times the meal's servings -- the `u` and `q`
  `CookPlanEncoder` sends, so the day reads what the client's LIFT will show -- never the
  booking's snapshot. A meal whose recipe is gone has no nutrition.
- **The goal is the selected plan client's own** `Client.goal`, from their link. None, or one whose
  calories are 0, reads totals only. Measuring against a goal the client set is allowed; there is
  no colour, bar, score or "over budget", and nothing is graded.
- **Nothing is stored and the plan link does not change** (`planLinkIsByteIdenticalAndNothingIsStored`).

## Photos, Cook mode, aisles and tags (ReciMe)

Spec: LIFT superproject `docs/superpowers/specs/2026-11-11-recipe-features-from-recime-design.md`;
the execution plan `2026-11-30-recime-features.md` and its "Shared details", which fix the words for
all six Cook builds. The rules are the kit's (`liftcore` 1.14.0: `ShoppingAisle`, `CookMode`,
`RecipeTags`, `PhotoRecipeText`; `liftocr` 1.14.0: `TesseractRecipeReader`); this app adds screens
and the places that feed them.

- **Aisles.** `ShoppingLine.aisle` is stamped in `CoachShoppingList.aggregate` from the line's key
  by `ShoppingAisle.of`, given each contributing unit, so a can, jar or tin on any ingredient makes
  the line Canned & jarred; a line with no parsed item is Other. An added line's aisle is
  `ShoppingAisle.ofAddedText(text)`. **Nothing is stored**: the aisle is derived each time
  (`ShownShoppingLine.aisle`), so the kit's table can improve with no migration. "Other is fine, a
  wrong aisle is not." **Group by aisle** is the `cook` preferences' `shoppingGroupByAisle`, on by
  default, per device, never in a backup. `CoachShopping.sections` is the one place lines are
  grouped: one section per non-empty aisle in the kit's order, each keeping the list's own order.
  Share and Print follow the switch (`CoachShopping.text(lines, grouped)`). Ticks, notes, swipe and
  Remove, Clear ticks and Add ingredients are unchanged, and ticks stay per client
  (`ShoppingAisleLineTest`).
- **Cook mode** (`ui/CookModeScreen.kt`): **Cook** on every recipe card opens a full-screen dialog,
  one step a page (swipe, or Back and Next; Next stops at the last step), Ingredients in a sheet
  scaled by a stepper (by 1, floor 1, from the recipe's servings, 0 or missing as 1). Numbers in a
  step never scale. No steps: "This recipe has no steps yet." and Edit. **The screen is held while
  Cook mode is open and in front** (`keepScreenOn` on the dialog's view) and let go on close and on
  pause; `CookModeHold` holds that rule and is the only writer -- Coach has no other screen hold.
- **Tags** live on this app's own recipe record (`Recipe.tags`, JSON `tags`, omitted when empty,
  read with `RecipeTags.lenient`); never on a kit model, never in a plan link, a total or the
  shopping list (`aTagNeverReachesAPlanLink`). The editor's Tags field stops at 40 characters
  (`RecipeTags.EDITOR_MAX_LENGTH`); the rule never cuts, so a long tag from a backup is kept whole.
  The recipe list's chips (All, then most-used first) narrow the list **with** the search
  (`recipesShown`); a chip whose last recipe went falls back to All. **A restore unions tags**
  (`withLocalTags`): a recipe this device already has keeps its tags and gains the file's, ignoring
  case -- even though the recipes themselves still restore by replace. Coach iPhone and web files
  carry the same key. Deleting a recipe deletes its tags with it.
- **Import from a photo** sits beside "Paste a recipe" on a new recipe: the system Photo Picker
  (images, up to four, **no permission**), read on the device by `liftocr` (Tesseract4Android with
  the `eng` fast data in that module, no ML Kit, no Play services), joined by `PhotoRecipeText`, and
  put in the paste box as a paste is. `PhotoImport` (`ui/`) is the state: "Reading the photo…",
  "Check the numbers. A photo can misread them." under the box, or "Couldn't read any text in that
  photo. Try a clearer or closer one." A picture is never stored, backed up or sent; nothing is
  saved until Read it and Save. **Every CPU type ships it** -- the per-CPU splits' four ABIs and the
  universal APK -- so x86 Chromebooks keep the app (Doug, 2026-12-03, as on LIFT). No
  `ndk { abiFilters }` anywhere: beside the splits AGP still builds the x86 APKs but strips x86 from
  the universal APK, the one the website links to (`everyCpuTypeShipsPhotoImport`). `PermissionsPinTest`
  and `NoAppConnection` pass unchanged with `liftocr` linked. Tesseract4Android resolves from
  JitPack (its publisher's only repository), which this build already reads.

## Cook week tools: Fill this week, Move, Add all, Duplicate

Spec: LIFT superproject `docs/superpowers/specs/2026-12-02-cook-fill-week-drag-collections-duplicate-design.md`
(items 19, 20, 30, 31) and the plan beside it. The words are the spec's, shared by all six Cook
builds; change them everywhere or nowhere. Nothing here reaches a plan link, a backup or a format.

- **Fill this week** (`data/FillWeekInput.kt`, `ui/FillWeekDialog.kt`) aims at the **selected plan
  client's own goal** -- the one day totals read against -- and grades nothing: the search and its
  summary lines are the kit's `FillWeek` (1.15.0), checked against `fixtures/fill-week-cases.json`
  (the kit's bytes with its `.sha256`; never regenerate). Only this client's meals in the shown week
  go in, each read as day totals read it (the recipe's current figures times servings); a recipe
  without macros is counted and never picked; days before today are skipped. No goal (or 0
  calories) disables the button with "<name> hasn't sent a goal, so there is nothing to aim at."
  The review shows the kit's day lines over planned plus suggested meals, and **nothing is booked
  until "Add N meals to the plan"**, one write (`CookRepository.addMeals`). Back and Cancel write
  nothing; there is no undo. The slots are `fillWeekSlots` in the `cook` preferences, per device.
- **Move** beside Remove on every planned meal: a Day and Meal dialog, Move off until one changes,
  and a long press on the meal's name drags it (`dragAndDropSource`, local only, its id under
  `application/x-dugcanlift-meal`) onto any slot of the shown week, outlined in the accent.
  `CookPlanWeek.move` changes only day and meal (id, servings, snapshot and `clientId` stay); its
  own slot is no move and writes nothing; an occupied slot gains it beside. TalkBack hears "Moved
  Turkey chili to Dec 8, dinner." -- the day as the plan labels it.
- **Add all to the list**: a collection is a tag. Under a selected chip, every recipe shown (chip
  and search both apply) with the Add ingredients stepper, one aggregate
  (`CoachShoppingList.build(portions)`, the plan's own), stored as added lines that never merge; to
  the plan's client, off with "Add a client first." with none.
- **Duplicate** on every recipe card (beside Share) and routine card (after Edit): a new id and
  the kit's `CopyName.next` ("Push A copy", "Push A copy 2"), every other field copied -- tags,
  `unknownKeys` and `nutritionUnknownKeys` as **new** objects, each side, sides, groups and kinds
  (fields here, so nothing to re-key) -- saved at once, then the editor opens; Cancel keeps it. No
  meal, session, shopping line or sent plan is copied. `RecipeDuplicateTest` fails on a `Recipe`
  field it does not name.
- `CookWeekToolsFlowTest` (Robolectric Compose) moves a meal with the dialog alone and shows Fill
  booking nothing until Add.

## Road picks

A coach marks the Road Food items they are happy with for a client, and they
ride in the plan link as `rf`. Spec: PLAN-FORMAT.md "Road picks",
BACKUP-FORMAT.md "The Coach backup's road picks", and the Road Food spec in
`dugcanlift-wip-backups/lift-road-food-spec.md` ("Coach, later"). The rules are
`data/RoadPicks.kt`, a port of Coach web's `coach/road-picks.js` -- change them
there first, as with `SideBalance` and `sides.js`.

- **Where it lives: Cook -> Road**, a fourth section on the same client picker
  as Plan and Shopping, matching Coach web. The client's page is a record of
  what a client did; a pick is something the coach makes for them, addressed to
  one person and sent in the same link as the rest of Cook.
- **The wire is item ids and nothing else.** No chain ids, no "all of Wendy's";
  "Pick all" ticks the items the coach could see when they ticked them. `rf` is
  omitted entirely when empty -- never `[]` -- so a plan with no picks is byte
  for byte the plan `CookPlanEncoder` wrote before they existed, which
  `RoadPicksTest` pins. `v` stays 1: purely additive.
- **Nothing is filtered against this app's copy of `road-food.json` on the way
  out.** The coach's bundle and the client's are two builds updated at
  different times, so only the receiver can say what it has, and it skips an id
  it does not know silently. Coach counts what it *can* see on screen and says
  how many more travel, so a mismatched count is never a puzzle.
- **The data is `app/src/main/assets/road-food.json`**, a verbatim copy of
  `dugcanlift-kit/data/road-food.json` -- the same bytes LIFT Android bundles,
  because item ids are the contract picks travel on. Edit it in the kit and
  copy it here, never here alone. Coach's parser reads a deliberate **subset**:
  no ordering rules, no `kind`, no staleness, because Coach does not rank.
  LIFT ranks, against a day this app knows nothing about.
- **A chain carries two dates, and Coach says both**: "Published Nov 2022 ·
  checked Sep 23, 2026" under its name (`ui/RoadFoodDates.kt`, a port of Coach
  iPhone's `RoadFoodDates` formatted as LIFT Android's `publishedLabel`).
  `checkedOn` is the day a person read the chart; `publishedOn` is the date the
  chart states about itself, printed no more precisely than it wrote it -- a
  month-only date stays a month. The reader's locale; a value that is not
  `YYYY-MM-DD` or `YYYY-MM` is no date and its clause is left out. **Coach does
  not warn**: LIFT warns from `publishedOn` at six months and no Coach build
  does, so this line gains a clause in all three or in none. `RoadFoodDatesTest`
  pins the strings under en-US.
- **Storage is `road-picks.json`**, one list of ids per client, with
  `CookRepository`'s unreadable-is-not-empty care: every write is a
  read-modify-write that would otherwise save an empty read over the real file.
- **The backup's `roadPicks` restores per client, not by id.** A client this
  device already has picks for keeps them; one it has none for takes the file's
  list; a file without the key changes nothing. That is BACKUP-FORMAT's rule
  rather than this app's replace-the-library habit, because the format is what
  the three Coach builds share. `roadPicks` is in `ENVELOPE_KEYS` (as `sentPlans` is) -- a key that
  becomes modelled must join that set in the same commit or a file written by a
  build that carried it as cargo writes it twice.
- **An unreadable picks file does not refuse the export.** Clients and the
  library restore by replace, so a backup missing either deletes it; picks
  restore per client and never delete, so a file without them takes nothing
  away. Blocking a coach's whole backup over a handful of ticks they can redo
  would be following that rule past its reason. The message says what happened
  and the unreadable file is left exactly as it is.
- **A removal takes the client's picks** and is deliberately **not** in the
  confirmation sentence: Coach iOS's and Coach web's tests pin that sentence
  word for word, and a clause added here alone would break all three. Coach
  web's own road-picks branch left its copy alone for the same reason.
- **Cook's Send carries them; Train's does not.** Each screen sends what it
  shows (see "Sending a week from Train"), and a pick is food. A picks-only
  send is legitimate -- the button appears for picks alone.
- Tracked and shown, never targeted: no score, no colour, no threshold, and
  nothing anywhere judging what a client ate against what was picked.
- `fixtures/web-plan-road-picks.txt` is a link **Coach web's own encoder
  wrote** -- never regenerate it from Kotlin.

## What you booked, and what they logged

The **Booked** card on the client page, immediately above the Session Log: the
week a coach sent against the week the client logged. Spec:
`dugcanlift-wip-backups/coach-adherence-spec.md`. The rules are
`data/PlanLog.kt`, a port of Coach web's `coach/plan-log.js` -- change them
there first, as with `SideBalance` and `PrescriptionSides`.

**Counting is allowed; grading is not.** No score, no percentage, no colour on
an absence, no roster column, nothing carried across weeks and nothing comparing
one client to another. Every day row is the same weight and the same colour in
all four of its states. The words are `not logged`, never "missed" or "skipped":
a client may have trained and not sent, been ill, or been told to rest, and
Coach cannot tell those apart. The word "adherence" is the name of the spec and
never reaches a screen. `PlanLogTest` pins both, over the fixture and over the
source of the roster.

- **Nothing new travels.** SHARE-FORMAT and PLAN-FORMAT are unchanged, so this
  works against every LIFT build in the field and against a link a client never
  opened. The cost, accepted: a session lifted the day after it was booked is a
  booked day with nothing logged plus a session of its own, sitting next to each
  other where a coach can read what happened. **Strict date** -- a session counts
  on the day it was booked and no other (Doug, 2026-09-23).
- **Training is compared; meals are not matched.** A booked meal is a recipe in
  a slot; what comes back is a day's food entries, named out of the client's own
  dictionary with no id joining the two. So Coach states the booked meal and
  names, under it, the foods the client stamped with that slot -- as they wrote
  them -- and asserts nothing about whether they are the same dish. A name match
  would be right most nights and, the nights it was wrong, would tell a coach
  their client ate something they did not. The permanent line says so: **"A meal
  row says what the log holds at that meal. Whether it was this dish, only they
  know."** Never `not logged` against a meal, never `not booked` under a food
  plan, never the recipe's macros beside logged ones, and no figure anywhere for
  meals eaten. `rf` is still stored and compared by nothing.
- **A totals-only day gets no slot verdict at all.** Itemisation is the client's
  own per-send choice (SHARE-FORMAT's `f` is optional), so "Nothing logged at
  dinner" there would contradict that choice with a fact Coach does not have.
  The three states are `Food logged that day, not itemised`, `No food logged
  that day` (a day opened and left empty, `ft: [0,0,0,0,0]`, included) and
  `3 foods logged that day · 1 not tied to a meal`. That count sits **above**
  the meal rows so `Nothing logged at lunch` cannot read as "they ate nothing".
- **A day that books only meals is a day, and gets no training verdict.**
  `r`/`m` and `w`/`k` are independent, so `Mon 12 Oct · 1 meal booked` is a
  whole row; `not logged` against a day nobody was asked to train would be Coach
  inventing a booking. For the same reason a send that booked no training lists
  no `not booked` sessions. The head names what `logged` counts when both are
  there: `Booked 2 days, 12–13 Oct · 3 meals booked · 1 training day, 1 logged`.
  **A training-only send reads exactly as it did before meals existed**, which
  the shared fixture pins.
- **Nothing in the meals half carries a weight.** The pounds-on-the-wire care
  the training rows take has no second place to go wrong here: servings are a
  count in no unit, and macros are the one thing deliberately never shown.
- **`SentPlan` is the record that makes it possible** (`data/SentPlan.kt`,
  `data/SentPlanRepository.kt`): one row per send, the plan payload **as
  encoded** with a canonical SHA-256 over its sorted-key form. The payload, not
  the fragment -- a fragment has to be inflated on every render and a future `v`
  would make it unreadable. A send whose hash matches this client's newest send
  **replaces** it and keeps its id, so an abandoned chooser re-sent a moment
  later is one plan and one backup row. Pruned to the newest **26 per client**.
  Storage is `sent-plans.json`, with `RoadPickRepository`'s
  unreadable-is-not-empty care: every write is a read-modify-write that would
  otherwise save an empty read over the real file.
- **Both Sends file one.** Train's has since the card shipped; Cook's joined it
  when meals were compared, which is exactly the condition the note here used to
  state -- until then a food plan booked nothing anything read, so a row would
  only have eaten into the 26-row cap. **Without it the meals half of this card
  could never populate on Android**, because Train's payload carries no `r` or
  `m` at all. The cap stays 26: the card looks back eight weeks, and a coach
  sending both screens weekly files 16 rows in that window. A coach sending far
  more often now loses older sends sooner, which costs nothing the card reads.
  `TrainPlanEncoder.payload` and `CookPlanEncoder.payload` exist so the link and
  the record are one encode: `encode` still returns the fragment, and the note
  under the button re-encodes on every change, which is why recording is a
  separate call at the tap.
- **Recorded when the chooser opens**, not when a client receives anything: the
  chooser and a mail app are both past where this app can see. The card says so
  in a permanent footer -- "This is what you shared. Whether it arrived, and
  whether they opened it, only they know." -- and never claims the link arrived.
  A record that cannot be written never stops a plan being sent.
- **`Client.coveredFrom` / `coveredTo`** is the union of every window the client
  has sent (`r`..`t` of each link), widened by **every** link, newer or older --
  unlike the all-time outdoor fields, because an older link pasted late still
  proves those days were sent. Without it a booked Tuesday with no `TrainingDay`
  is indistinguishable from a Tuesday outside the window the client chose to
  send, and one of those is `not logged` while the other is `outside the log they
  sent`. The cost of a union, stated: two imports with a gap between their
  windows read that gap as covered.
- **Both rows are pounds until the last moment.** The stored payload's weights
  and the wire's are both PLAN-FORMAT/SHARE-FORMAT pounds, converted once in
  `PlanLog.setText` through the client's display unit.
  `RoutinePrescribedSet`/`PrescribedSet` stores **kilograms** and must never be
  read here: an asked row from the routine above a logged row from the wire
  would be two units in one card, silently and 2.2x wrong, in a number a coach
  reads about a client's training. `PlanLogTest`'s "a routine's kilograms never
  reach either row" pins the whole chain -- 100 kg out through
  `TrainPlanEncoder.kgToLb` as 220.46 lb, back as "100 x 5" on both rows.
- **Joins**: days on client and date; lifts on `name|equipment`, then a second
  pass on name alone which labels the pair `Asked Barbell · logged Smith
  machine`. Sets are **counted, never paired** -- if they did three of four,
  Coach cannot say which one they dropped. Warmups are out of both counts,
  masked never compared. Blank stays blank: `[null, 5]` is `5 reps`.
- **In a backup it is `sentPlans`**, Coach web's and Coach iOS's spelling, so one
  file moves between all three. Rows merge **by id** and are never deleted by an
  older file -- the library half's rule -- and a file written before sent plans
  existed has no key at all and changes nothing. `sentPlans` is in
  `ENVELOPE_KEYS`. It does not refuse an export when unreadable, for the reason
  road picks do not.
- **A removal takes the client's sends** (`ClientRemoval`), and is deliberately
  **not** in the confirmation sentence: three Coach builds pin that sentence word
  for word, and it gains a clause in all three at once or in none.
- **Plans sent before this existed are simply absent** and cannot be
  reconstructed -- the routines have moved on. No card, no heading, no
  explanation: a line saying so is a line every coach reads once and never again.
- `fixtures/plan-log-sent-plan.json`, `plan-log-share-link.txt` and
  `plan-log-expected.json` are the three files **all three Coach builds check
  their own port against**, written by hand against the formats. Never
  regenerate them from Kotlin.

## Estimated one-rep max has no rep cap

`Stats.e1rm` is Epley (`weightLb * (1 + reps / 30.0)`) with **no ceiling on
`reps`** — a 20+ rep set still produces an estimate. This is deliberate
(Doug, 2026-09-13) and matches Coach iOS's behavior exactly. The web app
(`coach/app.js`) currently caps at 12 reps and disagrees with both native
apps; that's a known, filed discrepancy in the web app, not something to
"fix" by adding a cap here. If the web app is ever reconciled, it needs to
move toward native's no-cap behavior, not the other way around.

## Charts are hand-drawn, on purpose

`ui/charts/BarChart.kt` and `ui/charts/LineChart.kt` draw directly on a
Compose `Canvas` rather than pulling in a charting library. This is a
choice, not a placeholder waiting to be replaced — the charts are simple
(bars, a line, no zoom/pan/legend interaction) and a dependency buys nothing
here but bundle size and an API to track. Don't reach for a charting library
without a concrete need the Canvas approach can't meet.

**The axes read as dates, in the reader's locale** (`ui/charts/ChartAxis.kt`, pure and
pinned by `ChartAxisTest`; `DateAxis.kt` only measures and places). Every client chart is
keyed by a day key, and its x axis shows a few of them as short dates -- "Sep 27", or
"Sep 27, 2025" when the chart crosses a year -- from `getBestDateTimePattern`, never the raw
ISO key. `ChartAxis.ticks` picks the most evenly spaced labels that fit with a label's width
of room between them, first and last always among them, each under its own point, so a phone
chart gets three or four and a wide scrolling weekly chart more. Day keys are parsed as local
dates; nothing here does arithmetic in seconds. Coach iPhone's Swift Charts do the same
(coach-ios #67). **TalkBack hears the same dates**: `chartSummary` takes the axis's own
formatter (`rememberDayLabeler`, built on `ChartAxis.labeler`), so a summary says "from 182 on
Jul 1", never the ISO key. `formatShortDay` uses the locale's "MMMd" pattern too, so a German
reader sees "13. Sept." where en-US still sees "Sep 13".

**Bodyweight is fitted to the weights**, not drawn from zero (`ChartAxis.fittedBounds`, as
LIFT's and Coach iPhone's are): from zero, a few pounds over a month drew a flat line. Its
three guides sit at round numbers and are labelled with their values, because a fitted axis
with no numbers would make a pound look like a cliff. The other charts keep `yAxisBounds`.
All of this is display only: no number, statistic or stored value changes.

## No Google Play Services

Hard policy for every app in this family: no GMS, no Firebase, no Play
Services dependency of any kind, ever.

## Data model and storage

`data/Models.kt` defines `Goal`, `ExerciseSet`, `ClientFoodEntry`,
`TrainingDay`, and `Client` — plain data classes with `toJson()`/`fromJson()`
companions over `org.json`, field names matching the Kotlin property names.

**A `dayKey` is validated where it enters the app** (`requireDayKey`). A key
`ISO_LOCAL_DATE` rejects — `"2026-9-3"`, `""` — parses fine as JSON and then
throws out of `Client.daysSinceLastLoggedDay` and `Stats.weeklyBuckets`, both
of which run inside composition; since the roster is the only route to Connect,
that is an unrecoverable crash loop. Those two functions are also non-throwing
now, as a second line of defence, and `Roster.buildViewState` guards each
client separately so one bad client costs a label, not the roster.

`data/ClientRepository.kt` stores one client per file at
`clients/<id>.json`, written atomically (`.tmp` then `Files.move`, via
`data/AtomicFile.kt`) so saving one client never touches another's file and a
crash mid-write never leaves a half-written file behind. Three rules there are
load-bearing:

- **A corrupt file is skipped, never destroyed.** `all()` returns every other
  client rather than crashing the roster, but `load()` also reports what it
  could not read, and anything that *writes* the roster out must use `load()`:
  an export sourced from `all()` silently omits the damaged client, and the
  next restore then deletes it for good. `replaceAll` moves a file it cannot
  decode into `<root>/unreadable/` instead of deleting it.
- **`replaceAll` is transactional.** Every client is serialised and staged to a
  `.new` file before anything is moved into place, so a failure (full disk, a
  value that will not serialise) leaves the previous roster completely intact.
  It used to delete everything first and save in a loop, which turned a failure
  on client four of ten into seven destroyed clients under a message blaming
  the *file*.
- **The id is not trusted as a file name.** `c.i` comes off an untrusted link
  with no charset constraint. An id that is not `[A-Za-z0-9_-]{1,64}` is hashed
  to a single-segment name (`~<sha256>.json`); ids that already match keep
  their existing `<id>.json`, so nothing stored by an earlier build moves. The
  nav route encodes it too — see `Routes.encodeClientId`.

`Client.daysSinceLastLoggedDay(today)` counts from the most recent day that
was actually **logged** — has sets, food totals, or food entries — not
merely imported; `lastImportedAtEpochMs` plays no part in it.

## Roster loads are serialized through `RosterLoader`

`RosterScreen` has two places that reload the roster off the main thread:
the initial `LaunchedEffect(Unit)` and the post-import reload after a
tap-to-import or a pasted link. Both used to write `clients` directly, and
on a cold launch through an App Link or the share sheet those two loads
start at effectively the same time with no ordering between their
`Dispatchers.IO` reads — whichever finished last won, which could silently
overwrite a just-imported client with the pre-import roster while the
snackbar still reported success.

`data/RosterLoader.kt` fixes this: every call to `refresh()` claims a
strictly increasing generation number before doing the actual load, and a
load's result is only applied if no higher generation has already been
applied. A load issued first can still finish last — it just loses instead
of winning. Both `RosterScreen` call sites go through the same `RosterLoader`
instance now. If you add a third place that reloads the roster, route it
through the same loader rather than writing `clients` directly, or the same
class of bug comes back.

## Backup and restore live in `BackupService`, not in Connect

`ConnectScreen`'s two file-picker callbacks do nothing but launch
`data/BackupService.kt` and render its `BackupOutcome`. Everything else — the
roster read, the JSON serialise, the content-resolver stream (opened *inside*
the service's `withContext(Dispatchers.IO)`, so the SAF call is off the main
thread too), `replaceAll`, and the library-cache update — happens there. Two
earlier rounds moved exactly this work off the main thread in `RosterScreen`
and `ClientScreen`; the backup path landed afterwards and put it back in the
one place that does the most I/O. Keep it out of the Composable: it is also
the only way any of it can be tested, since this repo has no Compose harness.

Each failure stage reports what actually failed. "That doesn't look like a
valid backup file." covers the decode, and *only* the decode — a write that
failed says so and says the existing roster is unchanged, and a library-cache
problem after a successful client restore does not claim the file was bad.

## Imports are serialised

`ShareLinkImporter.import` is read-modify-write over a whole client file, and
`RosterScreen` dispatches one per user action — a pasted link importing while a
share-sheet link arrives is two coroutines reading the same client and both
writing. It takes a lock for the whole operation. `Files.move` makes each write
atomic; it does nothing about a lost update. `RosterLoader` serialises the
roster *reads*; this serialises the *writes*, which are the ones that lose
data.

## Large screens

Layout follows the **window's width**, never the device: Material 3's classes,
compact < 600 dp, medium 600–840, expanded ≥ 840 (`ui/adaptive/WindowLayout.kt`).
`ProvideWindowLayout` measures the window once at the root and provides
`LocalWindowWidth`; every decision is a plain function on `AdaptiveLayout`, pinned
by `WindowLayoutTest`. Put a new width rule there, not in a composable.

- **Compact is the phone app, unchanged**: bottom bar on the roster, Back on every
  pushed screen, one column everywhere. Every grid returns one column below 600 dp
  of *available* width and the compact code paths are the old ones, so check a
  change there against main's screenshots, not just "looks fine".
- **Medium and expanded**: a `NavigationRail` (Roster/Train/Cook/Connect) replaces
  the bottom bar, and Train/Cook/Connect lose Back — they are peers, navigated with
  `popUpTo(ROSTER)`. A rail at expanded too, not a drawer: the drawer's 240 dp
  would come out of the client pane.
- **Expanded roster is list + detail.** `selectedClientId` (saveable, in
  `CoachNavHost`) is "the client open", in either form; `reconcileRoster` moves it
  between the detail pane and `client/{id}` when the width crosses 840 dp, and
  clears it when a phone Back returns to the roster. The last two-pane-ness it
  compares against is saveable too (`rosterTwoPaneToRemember`), and is not
  overwritten until the restored back stack has a route: otherwise a density
  change that also crosses 840 dp reads as a Back and loses the open client.
  `RosterSelectionRecreationTest` (Robolectric) pins both directions.
- **The client page measures its pane** (`BoxWithConstraints`), never
  `LocalConfiguration.screenWidthDp`: as a pane, the screen's width is wrong. Charts
  are at least one column wide, floored to whole dp as `screenWidthDp` was. From a
  600 dp page it is two columns, capped at `MAX_CONTENT_DP` and centred.
- **Folds**: `MainActivity` reads a separating *vertical* `FoldingFeature` through
  `WindowInfoTracker` (`androidx.window`, already transitive via Material 3) and the
  list/detail split moves onto it when both sides stay usable. Nothing else avoids a
  hinge: Cook/Train grids and a horizontal (table-top) fold are not handled.
- Rotation, resizing and folding do not recreate the activity (`configChanges`);
  a theme or density change still does, so user state is `rememberSaveable` —
  an open editor is saved by id, its fields as strings.
- Rail icons are drawn in `AdaptiveComponents.kt`; do not add material-icons for four
  glyphs.

To check on the one phone AVD: `adb shell wm size 2560x1600 && adb shell wm density
320` (tablet landscape), `1600x2560` (portrait), `1767x2208` at 420 (foldable
inner), then **always** `wm size reset` and `wm density reset`.

## Removing a client

Remove this client (foot of the client page) and a roster row's long-press menu
both open `RemoveClientDialog`, which names the client and counts what goes
before anything does; `data/ClientRemoval.kt` does the work. It deletes the
client's file under `ShareLinkImporter`'s import lock, then the planned meals and
booked sessions carrying that client's id -- invisible and unsendable once the
client is gone, yet still written into every backup. Recipes and routines stay.
It also takes the client's road picks, the record
of the plans sent to them and their shopping list (added items, notes, ticks), none of which is in
the confirmation sentence.
An unreadable cook or train library is left untouched (rewriting it would
destroy it) and the message says what stayed. Coach web removes only the
client; the privacy policy promises the client's data leaves the device, which
is why Android goes further. On a phone the client screen returns to the roster;
in two panes the selection clears. `ClientRemovalTest` and
`RemoveClientFlowTest` pin both halves.

**The dialog hands its outcome back on the main thread**, explicitly
(`withContext(Dispatchers.Main.immediate)`), because `onDone` navigates and
`NavController` moves each `NavBackStackEntry`'s `Lifecycle`, which throws when it
is touched off the main thread. Returning from `withContext(Dispatchers.IO)` only
lands on the main thread when the surrounding scope's dispatcher re-dispatches
there -- `AndroidUiDispatcher.Main` does, so a device was never at risk, but a
Compose test's dispatcher sometimes resumes the coroutine on the IO worker
instead. That is how `RemoveClientFlowTest` came to fail on a CI runner
("Method setCurrentState must be called on the main thread") while passing here.
Any callback that can navigate belongs in the same explicit hop.

## Street maps

Coach now holds `INTERNET`, and **nothing in the app may use it** except the kit's
`liftmap` module (dugcanlift-kit-android 1.11.1, `MapDownload`): https to
OpenFreeMap's tile host, only when a coach taps through the download sheet, never on its
own. Coach makes no network calls except a street-map download the coach starts.

**What that download tells whom.** It sends the tile coordinates of the area around a client's route
(the "Download streets for this route" button) or of an area the coach chose, plus the coach's IP
address, to OpenFreeMap, and nothing to the developer. So a download from a client's route does
reveal, to OpenFreeMap, roughly where that client runs; the sheet says "This asks for the area
around your client's route." before the coach taps. Any sentence here, in a comment or on the
privacy page that says the download sends nothing about the person or a client is wrong.

- **`NoAppConnection`** (a test helper) is the guard that replaced the old "no INTERNET in the
  manifest" assertions in `InboundLinkTest` and `RecipeCatalogTest`: no file under
  `app/src/main` may contain `HttpURLConnection`, `openConnection`, `OkHttp`, `java.net.URL(`,
  `openfreemap`, `WebView` and the like. A request of Coach's own is a deliberate edit to that
  list and to the privacy page, never a drive-by.
- **`PermissionsPinTest`** pins the merged release manifest: `INTERNET` plus androidx's
  signature-level receiver guard, nothing else. MapLibre's manifest also merges in
  `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE` and **both location permissions**; `AndroidManifest.xml`
  removes all four with `tools:node="remove"`. Coach never asks where the coach is.
- **`CoachApp.onCreate`** installs `MapNetworkGuard` (MapLibre told it is offline, its HTTP client
  refusing every call). Robolectric runs `TestCoachApp` (`src/test/resources/robolectric.properties`),
  which skips it: MapLibre's native library does not load on a JVM.
- **The client's route**: `LastRouteCard` draws the kit's `RouteMap` with `RouteCanvas` as its
  `fallback` (the plain line when no downloaded area covers the route). While it is the line, a
  **Download streets for this route** button opens `StreetsSheet` with the note "This asks for
  the area around your client's route." The route is already trimmed by the sender; Coach draws what
  arrives.
- **Connect** carries the kit's `MapsCard(store, aroundHere = null, lastRunStart = null)`: the
  areas, Update and Delete, no "around here". Below it, **Map credits** and a **Map licences**
  dialog (`MapLicences`, the kit's `NOTICE` wording: MapLibre Native BSD-2, Noto Sans OFL 1.1,
  OpenStreetMap ODbL, OpenFreeMap).
- **The street file** is `filesDir/liftmap/streets.mbtiles`; `backup_rules.xml` and both sections of
  `data_extraction_rules.xml` exclude `liftmap/` (`StreetMapsWiringTest`). It is not in a Coach
  backup file either: the maps are re-downloadable.
- Never a map in a `WebView`, never a tile fetched while viewing.
