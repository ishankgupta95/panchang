# panchang-ts

[![npm version](https://img.shields.io/npm/v/panchang-ts)](https://www.npmjs.com/package/panchang-ts)
[![license](https://img.shields.io/npm/l/panchang-ts)](./LICENSE)

Pure TypeScript Hindu Panchang (almanac), Jyotish, and Birth Chart calculations.
Zero runtime dependencies. Works offline in React Native (Hermes), Node.js, and browsers.

**Fast** (~0.16 ms trimmed, ~0.30 ms full) · **Typed** (full TypeScript) · **Offline** (pure JS math) · **9,263 tests across 149 files**

> 📖 **Full documentation: [dharmagya.app/docs/panchang-ts](https://dharmagya.app/docs/panchang-ts)**
> This README covers install, quick start, summaries of the 5.4 → 5.5, 5.3 → 5.4 and 5.1 → 5.2 changes, the
> 5.0 → 5.1 and 4.x → 5 migrations in full, and a per-feature quick reference. The complete
> reference (every option, result field, table format, accuracy bound and performance note) lives on
> the docs site, with a page that lists what each version changed.

A Go port of the same engine ships from the same repository, held to this package's
exact arithmetic by a parity harness. See
[the repository](https://github.com/ishankgupta95/panchang) if you need it.

---

## Install

```bash
npm install panchang-ts
# or: pnpm add panchang-ts / yarn add panchang-ts
```

---

## Quick Start

```typescript
import { getDailyPanchang } from 'panchang-ts';

const result = getDailyPanchang(
  new Date(2025, 0, 14),                      // January 14, 2025
  { latitude: 23.1765, longitude: 75.7885 },  // Ujjain, India
  { timezone: 330 },                          // IST = UTC+5:30 = 330 minutes
);
// → DailyPanchangResult | null. Null only when no sunrise-to-sunrise day starts on that date
//   (polar latitudes, or an offset far from local solar time). Narrow with `if (!result) return;`.

console.log(result!.angas.tithis[0].name);          // "Krishna Chaturdashi"
console.log(result!.angas.nakshatras[0].name);      // "Mrigashira"
console.log(result!.angas.vara.name);               // "Mangalawara"
console.log(result!.calendar.chandramasa.name);        // "Magha"
console.log(result!.calendar.samvat.vikramSamvat);     // 2081
```

### Reading Output Times

Every `Date` in a result is a **real instant**: `.getTime()` is the correct
epoch millisecond. Every instant has a `*Local` companion: an offset-carrying
ISO 8601 string, which is what you want for display.

```typescript
result!.sun.rise;            // Date: 2025-01-14T01:39:44.172Z (the actual moment)
result!.sun.riseLocal;       // "2025-01-14T07:09:44.172+05:30"
result!.inauspicious.rahuKalam.start;    // Date
result!.inauspicious.rahuKalam.startLocal;

// Just the wall clock:
result!.sun.riseLocal.slice(11, 16);   // "07:09"

// Anything else works too, because the Date is genuinely correct:
new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', timeStyle: 'short' })
  .format(result!.sun.rise);           // "7:09 am"
Temporal.Instant.from(result!.sun.riseLocal);
```

For an instant you derive yourself, `formatInZone` renders it the same way:

```typescript
import { formatInZone } from 'panchang-ts';
const noon = new Date((result!.sun.rise.getTime() + result!.sun.set.getTime()) / 2);
formatInZone(noon, result!.timezone.offsetMinutes);  // "2025-01-14T12:27:31.086+05:30"
```

> **Changed in v5. This is the breaking change most likely to affect you.**
> Through 4.x every published `Date` was the true instant *shifted* by the UTC
> offset, and the README told you to read it back with `getUTC*`. That worked
> only as long as you did nothing else with the value: `JSON.stringify` emitted
> a wrong instant labelled `Z`, `Intl` with a `timeZone` rendered 12:39 pm for
> an 07:09 am sunrise, and any comparison, diff, database write, date-fns or
> Temporal call was off by the offset.
>
> Migration is mechanical: `x.getUTCHours()` → read `xLocal`, or format the
> instant. See [Upgrading from 4.x](#upgrading-from-4x).

`moon.rise` / `moon.set` can be `null`: the Moon occasionally does not rise or
set on a given calendar day, which is normal. `moon.riseLocal` / `moon.setLocal`
are `null` exactly when they are.

### The result is grouped

`DailyPanchangResult` has seven groups plus a handful of top-level fields.
Through 4.x it was ~50 flat fields; the groups are what tell you where to look.

| Group | Holds |
|---|---|
| `sun` | `rise` / `set` / `nextRise` (+ `*Local`), day and night lengths, the Sun's `siderealLongitude` and `nakshatra` |
| `moon` | `rise` / `set` (+ `*Local`), the Moon's `siderealLongitude` and `rashi` |
| `angas` | the five limbs: `tithis`, `nakshatras`, `yogas`, `karanas`, `vara` |
| `calendar` | `masa` (solar), `chandramasa` (lunar), `samvat` |
| `muhurtas` | `abhijit`, `brahma`, `vijaya`, `godhuli`, `nishita`, `amritKala`, `madhyahna`, `pratahSandhya`, `sayahnaSandhya`, `doGhati` |
| `inauspicious` | `rahuKalam`, `gulikaKalam`, `yamaganda`, `durMuhurta`, `varjyam`, `bhadra`, `gandaMula`, `panchaka`, `panchakaInfo`, `panchakaRahita` |
| `periods` | `choghadiya`, `hora`, `gowri` |

Top level: `date`, `location`, `timezone`, `ayanamsa`, `specialYogas`,
`anandadiYoga`, `festivals`, `eclipse`, `chandraBalam`, `tarabala`.

**Nothing is optional.** Every field is always present. A value that does not
apply is `null`; a collection that does not apply is `[]`. That holds whether
the reason is the domain (no Bhadra window today) or your options (you did not
pass `janmaRashi`, so `chandraBalam` is `null`). The result *shape* never
depends on what you passed.

`getInstantPanchang` uses the same group names for the subset an instant can
answer: `sun`, `moon`, `angas`, `calendar`, `inauspicious`. There is no
`muhurtas` or `periods`, because those are properties of a Hindu *day*.

### `getDailyPanchang` vs `getInstantPanchang`

| Use case | Use |
|---|---|
| Daily calendar, festivals, muhurtas, time-slots (Choghadiya/Hora/Gowri), eclipses with sutak | `getDailyPanchang` |
| Single-moment snapshot ("what's active right now?") or birth-chart casting | `getInstantPanchang` |

`getInstantPanchang` emits a `festivals` field but only checks rule predicates
at the given instant: it skips canonical-time refinements (madhyahna /
pradosha / nishita / chandrodaya), transit-based Sankranti, and Smarta/Vaishnava
Ekadashi split. For reliable festival dating, use `getDailyPanchang`.

### If you have no location

`location` is required and stays required. Nothing here silently guesses where you are, because a
panchang computed for the wrong place does not look wrong: it returns a complete, plausible result
with some dates off by one.

There are three reference frames, and a result is always in one of them:

| frame | point | when |
|---|---|---|
| `practical` | the location you passed | you have real coordinates. The only frame correct for a real user |
| `traditional` | **Ujjain** 23.1765N, 75.7885E | the classical madhya rekha of the Surya Siddhanta. The default |
| `modern` | **Central Station** 23.1833N, 82.5E | the 1955 Calendar Reform Committee reference for the Rashtriya Panchang |

Why the frame matters at all: a tithi, nakshatra, yoga or karana **ends at one instant worldwide**.
Only the civil day it gets labelled with depends on your sunrise, along with everything else
rise/set derived (rahu kalam, choghadiya, pradosha, nishita, moonrise anchors).

```typescript
import { getDailyPanchang, resolveLocation, IST_OFFSET_MINUTES } from 'panchang-ts';

// maybeLocation may be undefined; traditional (Ujjain) is the default frame
const { location, reference } = resolveLocation(maybeLocation);
const day = getDailyPanchang(date, location, { timezone: IST_OFFSET_MINUTES });

if (reference !== 'practical') {
  // say so, the way a printed panchang names the city it was computed for
  console.info(`Computed for the ${reference} reference, not your location.`);
}
```

Pass `'modern'` as the second argument to fall back to the Central Station instead, or use
`referenceLocation('traditional' | 'modern')` if you only want the point. `'practical'` is
reported, never selected: passing a location is what makes a result practical.

**Price the fallbacks before you rely on them.** Measured over 730 days against 48 Indian cities,
the tithi at the reference's sunrise differs from the city's own on up to **5.9% of days** for
Ujjain and **4.0%** for the Central Station. Ujjain is the better of the two for most users
(population-weighted 1.18% against 1.80%, since India's metros lie west of the IST meridian) and
the worse in the tail. Outside India both degrade without limit.

`IST_OFFSET_MINUTES` (330) is exact for the Central Station, whose longitude is the IST meridian.
For Ujjain it is the civil clock rather than its local mean time, which is 303.2 minutes; the
26.8-minute gap is what the classical deshantara correction exists to close.

A half-filled location throws rather than being completed from a reference point, and
`{ latitude: 0, longitude: 0 }` is treated as the real place it is, not as missing.

No table ships with the package. The table readers (`panchang-ts/festivals`, `/eclipses`, `/muhurta`) read the
one you build, and its dates are for the location you built it for.

---

## Upgrading from 5.6.0

The thirteen stock muhurta rules now give times of the day, not only days, and leave out the periods custom avoids.
Expect fewer days: in Delhi in 2027 vivah goes from 166 to 96, griha pravesh from 212 to 45 and mundan from 205 to 27.

**A stock rule you changed through its lists needs another change.** The day now passes by the rule's `window`;
`auspiciousNakshatras`, `inauspiciousVaras` and the other lists only rank the days that pass. To narrow a rule, change
the window. Without one a day is again scored on its sunrise, as in 5.6.0:

```diff
- const rule = { ...vivahRule, auspiciousNakshatras: [3], inauspiciousNakshatras: rest };
+ const rule = { ...vivahRule, window: { ...vivahRule.window, nakshatras: [3] } };   // Rohini only

+ const { window, ...bySunrise } = vivahRule;   // no windows
```

The other languages have the same change. There, code that spells out every field of a rule or a score must also name
the new ones: end a Rust literal with `..MuhurtaRule::new(occasion)`, key the fields of a Go literal, and add the new
parts to a Java record pattern. The Java constructors of 5.6.0 still work.

## Upgrading to 5.5

Nothing is added, removed or renamed, and no signature changes. With the default ayanamsa the daily
panchang keeps every time, index and English name; what moves is a few missing festivals, the
ascendant and Nepal's new year. Charts and listings that use the KP or True Chitra ayanamsa move
more. If you cache or snapshot output, rebuild it. The Go module (`source/go/v5`) carries the same
changes byte for byte. Everything below was measured against 5.4.0 in 17 cities.

- **Missing festivals are back.** Festival tables built on 5.4.0 lack these days, so rebuild them.
  No other festival day moves, 1900 to 2100:

  | Festival | Added | Why it was missing |
  |---|---|---|
  | Janmashtami | Mumbai and Dubai 2026-09-04; Guwahati and Singapore 2025-08-16; most of India 1963-08-12 and 2088-09-08; New York and Toronto 2042-09-06 and 2053-09-05; New York 2050-08-09; London 2034-09-05; other years in London, Los Angeles, Singapore, Sydney and Suva | Ashtami touched no midnight window. It now takes the day whose sunrise has Ashtami |
  | Vasant Panchami | 1983-01-19 (01-18 in the Americas) | Magha was a lost month that year. Its festivals are now kept in the month that absorbed it |
  | Maha Shivaratri | 1983-02-11 (02-10 in London and the Americas), in place of that day's `masik_shivaratri` | the same |
  | Sama Upakarma | Kolkata and Kathmandu 2002-09-09; Toronto 2037-09-11; Singapore 2091-09-15 | Hasta touched no afternoon window |
  | Rig Upakarma | Toronto 2028-07-26 | Hasta, the fallback, touched no sunrise |

  Phagli can still be missing or doubled in some years.
- **The ascendant, midheaven and house cusps** use the true obliquity of the ecliptic, as sunrise
  already did; they used the mean one. The ascendant moves by up to about 8″ in India, 20″ in London
  and 48″ at 60° latitude, and more near the polar circles. Everything built on it follows by the
  same amount: Sripati cusps, Gulika and Mandi, the Varshaphala ascendant and sahams. A sign or a
  pada changes only when the ascendant sat on its edge. Planets do not move.
- **`ayanamsa: 'krishnamurti'`** is now the Swiss Ephemeris definition, 23.7602° at J2000. It was
  86″ too large, so every sidereal longitude under it grows by 86″. About 1 in 60 sub-lords changes,
  and Vimshottari dates move by up to 13 days. `computeKpCuspalSubLords` and `computePrashnaChart`
  always use it.
- **`ayanamsa: 'true-chitra'`** now keeps the star Spica at 180°. It was 74″ too large in 1900 and
  83″ in 2100. Vimshottari dates move by up to 12 days.
- **Daily panchang under those two**: nakshatra times move by up to 3 minutes and Sankranti by up to
  36 minutes, which puts about 1 Sankranti in 40 on another day, and now and then a festival. Tithi
  does not depend on the ayanamsa. `lahiri`, `raman` and `thirukanitham` do not change.
- **`getHinduNewYear(year, 'nepal')`** returns Baisakh 1, the day of the Mesha Sankranti
  (2026-04-14). It returned Chaitra Shukla Pratipada (2026-03-19).
- **Five Hindi names** are corrected: आडल योग and विडाल योग (`aadal`, `vidaal`), and रज instead of राजा
  in `raja_sankranti`, `raja_pahili` and `raja_basi`. The keys do not change.
- **The same digits on every platform.** The package now carries its own `sin`, `cos` and the rest,
  because browsers, Node and Go round the built-in ones differently. Against 5.4.0 some values move in
  the last digits, by less than 1e-12, and no date, time or name changes with them. It costs up to
  about 2% on a daily panchang, up to about 6% on the first sunrise in a new city, and 2 KB gzipped.
- **Go only.** On arm64 two roundings could differ from TypeScript: a percentage exactly between two
  hundredths, and the last digit of the true node. `ComputeSripatiLagnaWithCusps` no longer
  crashes on a zero-value `Session`.

[Known limits](#accuracy) lists the cases where no published rule settles the question.

---

## Upgrading to 5.4

Nothing is removed or renamed and no signature changes, but many published values move, so if you
cache or snapshot output, rebuild it and re-pin it. The Go module (`source/go/v5`) carries the same
changes byte for byte. **The full list, with before-and-after values, is at
[dharmagya.app/docs/panchang/migration-5-4](https://dharmagya.app/docs/panchang/migration-5-4).**

- **Festival days follow the reference almanac.** A tithi current at two sunrises takes the first
  day (the Tritiya vratas and Rath Yatra take the second), festivals chosen by a kala use the
  reference's madhyahna, aparahna, pradosha and nishita windows, and Pradosh, Chhath, Maha Navami,
  Masik Karthigai, Onam and others get rules of their own. Once-a-year festivals no longer repeat
  on two consecutive days, as most did in some years; Phagli still can. Known gaps in 5.4.0 at Delhi,
  1900 to 2100: Phagli in eight years, Janmashtami in 1963 and 2088, and Maha Shivaratri and Vasant
  Panchami in 1983. [5.5](#upgrading-to-55) fixes all of them but Phagli.
- **Two new festival keys.** `holika_dahan` falls on the evening the reference's Bhadra ladder
  chooses, and in `getDailyPanchang`, the listings and the tables **`holi` is now the next day**
  (`getInstantPanchang` reports by the tithi at the instant, so it lists both during Phalguna
  Purnima). `karthigai_deepam`, the Karthigai-month Krittika day nearest the full moon, replaces
  that day's `masik_karthigai` for regions `all` and `tamil-nadu`.
- **Shravan Somvar, Mangala Gauri, Kartik Somvar and Magha Shanivar follow `masaSystem`.** The
  default `'purnimanta'` now gives the North Indian dates; `'amanta'` gives the southern ones as
  before, and region `nepal` counts the solar month.
- **Yoni koota** uses the published five-level table (4 for the same animal down to 0 for
  enemies), and **Pathu Porutham Yoni** fails only on the seven enemy pairs.
- **Brahma Muhurta** is the 14th of the 15 night muhurtas, from two night muhurtas to one before
  sunrise (about 96 to 48 minutes at an equinox).
- **West of UTC**, `computeSankrantisForYear` and the solar `getHinduNewYear` return the UTC
  midnight that falls within the local day, as `computeEkadashiDatesForYear` already did (the
  festival and auspicious-date listings return the local midnight itself); at UTC and east of it,
  IST included, nothing changes. Read day values in the location's zone.
  **`getHinduNewYear(year, 'odisha')`** returns Pana Sankranti instead of Chaitra Shukla Pratipada.
- **Listings in zones with daylight saving** step civil days in the zone; they skipped the
  spring-forward day and listed the fall-back day twice.
- **More values move**, among them: festivals restored in years they went missing, the lunar
  `getHinduNewYear` on a kshaya Pratipada (2026-03-19, was 03-20), the eclipse listings and the
  eclipse of the day, polar-transition `null`s, `computeVarjyam` (`null` for an index not in
  force at sunrise), and in the Jyotish layer the birth mahadasha's Ashtottari and Yogini
  antardashas, Narayan variable years, Shadbala, Sade Sati `nextArcStart` and Kemadruma. The
  page above lists all of them.
- **New export**: `computeVimshottariPratyantarIn(mahaDasha, antardasha)`, the pratyantars the
  birth antardasha needs. `computeVimshottariPratyantar` is unchanged.
- **Stricter inputs**: an Invalid Date; an unknown house system, divisional, graha, yoga type or
  node-aspect mode; a fractional offset in `formatInZone`; or a fractional or out-of-range offset
  in `buildEclipsesTable` and `buildMoonPhasesTable`, which used to hang, crash or return garbage,
  now throws `PanchangError`. Years 0 to 99 throw `INVALID_DATE` in the festival, moon-phase,
  eclipse and auspicious-date listings, the table builders, the lunar `getHinduNewYear` and
  `convertHinduToGregorian` instead of being read as 1900 to 1999;
  `computeEkadashiDatesForYear` and `computeSankrantisForYear` now take the year literally, and
  the solar `getHinduNewYear` returns `null`. One relaxation: `janmaRashi: null` and
  `janmaNakshatra: null` now mean "omitted".
- **Faster, with no output changes**: a year of `getDailyPanchang` about 1.4x in TypeScript.

---

## Upgrading to 5.2

No type breaks and no removed exports; what changes is output, so rebuild and diff anything you
cached. A festival whose tithi began and ended between two sunrises used to vanish for the whole
year (Ugadi and Gudi Padwa in 2026, among others); the day that contains the tithi now claims it.
Vat Savitri Amavasya, Rig Upakarma and Sama Upakarma move to the reference almanac's dates.
`computeEclipsesInRange` stops repeating one eclipse and dropping the rest, so an eclipses table
built on 5.1.1 or earlier must be rebuilt. Shadbala Kala Bala, Narayan dasha durations and Gulika
and Mandi move. Some display strings changed punctuation, so key cached festivals on
`festivals[].key`, not the label.

---

## Upgrading to 5.1, part 2

Two deliberate type breaks, both correcting fields that did not match
the reference almanac (the project's parity oracle), in the same style as part 1's
`varjyam` break.

### `inauspicious.durMuhurta` is now `DurMuhurtaPeriod[]`

```diff
- const [dm1, dm2] = r.inauspicious.durMuhurta;
+ r.inauspicious.durMuhurta.forEach((dm) => show(dm)); // 1-2 windows
+ // dm.segment is 'day' or 'night' (only Tuesday carries a night window)
```

The old table emitted two day windows every day and matched the almanac on none of
the seven weekdays. The corrected classical Muhurta-Chintamani table gives
one window on Sunday and Wednesday, two elsewhere, and Tuesday's second
window falls at **night** (the 7th of the 15 sunset→sunrise muhurtas), so
the exactly-two-day-windows tuple could not survive. Verified against 58
consecutive almanac day-pages across two cities; a full almanac week is pinned.

### `muhurtas.amritKala` is now `TimePeriod[]`

```diff
- if (r.muhurtas.amritKala) show(r.muhurtas.amritKala);
+ r.muhurtas.amritKala.forEach(show);   // [] when the day has none
```

Amrit Kala shares Varjyam's architecture (the almanac prints them from the same
frame): each window anchors at its nakshatra's own start, offset by a
per-nakshatra count of nakshatra-elastic ghatikas, spans exactly 4 such
ghatikas, and belongs to the Hindu day its **start** falls in (0-2 windows
per day). The old sunrise-anchored single window disagreed with the almanac by up
to ~16 h. `computeAmritKala` is replaced by
`computeAmritKalaWindows(sunriseUtc, nextSunriseUtc, getMoon)`.

### Ekadashi splits: Smarta first, Vaishnava second

On the days the almanac prints an Ekadashi twice, the **earlier** day is the Smarta
fast and the **later** one the Vaishnava fast. The almanac says so in prose on every
Ekadashi date-time page. Two corrections bring the library in line:

```diff
  // Dashami-viddha day (e.g. Rama Ekadashi, 2027-10-25)
- ['vaishnava_ekadashi', 'smarta_ekadashi' /* deferred */, 'ekadashi']
+ ['smarta_ekadashi', 'ekadashi']          // vaishnava_ekadashi is tomorrow

  // First day of a vriddha Dwadashi (e.g. 2026-08-24)
- []
+ ['vaishnava_ekadashi']
```

Both the Dashami-viddha and the vriddha-Dwadashi (Pakshavardhini) splits now
match the almanac across every pair it publishes in 2024-2028. `getDailyPanchang`
callers that keyed off `smarta_ekadashi` / `vaishnava_ekadashi` on split days
will see the two swap places; `computeEkadashiDatesForYear` is unchanged.
Custom locale packs need the renamed viddha description keys.

### Regional solar new years land on their own days

`vishu`, `baisakhi` and `pohela_boishakh` no longer share Puthandu's day.
Each keys off the Mesha transit moment its own way, so in 2027 Vishu and
Pohela Boishakh fall on April 15 while Puthandu falls on April 14, and in
2028 Vaisakhi falls on April 13 while the rest fall on April 14.
`getHinduNewYear(year, region, …)` follows the same per-region rules.

Several other **value-level** corrections ride along without shape changes:
dur muhurta ordinals, night choghadiya names, Bhadra vasa (now Moon-rashi
keyed, with a piecewise `vasa` segment list on `BhadraInfo`), night-transit
Sankranti dates (+ a new `moment` field on `SankrantiEvent`), kshaya-Dwadashi
Ekadashi advance, Vijayadashami/Karva Chauth/Janmashtami kala rules, the
Kali Yuga year boundary, `scoreMuhurta` special-yoga parity, eastern-
longitude Gulika/Mandi, and the opt-in Ashtakavarga reductions.

---

## Upgrading to 5.1, part 1 (from 5.0)

One deliberate type break, two corrected dasha tables, and one opt-in flag.

### `inauspicious.varjyam` is now `TimePeriod[]`

```diff
- if (r.inauspicious.varjyam) show(r.inauspicious.varjyam);
+ r.inauspicious.varjyam.forEach(show);   // [] when the day has none
```

5.0 evaluated only the nakshatra active at sunrise and dropped the second
Varjyam window printed panchangs show on transition days. 5.1 publishes every
window, in start order, under the almanac's attribution rule: a window belongs
to the Hindu day its **start** falls in (one that begins before sunrise and
runs past it is yesterday's), and window instants are unclamped, so an end can
land after next sunrise. Validated window-for-window against a 61-day
reference-almanac sweep (Aug-Sep 2026, two full nakshatra cycles): 62/62 match.

Two value-level corrections ride along: **Mula carries a second tyajya spell**
(elapsed ghatikas 20 *and* 56; the reference almanac, ProKerala and B.V. Raman's
*Muhurta* concur), so Mula days now emit the window 5.0 missed; and the
standalone `computeVarjyam` primitive returns the *earliest* of a nakshatra's
spells overlapping the day. New export: `computeVarjyamWindows(sunriseUtc,
nextSunriseUtc, getMoon)`.

### Yogini and Ashtottari starting lords were wrong, now classical

- **Yogini** used `nakshatraIndex % 8`, off by three Yoginis for every birth.
  Now the classical Devi-Bhagavata formula: (1-based janma nakshatra + 3) mod
  8, remainder 1 = Mangala … 0 = Sankata, so Ashwini → Bhramari, Pushya →
  Dhanya. Verified against published worked examples and PyJHora.
- **Ashtottari** used a years-proportional split of the zodiac from a Krittika
  anchor, matching no source. Now the classical Ardradi **group table**
  (malefics rule four nakshatras each, benefics three; Sun = Ardra…Ashlesha,
  Venus = Krittika…Mrigashira; exported as `ASHTOTTARI_NAKSHATRA_GROUPS`),
  with the balance from the elapsed fraction of the group. Verified against
  PyJHora and Maitreya 8, which agree on every output.

Both functions keep their signatures; recorded outputs from 5.0 will differ
and should be discarded.

### Opt-in Gana-dosha cancellation in `computeAshtakoot`

```typescript
computeAshtakoot(boy, girl, { ganaCancellation: true });
```

Default output is byte-identical to 5.0 (the reference almanac's published 36-guna
table applies no Gana cancellation, and reference-almanac parity stays the default
standard). With the flag raised, a doshic Gana score (≤ 1) is restored to the
full 6 when the two Moons' sign lords are the same graha or mutual naisargika
friends, recorded in `cancellations`: the condition set attested across
independent pandit corpora; weaker ones are documented on `AshtakootOptions`
and deliberately not encoded.

---

## Upgrading from 4.x

Three changes move numbers that 4.x produced, and one option is gone.

### Lahiri ayanamsa corrected by +38″

The library's Lahiri constant sat 38 arcseconds behind the reference almanac's: it
used `23.853211°` at J2000 (the widely-repeated 23° 51′ 11.6″ figure) where the
almanac computes `23.863801°`. The replacement was solved from the almanac's own published
values across 1950-2050, which agree on it to within 0.01″, a century-wide
baseline, so the precession polynomial is pinned too, not just the epoch
constant. Every sidereal output moves with it:

| Output | Effect |
|---|---|
| Nakshatra end-times | ~69 s later than 4.x (carries the ayanamsa once) |
| Yoga end-times | ~129 s later than 4.x (carries it twice) |
| Planetary longitudes, rashi, pada, lagna, divisionals, dashas | shifted +0.0106° |
| Tithi / karana end-times | unchanged: Moon − Sun cancels the ayanamsa |
| Raman / KP / True Chitra / Thirukanitham | moved by the same +38″; their offsets from Lahiri are preserved |

Worst-case end-time drift vs the almanac dropped from 131 s to 60 s, and the sign split
by ayanamsa exposure (nakshatra and yoga early, tithi and karana late) is gone.
If you have snapshot tests or cached charts from 4.x, expect them to need
re-pinning.

### ΔT now uses measurement, so every published time moves ~6 s

4.x took ΔT (TT − UT) entirely from Espenak-Meeus. Its post-2005 branches are an
extrapolation published in 2006, and Earth's rotation did not follow it. By
2026 the model reads about **5.9 s high**, drifting a further ~0.6 s each year.
Because this library reports *times*, that lands directly on published values.

v5 takes ΔT from the leap-second chain (`32.184 + (TAI − UTC)`, exact, and
within the 0.9 s band leap seconds maintain) wherever ΔT has actually been
measured, and resumes Espenak-Meeus beyond it carrying the offset it had
accrued. Against JPL Horizons the measured era now agrees to **0.005 s** at
every decade from 1980, where 4.x was seconds out.

| Output | Effect |
|---|---|
| Tithi / nakshatra / yoga / karana end-times | ~5.7 s later for 2025 dates, growing with the model's drift |
| Sankranti and other transit instants | same shift: it is one uniform correction, not per-element |
| Sunrise / sunset / moonrise / moonset | barely moved: the error scales against the 15°/hr sky rotation |
| Dates a panchang element is *filed under* | unchanged except where a transit sits within seconds of sunrise |

That last row is the one to know about. `computeSankrantisForYear` publishes a
date, and the date is decided by whether the transit precedes sunrise. The 2025
Tula Sankranti at Reykjavik is such a case: its margin narrowed from 7.1 s to
1.4 s. Locations at high latitude with a transit
near sunrise are where a day could flip.

### Instant-mode vara was wrong after ~19:00

`getInstantPanchang` located sunrise by searching forward from `date − 12 h`.
For an evening instant that start point is already past the morning's sunrise,
so it found *tomorrow's* and rolled the weekday back a day. Any query after
roughly 7 pm returned the previous vara, and with it the wrong Rahu Kalam,
Gulika Kalam, Yamaganda, Choghadiya, Hora, Anandadi yoga and special yogas.
`getDailyPanchang` was never affected. If you cached instant-mode results from
4.x for evening timestamps, discard them.

### `precision` removed

`precision: 'standard' | 'high'` and the `Precision` type no longer exist.
Element transitions are now solved by secant iteration, which converges to the
root rather than stopping at a fixed tolerance, so there is nothing left for the
option to select, and the tighter setting no longer buys anything. Removing it
from your options object is the whole migration; leaving it in is a type error,
not a silent no-op.

### Sunrise is single-valued per location-day

Solar rise/set is computed from a canonical anchor and cached per location-day,
so it no longer depends on which instant the caller happened to start searching
from. Values shift by ≤108 ms vs 4.x, and two calls for the same day now agree
exactly instead of differing by up to 109 ms. Windows derived proportionally
from the day length (Varjyam, Bhadra, the slot systems) move by a little more
than that. This removes an inconsistency rather than introducing an
approximation: 4.x returned a different sunrise depending on which caller asked.

### Moonrise and moonset are single-valued per location-day

The same treatment sunrise received, now applied to the Moon. `getMoonrise` /
`getMoonset` resolve through a canonical per-UTC-day cache, so an event has one
timestamp no matter which caller asks or from which instant they searched.
Published `moon.rise` / `moon.set` shift by **≤182 ms** vs 4.x. Nothing else in the
result moves, verified over 11,520 daily results across six locations and three
centuries: zero changes to any index, name, boolean, festival date or other
timestamp.

### `read*` for tables, `compute*` for the engine

`getFestivalsForYear` read a pre-built table; `getFestivalsInRange` ran the
engine. Two near-identical names, completely different inputs and semantics. v5
settles one convention across all four families (festivals, eclipses, moon
phases and muhurta):

| 4.x | v5 | what it does |
|---|---|---|
| `getFestivalsForYear` | `readFestivalsForYear` | reads a table |
| `getFestivalsForDate` | `readFestivalsForDate` | reads a table |
| `getFestivalsYearRange` | `readFestivalsYearRange` | reads a table |
| `getEclipsesForYear` / `ForDate` / `YearRange` | `readEclipsesForYear` / … | reads a table |
| `getMoonPhasesForYear` / `ForDate` / `YearRange` | `readMoonPhasesForYear` / … | reads a table |
| n/a | `readMuhurtaForYear` / `ForDate` / `YearRange` | **new**: reads a table |
| n/a | `readBestMuhurtaDays` | **new**: top-scoring days |
| `getFestivalsInRange` | `computeFestivalsInRange` | runs the engine |
| `getEclipsesInRange` | `computeEclipsesInRange` | runs the engine |
| `getMoonPhasesInRange` | `computeMoonPhasesInRange` | runs the engine |
| `findAuspiciousDates` | `computeAuspiciousDatesInRange` | runs the engine |
| `getEkadashiDatesForYear` | `computeEkadashiDatesForYear` | runs the engine |
| `getSankrantisForYear` | `computeSankrantisForYear` | runs the engine |

**Every 4.x name still works**: they are deprecated aliases pointing at the same
functions, kept through v5. Nothing breaks today; the old names will go in v6.

New single-year entry points, the shape most callers reach for first:

```ts
computeFestivalsForYear(2027, location, { timezone: 330 });
computeEclipsesForYear(2027, location, { timezone: 330 });
computeMoonPhasesForYear(2027, { timezone: 330 });
computeAuspiciousDatesForYear(2027, vivahRule, location, { timezone: 330 });
```

### `buildMuhurtaTable` + the `panchang-ts/muhurta` subpath

Festivals, eclipses and moon phases each had a builder and an engine-free
reader; muhurta had neither, so finding auspicious dates meant running the full
engine on device for every query. v5 completes the family:

```ts
// build once (build time, or first launch), then persist the JSON
import { buildMuhurtaTable, vivahRule } from 'panchang-ts';
const table = buildMuhurtaTable({
  rule: vivahRule, location: DELHI, timezoneOffsetMinutes: 330,
  startYear: 2026, endYear: 2031,
});

// read it back with no astronomy code in the bundle (~1.7 KB)
import { readBestMuhurtaDays } from 'panchang-ts/muhurta';
readBestMuhurtaDays(table, 5);   // top 5 days, highest score first
```

Only days that pass the rule are stored unless you pass `includeFailures: true`.

### Built tables are dictionary-encoded and carry `key`

`build*Table` now emits a `_dict` of unique entries with each day holding
indices, rather than repeating every localized string at every occurrence. A
10-year festival table goes from 315 KB to **89.9 KB (28.5%)**; a 10-year
moon-phase table from 106 KB to **29.7 KB (28.0%)**. Resolved output is
identical, verified across every year and both locales.

Gzip already hid most of this on the wire, so the win is **parse time and
resident memory**, which is the constraint that actually bites on Hermes.

Festival table entries also gained the stable `key` the engine has been
returning since 4.x, so a table is no longer both larger *and* less useful than
engine output.

**Tables you already cached still read.** The reader detects the format, so a v1
table built with 4.x keeps working; only `key` is unavailable from it, and comes
back as `''`.

### Published `Date`s are real instants: the flagship change

```diff
- result.sunrise.getTime()      // NOT when sunrise happened (off by the UTC offset)
- result.sunrise.getUTCHours()  // the documented 4.x idiom
+ result.sun.rise.getTime()     // correct epoch ms
+ result.sun.riseLocal          // "2025-01-14T07:09:44.172+05:30"
```

Applies to **every** `Date` in `DailyPanchangResult` and to every `TimePeriod`:
`sun.rise`, `sun.set`, `sun.nextRise`, `moon.rise`, `moon.set`, all the muhurtas
and inauspicious periods, all four slot systems, the element
`startTime`/`endTime` arrays, the eclipse contacts and sutak window. Each gains
a `*Local` companion: `sun.riseLocal`, `inauspicious.rahuKalam.startLocal`,
`angas.tithis[0].endTimeLocal`, and so on.

| you had | you now write |
|---|---|
| `r.sun.rise.getUTCHours()` | `r.sun.riseLocal.slice(11, 13)` |
| `` `${h}:${m}` `` from `getUTC*` | `r.sun.riseLocal.slice(11, 16)` |
| `r.inauspicious.rahuKalam.start.getUTCHours()` | `r.inauspicious.rahuKalam.startLocal.slice(11, 13)` |
| `r.angas.tithis[0].endTime` for display | `r.angas.tithis[0].endTimeLocal` |
| a `Date` you derived yourself | `formatInZone(d, r.timezone.offsetMinutes)` |

`getInstantPanchang` results carry **no** `*Local` fields: that call takes no
timezone, so there is no zone to render a wall clock in.

**Cost:** rendering the strings adds ~0.04 ms per daily panchang, invisible on
a cold call and ~20% of a fully cached warm one. The release warms to
**0.17 ms**, against published 4.3.1's **6.20 ms**.

### `result.timezone` is now an object

```diff
- result.timezone            // 330
+ result.timezone            // { offsetMinutes: 330, zone: 'Asia/Kolkata' }
+ result.timezone.offsetMinutes
```

`options.timezone` has always accepted `number | string`, but the result carried
only a number, so passing `'America/New_York'` produced a result that could not
say which zone produced it. `zone` is present only when you passed a zone name.

**The DST limit, now stated explicitly.** The offset is resolved **once per
call** from a reference date, so a Hindu day containing a DST transition is
computed at a single offset throughout. Correct for almost every day; on the one
or two transition days a year, times after the jump are shifted by its size.
4.x documented this as a blanket "DST resolves automatically", which was not the
whole truth.

### The result object is grouped

`DailyPanchangResult` had ~50 flat top-level fields mixing five categories.
v5 sorts them into seven groups. See [The result is grouped](#the-result-is-grouped)
for the full table. This is a large break, and it lands in the same release as
the `Date` change on purpose: migrating both at once is one pass over your read
sites, not two.

Every rename, in full:

| 4.x | v5 |
|---|---|
| `sunrise` / `sunset` / `nextSunrise` | `sun.rise` / `sun.set` / `sun.nextRise` |
| `sunriseLocal` / `sunsetLocal` / `nextSunriseLocal` | `sun.riseLocal` / `sun.setLocal` / `sun.nextRiseLocal` |
| `dayDurationMinutes` / `nightDurationMinutes` | `sun.dayDurationMinutes` / `sun.nightDurationMinutes` |
| `dinamanaMinutes` / `ratrimanaMinutes` | `sun.dinamanaMinutes` / `sun.ratrimanaMinutes` |
| `siderealSunAtSunrise` | `sun.siderealLongitude` |
| `suryaNakshatra` | `sun.nakshatra` |
| `moonrise` / `moonset` | `moon.rise` / `moon.set` |
| `moonriseLocal` / `moonsetLocal` | `moon.riseLocal` / `moon.setLocal` |
| `siderealMoonAtSunrise` | `moon.siderealLongitude` |
| `chandraRashi` | `moon.rashi` |
| `tithis` / `nakshatras` / `yogas` / `karanas` / `vara` | `angas.*` (same names) |
| `masa` / `chandramasa` / `samvat` | `calendar.*` (same names) |
| `abhijitMuhurta` / `brahmaMuhurta` / `vijayaMuhurta` | `muhurtas.abhijit` / `muhurtas.brahma` / `muhurtas.vijaya` |
| `godhuliMuhurta` / `nishitaMuhurta` | `muhurtas.godhuli` / `muhurtas.nishita` |
| `amritKala` / `madhyahna` / `pratahSandhya` / `sayahnaSandhya` | `muhurtas.*` (same names) |
| `doGhatiMuhurta` | `muhurtas.doGhati` |
| `rahuKalam` / `gulikaKalam` / `yamaganda` / `durMuhurta` | `inauspicious.*` (same names) |
| `varjyam` / `bhadra` / `gandaMula` / `panchaka` / `panchakaRahita` | `inauspicious.*` (same names) |
| `choghadiya` / `hora` | `periods.choghadiya` / `periods.hora` |
| `gowriPanchangam` | `periods.gowri` |
| `eclipse.magnitude` (disc *area*) | `eclipse.obscuration`: same value; the new `eclipse.magnitude` is the *diameter* fraction catalogues publish, and is negative for a penumbral lunar eclipse |

Unmoved: `date`, `location`, `timezone`, `ayanamsa`, `specialYogas`,
`anandadiYoga`, `festivals`, `eclipse`, `chandraBalam`, `tarabala`.

For `getInstantPanchang`: `tithi` / `nakshatra` / `yoga` / `karana` / `vara` →
`angas.*`; `siderealSun` → `sun.siderealLongitude`; `siderealMoon` →
`moon.siderealLongitude`; `suryaNakshatra` → `sun.nakshatra`; `chandraRashi` →
`moon.rashi`; `chandramasa` / `samvat` → `calendar.*`; `panchaka` / `gandaMula`
→ `inauspicious.*`.

### One rule for "not applicable": always present, `null` or `[]`

4.x used three conventions and you could not predict which you would get:
`| null` for `bhadra` / `varjyam` / `eclipse`, `?`-optional for `chandraBalam` /
`tarabala`, and an empty array for `panchakaRahita` / `festivals`. v5 has one
rule: **every field is always present**, a value that does not apply is `null`,
and a collection that does not apply is `[]`. (Since 5.1, `varjyam` is a
collection and follows the `[]` arm; see [Upgrading to 5.1, part 1](#upgrading-to-51-part-1-from-50).)

```diff
- if ('chandraBalam' in r) …        // 4.x: field absent without janmaRashi
- r.chandraBalam!.house             // and the `!` was mandatory
+ if (r.chandraBalam !== null) …    // v5: always present, null when unasked
+ r.chandraBalam?.house
```

Only `chandraBalam` and `tarabala` changed behaviour; everything else already
followed the rule. `toBeUndefined()`-style checks against them become
`toBeNull()`.

### `suryaNakshatra` is typed as a nakshatra, not a rashi

Now published as `sun.nakshatra`. Its `index` has always been 0..26 (Ashwini …
Revati). Its *type* said `RashiInfo`, documented "0 = Mesha … 11 = Meena", so
anyone indexing a 12-element rashi array by it got silent garbage for two thirds
of the year. The runtime value is unchanged; the type is now
`NakshatraIndexInfo` and TypeScript will point at the misuse.

### `_debug` removed

`DailyPanchangResult._debug` was declared in the published type and written
nowhere in the library. It never carried data. If you referenced it, it was
always `undefined`.

### Alias fields documented rather than removed

`sun.dinamanaMinutes` / `sun.dayDurationMinutes` and `sun.ratrimanaMinutes` /
`sun.nightDurationMinutes` are the same numbers under classical and English
names. Both pairs stay (consumers use both vocabularies) and the types now say
plainly that they are aliases, never independently computed.

`calendar.chandramasa` keeps its casing beside `moon.rashi` and `sun.nakshatra`.
Renaming it would break every consumer for a casing preference. The type now
documents that `calendar.masa` is the **solar** month and `calendar.chandramasa`
the **lunar** one, which was previously left to guesswork.

### Additive, but worth knowing

- `EclipseInfo` / `EclipseSubtype` are now exported. 4.x shipped
  `getUpcomingLunarEclipse` and friends without the type they return.
- `festivals[].key`: stable, language-independent festival id. Match on this,
  never on `name`.
- `bhadra.locationName`: localized display name; `bhadra.location` stays the
  machine-readable key.
- `MuhurtaScore.factors`: structured scoring inputs alongside English `reasons`.
- `BirthChart.byPlanet`: the nine placements keyed by graha.
- `eclipse.description` is now localized. Under `language: 'hi'` it was
  previously emitted in English, including inside `festivals[].description`.
- `sections` on `getDailyPanchang`: opt into a narrower, cheaper call. See
  [Performance](#performance).

---

## Features at a Glance

| Category | Features |
|---|---|
| **Pancha Anga** | Tithi, Nakshatra, Yoga, Karana, Vara, with all intra-day transitions |
| **Lunar Calendar** | Chandra Masa (Purnimanta + Amanta), Adhika (leap) detection, Vikram + Shaka Samvat |
| **Solar Calendar** | Saura Masa, Surya Nakshatra, Sankranti (transit-based) |
| **Sun & Moon** | Sunrise, Sunset, Moonrise, Moonset (Meeus apparent-upper-limb), Chandra Rashi |
| **Auspicious Muhurta** | Brahma, Abhijit, Vijaya, Godhuli, Nishita, Madhyahna, Pratah/Sayahna Sandhya, Amrit Kala |
| **Inauspicious Periods** | Rahu Kalam, Gulika Kalam, Yamaganda, Dur Muhurta, Varjyam, Ganda Mula, Bhadra Kala, Panchaka |
| **Time-Slot Systems** | Choghadiya, Gowri Panchangam (Tamil "Nalla Neram"), Hora, Do Ghati, Panchaka Rahita |
| **Special Yogas** | Anandadi (28-cycle), Amrit Siddhi, Sarvartha Siddhi, Ravi/Guru Pushya, Dwi-/Tripushkar, Jwalamukhi, Aadal, Vidaal, Ravi |
| **Festivals (80+)** | Ekadashi (Smarta/Vaishnava split), Pradosha, Sankranti, classical (Diwali/Holi/Shivaratri…), regional across 21 states + Nepal |
| **Eclipses** | Solar/lunar detection, subtype, magnitude, horizon visibility, sutak window |
| **Planetary Positions** | All 9 grahas (sidereal) with rashi, nakshatra, pada, retrograde; mean or true Rahu/Ketu |
| **Dashas** | Vimshottari (3-level), Ashtottari, Yogini, Chara, Narayan |
| **Personal Transits** | Chandra Balam, Tarabala (9-cycle), Sade Sati |
| **Birth Chart** | Lagna, Bhava under 3 house systems, D1/D2/D3/D7/D9/D10/D12/D30, Planetary Dignity |
| **Compatibility & Doshas** | Ashtakoot (36-point), Pathu Porutham (Tamil 10-fold), Mangal, Kaal Sarp (12 subtypes), Pitru |
| **Strength & Aspects** | Drishti, Shadbala (6-fold), Ashtakavarga (Bhinna + Sarva, with reductions), Bhava Bala, Argala |
| **Yogas & Karakas** | 25 named yogas (with cancellations), 7- and 8-Karaka Jaimini |
| **Annual & Sensitive** | Varshaphala (Tajik + 27 Sahams), Tithi Pravesha, Arudha padas, Hora/Ghati/Bhava/Sripati lagnas, Upagrahas |
| **KP & Prashna** | KP sub-lord at any longitude, Placidus-KP cuspal sub-lords, KP significators, Prashna chart |
| **Muhurta Engine** | Configurable scoring + 13 stock occasions (vivah, griha pravesh, namakarana, …) |
| **Calendar Conversion** | Gregorian↔Hindu, Kali Yuga year, Hindu New Year, yearly Ekadashi/Sankranti/festival listings |
| **Localization** | English + Hindi (Devanagari) |
| **Configuration** | 5 ayanamsas (Lahiri, Raman, KP, True Chitrapaksha, Thirukanitham), 2 masa systems, 3 house systems |

---

## Used By

- [dharmagya.app](https://dharmagya.app): Daily Panchang and Hindu calendar ([Play Store](https://play.google.com/store/apps/details?id=com.ishank1995.dharmagya))

---

# Feature Reference

A quick tour with runnable snippets. **Each section links to its full page on
the docs site**: every option, field, and caveat lives there.

## Pancha Anga & the daily result

📖 [Daily Panchang →](https://dharmagya.app/docs/panchang-ts/daily-panchang)

```typescript
const r = getDailyPanchang(date, location, { timezone: 330 })!;

r.angas.tithis.forEach(t => console.log(t.name, t.paksha, t.endTime));
r.angas.vara.name;                     // "Mangalawara"
r.calendar.chandramasa.isAdhika;       // true during leap months
r.muhurtas.brahma;                     // TimePeriod | null, and 9 more muhurtas
r.inauspicious.rahuKalam;              // { start, end }, and 9 more windows
r.periods.choghadiya.day[0].name;      // 16 Choghadiya + Gowri + 24 Hora slots
r.anandadiYoga.name; r.specialYogas;   // Anandadi + Amrit/Sarvartha Siddhi, …

// Single-instant snapshot:
import { getInstantPanchang } from 'panchang-ts';
const i = getInstantPanchang(new Date(), location)!;
console.log(i.angas.tithi.name, i.angas.nakshatra.name);
```

## Festivals (80+)

📖 [Festivals →](https://dharmagya.app/docs/panchang-ts/festivals)

```typescript
r.festivals.forEach(f => console.log(f.key, f.name, f.type));
// `name` is localized, so match on `key`, never on `name`:
const hasDiwali = r.festivals.some(f => f.key === 'diwali');

// Scope regional variants: 21 state slugs + 'nepal' + 'all' (default)
getDailyPanchang(jan14, chennai, { timezone: 330, region: 'tamil-nadu' });

// Pre-computed table: build once, cache the JSON, read engine-free.
import { buildFestivalsTable } from 'panchang-ts';
import { readFestivalsForYear, readFestivalsForDate } from 'panchang-ts/festivals';
```

No table ships with the package: festival dates are observer-dependent, so you
build one for your users' location and years (`npm run festivals:gen` is a
worked example).

## Eclipses & Moon Phases

📖 [Eclipses & Moon Phases →](https://dharmagya.app/docs/panchang-ts/eclipses-moon-phases)

```typescript
if (r.eclipse) {
  r.eclipse.kind; r.eclipse.subtype;       // 'solar'|'lunar', 'partial'|'total'|…
  r.eclipse.obscuration;                   // disc AREA covered, 0..1
  r.eclipse.magnitude;                     // catalogue DIAMETER fraction
  r.eclipse.sutakStart; r.eclipse.sutakEnd;
}

import { getUpcomingSolarEclipse, computeMoonPhasesInRange } from 'panchang-ts';
getUpcomingSolarEclipse(new Date(), loc, 365);
computeMoonPhasesInRange(start, end);      // precise new/quarter/full instants

// Engine-free tables: panchang-ts/eclipses and panchang-ts/moon-phases
```

## Muhurta Engine

📖 [Muhurta Engine →](https://dharmagya.app/docs/panchang-ts/muhurta)

```typescript
import { scoreMuhurta, computeAuspiciousDatesInRange, vivahRule } from 'panchang-ts';

const s = scoreMuhurta(new Date('2027-02-22T06:30:00Z'), DELHI, vivahRule, { timezone: 330 });
s.passes;           // true
s.windows;          // [{ start, end, startLocal, endLocal }]: 11:55 to 05:00 the next morning
s.score;            // 50..100 on a day that passes, 0 on one left out: for ranking
s.factors;          // structured, stable codes: localize/filter on these
s.reasons;          // diagnostic English

computeAuspiciousDatesInRange(vivahRule, start, end, DELHI, { timezone: 330 });
```

13 stock rules (vivah, griha pravesh, namakarana, …) or your own pure-data
`MuhurtaRule`. Vara × Tithi yogas (Siddha, Amrita, Dagdha, …) are scored
jointly. Pre-compute a table with `buildMuhurtaTable` and read it back through
`panchang-ts/muhurta` (~1.7 KB, no astronomy code); a table keeps the days and scores, not the windows.

**Windows.** Every stock rule has a `window`: the nakshatras, tithis and weekdays it needs, and the times it leaves
out. The day passes when some stretch of the Hindu day, sunrise to next sunrise, has them all, so a day whose good
nakshatra comes in the evening counts, and `windows` says when. What is cut out of the window, not held against the
whole day: for vivah Bhadra (Vishti), nine yogas, the four fixed karanas and gandanta; for the other rules Bhadra,
Vyatipata and Vaidhriti, but nothing of the kind for griha pravesh and vahan kharidi, whose printed times run through
Bhadra. Every window leaves out an eclipse while it is above the horizon, unless it is penumbral. Child ceremonies and
shop openings end at sunset, upanayanam after two thirds of the daylight. A rule without a `window` is scored on the
tithi, nakshatra and yoga at sunrise and passes from 50.

**Periods left out.** Each field is off unless set and gives the day score 0 with one factor of its own. The tithi and
the lunar month are read at sunrise, the Sun's sign at sunrise and at the next one, so the day of a Sankranti is out:

| Field | Leaves out | Factor code | Stock rules that set it |
|---|---|---|---|
| `excludeKharmas` | the Sun in Dhanu or Meena | `kharmas` | vivah, karnavedha |
| `excludeChaturmas` | Devshayani Ekadashi up to Devuthani Ekadashi | `chaturmas` | vivah, mundan, upanayanam, karnavedha |
| `excludeSolarMonths` | the Sun signs listed, 0 = Mesha | `solar_month` | vivah (Karka), mundan (Dakshinayana, Meena), upanayanam and aksharabhyasam (Dakshinayana) |
| `excludeLunarMonths` | the amanta months listed, 0 = Chaitra | `lunar_month` | griha pravesh (Chaitra, Ashadha to Ashwin, Pausha) |
| `excludeAdhikaMasa` | an adhika month | `adhika_masa` | all but naming, first rice, seemantham and travel |
| `excludeAmavasya` | Amavasya at sunrise | `amavasya` | griha pravesh |
| `excludePitruPaksha` | Pitru Paksha | `pitru_paksha` | vahan kharidi |
| `excludeCombustion` | the asta of Venus or Jupiter, and three days on each side | `venus_combust`, `jupiter_combust` | vivah, griha pravesh, mundan, upanayanam |
| `excludeEclipse` | the whole of a day with an eclipse, seen from there or not | `eclipse` | namakarana, mundan, upanayanam |
| `window` | days without a window, or on another weekday | `no_window`, `weekday` | all |

No season bars naming, first rice, seemantham or travel; published lists have days for them all year. Vidyarambh
(Vijayadashami is in Chaturmas) and shop openings leave out only an adhika month.

Asta is worked out for the place: the planet is combust while it cannot be seen in the twilight of dusk or dawn, so
its first and last day can differ by a few days between cities.

How the rules compare with the reference almanac:

| | Published days found, Mumbai 2025 to 2027 | Days it does not list | Printed windows matched within 2.5 minutes, Delhi |
|---|---|---|---|
| vivah | 231 of 233 | 2 | 101 of 104, 2022 to 2027 |
| griha pravesh | 121 of 121 | 1 | 50 of 51, 2024 to 2027 |
| vahan kharidi | 311 of 311 | 0 | 53 of 53, 2026 to 2027 |

The Mumbai lists are also what these three rules were tuned on, so other years may match a little less well.
The other ten rules follow the texts and what several published lists share. Those lists differ among themselves, so
treat these ten as one careful reading, not as the almanac's.

The seasons are North Indian. The almanac's housewarming days go by the lunar month, so some fall in Kharmas or in
Kartika before Devuthani; for the stricter custom, or for Tamil weddings, change the rule:

```typescript
const strictHousewarming = { ...grihaPraveshRule, excludeKharmas: true, excludeChaturmas: true };
const tamilWedding = {
  ...vivahRule, excludeKharmas: false, excludeChaturmas: false,
  excludeSolarMonths: [3, 5, 8],   // Aadi, Purattasi, Margazhi; Panguni and Aavani stay
};
const daylightWedding = { ...vivahRule, window: { ...vivahRule.window, daylightShare: 1 } };   // ends at sunset
```

Not checked: the lagna (rising sign) of the moment, and the birth stars of the people concerned.

## Planetary Positions & Birth Charts

📖 [Birth Charts →](https://dharmagya.app/docs/panchang-ts/birth-chart)

```typescript
import {
  computePlanetaryPositions, computeLagna, computeBhava,
  computeRashiChart, computeNavamsa, computeDivisionalChart, computeDignity,
} from 'panchang-ts';

const g = computePlanetaryPositions(new Date(), 'lahiri');
g.jupiter.rashi.name; g.jupiter.nakshatra.pada; g.saturn.isRetrograde;

const d1 = computeRashiChart(birth, loc);       // houseSystem: whole-sign | equal | placidus-kp
d1.byPlanet.Mars.house;                          // keyed lookup, no linear scan
const d9 = computeNavamsa(birth, loc);           // + D2/D3/D7/D10/D12/D30
computeDignity('Mars', 9);                       // 'exalted'
```

## Dashas & Personal Transits

📖 [Dashas & Transits →](https://dharmagya.app/docs/panchang-ts/dashas)

```typescript
import {
  computeVimshottariDashaFromBirth, computeVimshottariPratyantar,
  computeAshtottariDasha, computeYoginiDasha, computeCharaDasha,
  computeNarayanDasha, computeSadeSati,
} from 'panchang-ts';

const vim = computeVimshottariDashaFromBirth(birth, 'lahiri');   // 3-level
computeSadeSati(natalMoonRashiIndex, new Date());
// Daily transits: pass janmaRashi / janmaNakshatra to getDailyPanchang
// and read r.chandraBalam / r.tarabala.
```

## Strength, Yogas & Karakas

📖 [Strength, Yogas & Karakas →](https://dharmagya.app/docs/panchang-ts/strength-yogas)

```typescript
import {
  computeAspects, computeShadbala, computeBhavaBala,
  computeAshtakavarga, computeYogas, computeJaiminiKarakas,
} from 'panchang-ts';

computeShadbala(birth, loc);                        // 6-fold, in Virupas
computeAshtakavarga(d1, { reductions: true });      // Bhinna + Sarva + Sodhana
computeYogas(d1);                                   // ~25 named, with bhanga
computeJaiminiKarakas(d1, { variant: '8-jaimini' });
```

## Compatibility & Doshas

📖 [Matching & Doshas →](https://dharmagya.app/docs/panchang-ts/matching-doshas)

```typescript
import {
  computeAshtakoot, computePathuPorutham,
  computeMangalDosha, computeMangalCompatibility, computeKaalSarp, computePitruDosha,
} from 'panchang-ts';

computeAshtakoot({ rashi: 4, nakshatra: 9 }, { rashi: 0, nakshatra: 1 });
// → { totalScore: 0..36, koots: KootScore[8], cancellations: string[] }
// Opt-in Gana-dosha cancellation (default off, preserves almanac 36-guna parity):
computeAshtakoot(boy, girl, { ganaCancellation: true });

computeMangalCompatibility(boyChart, girlChart);   // Manglik is a PAIRWISE verdict
computeKaalSarp(d1);                               // 12 subtypes by Rahu's house
```

## Annual Charts, Sensitive Points, KP & Prashna

📖 [Annual Charts →](https://dharmagya.app/docs/panchang-ts/annual-charts) ·
[KP & Prashna →](https://dharmagya.app/docs/panchang-ts/kp-prashna)

```typescript
import {
  computeVarshaphala, computeTithiPravesha, computeArudhas,
  computeHoraLagna, computeGhatiLagna, computeBhavaLagna, computeSripatiLagna,
  computeUpagrahas, computeArgala,
  computeKpSubLord, computeKpCuspalSubLords, computeKpSignificators,
  computePrashnaChart,
} from 'panchang-ts';

const v = computeVarshaphala(birth, 30, loc);      // Tajik + Muntha + 27 Sahams
computeTithiPravesha(birth, 30, loc);              // natal tithi's Sun-Moon separation returns
computeKpSubLord(45.5).subLord;                    // 243 sub-divisions
computePrashnaChart(questionTime, querentLoc);     // horary, Placidus-KP default
```

## Calendar Conversion

📖 [Calendar Conversion →](https://dharmagya.app/docs/panchang-ts/calendar-conversion)

```typescript
import {
  convertGregorianToHindu, convertHinduToGregorian,
  getKaliYugaYear, getHinduNewYear,
  computeEkadashiDatesForYear, computeSankrantisForYear,
} from 'panchang-ts';

convertHinduToGregorian(
  { vikramSamvat: 2083, masaIndex: 0, paksha: 'shukla', pakshaTithi: 9 },
  DELHI, { timezone: 330 },
);                                                  // → Date[] (Rama Navami VS 2083)
getHinduNewYear(2026, 'tamil-nadu', DELHI, { timezone: 330 });  // region-aware
```

## Localization & Configuration

📖 [Options & Localization →](https://dharmagya.app/docs/panchang-ts/localization)

```typescript
const hi = getDailyPanchang(date, loc, { timezone: 330, language: 'hi' })!;
hi.angas.tithis[0].name;       // "कृष्ण चतुर्दशी"
hi.angas.vara.englishName;     // "Tuesday", englishName always English

// All options: timezone (number | IANA string), ayanamsa (5), language (en|hi),
// masaSystem (purnimanta|amanta), region, computeEndTimes, sections,
// janmaRashi, janmaNakshatra.
```

Machine-readable keys never change with language: match on `festival.key`,
`bhadra.location`, `eclipse.kind`, `factors[].code`; render `name` /
`locationName` / `description` / `reasons`.

## Types & Exports

📖 [Types & Exports →](https://dharmagya.app/docs/panchang-ts/types): the key
interfaces (`TithiInfo`, `FestivalInfo`, `EclipseInfo`, `GrahaPosition`, …) and
the complete export list of the main entry and the four engine-free subpaths
(`panchang-ts/festivals`, `/eclipses`, `/moon-phases`, `/muhurta`).

---

## React Native / Hermes

Works with Expo and bare React Native (Hermes engine). Pass `timezone` as a
**number**: IANA strings need `Intl`, which older Hermes versions lack.

Two-pass rendering pattern for smooth UI:

```typescript
import { getDailyPanchang } from 'panchang-ts';
import { InteractionManager } from 'react-native';

// Pass 1 (cheapest useful result): elements, slots, muhurtas (~0.25 ms).
const fast = getDailyPanchang(date, location, {
  timezone: 330,
  sections: [],
  computeEndTimes: false,
});
setState(fast);

// Pass 2 (background): everything (~0.41 ms).
InteractionManager.runAfterInteractions(() => {
  setState(getDailyPanchang(date, location, { timezone: 330 }));
});
```

---

## Accuracy

📖 [Full accuracy notes →](https://dharmagya.app/docs/panchang-ts/accuracy)

9,263 tests across 149 files, including fixtures cross-verified against reference
panchang calculations spanning 2025-2026 across 10 Indian cities plus New York,
London, Sydney, Dubai, Singapore (diaspora fixtures cover DST on
`America/New_York`).

| Element | Accuracy |
|---|---|
| Sunrise / Sunset | ≤29 s observed vs reference minute-midpoint (±45 s tolerance) |
| Moonrise / Moonset | Meeus apparent-upper-limb (refraction + parallax); ~3-5 min vs simpler-horizon authorities is expected |
| Tithi / Nakshatra / Yoga / Karana names | Exact match vs reference |
| Tithi / Nakshatra / Yoga / Karana end-times | ≤60 s vs the reference almanac across all 20 audited comparisons |
| Ayanamsa (Lahiri) | Reproduces the reference almanac's published value to ~0.01″ across 1950-2050 |
| Ayanamsa (KP) | Swiss Ephemeris definition, 23.7602° at J2000 |
| Ayanamsa (True Chitrapaksha) | Keeps Spica at 180° to 0.01″, 1900-2100 (mean place, no aberration) |
| Planetary positions (Sun-Saturn) | ±0.02° sidereal |
| Planetary positions (Rahu/Ketu) | ≤0.5° mean node, ≤0.6° true node (typical) |
| Lagna sidereal longitude | Cross-checked against Jagannath Hora reference charts |
| D1 / D9 house placement | Exact match vs reference for 9-graha placement |
| Ashtakoot total | ±1 point per pair across 30+ matched pairs |
| Varjyam windows | count + position vs the reference almanac over a 61-day / two-nakshatra-cycle sweep, ≤2 min (62/62 windows) |
| Sade Sati arc start/end | ±1-2 days vs authoritative ephemerides |

**Known limits**, where no published rule settles the question:

- **`thirukanitham`** is Lahiri plus 66″. No outside source for that offset is known, so treat it as unverified.
- **Pradosh** is left out of a fortnight whose Trayodashi touches no evening window (3 at Delhi from 2000 to 2040).
- **Guru Purnima** is the day with Purnima at sunrise, however briefly. In 2007 it lasted 37 minutes
  and another almanac took the day before.
- **Odisha's new year** ends the day at 22:00 local mean time, an hour fitted to the reference almanac's
  Bhubaneswar dates, so distant cities can differ by a day. In 2024 it gives 13 April, as that almanac
  does, while the state's holiday list and the Puri temple had 14 April.
- **Raja Parba** follows the classical Sun of most Odia almanacs, which differ by about an hour, and
  the sunrise-to-sunrise day at Puri. It keeps Odisha's date everywhere. The general `sankranti` entry
  follows the modern Sun where you are, so the two can be a day apart: Raja Sankranti is a day later in
  Odisha in some years (2035 and 2039), in New York in about every second one (2024 and 2025). That hour leaves some doubt: for 2035
  the library gives 16 June and one projected calendar 15 June.
- **A Sankranti at night** belongs to the day that is ending if it comes before the middle of the night,
  and to the next day if later. For Makara, Puthandu and the three Bihus sunset is the limit instead. Region
  `odisha` ends the day at 22:00 local mean time, for every Sankranti: Karka 2026 is on 17 July there and on
  the 16th elsewhere. No source states that hour; it fits the reference almanac's Odia calendars.
- **Regional calendars** of the reference almanac differ from its Hindu calendar in some years. Region `kerala`
  has Maha Navami and Vijayadashami by the tithi at sunrise, 20 and 21 October in 2026, a day after the
  others. The southern states also have `ayudha_puja`, Navami at sunrise, listed for `all` too.
- **Yajur Upakarma** needs Purnima for six muhurtas after sunrise, else it is the day before. It and Rig
  Upakarma move about ten days earlier when an eclipse or a Sankranti spoils the day. The published dates
  bracket these limits but do not settle them for every year, and the almanac's own page for Jandhyala Purnima has 28 August 2026, its Telugu calendar and
  the library the 27th.
- **Bathukamma** opens on the last new moon before Navaratri. When Ashwin is doubled that is in October,
  as most reports of 2020 have it (the 16th). Some priests' associations resolved on 17 September that
  year, then a month's pause, and the town of Vemulawada kept it so; the library does not list that day.
  It ends (Saddula) on the first day with Ashtami at sunrise, or on the ninth day when that is a day
  sooner and Ashtami has begun by its sunset. No source states this rule; it fits the main dates of 2014
  to 2027 but for 2025, where the state gave 30 September and most reports have the 29th. Practice also
  split in 2016 and 2021, and some towns end on the seventh day.
- **Nepal's new year** is the civil date of the Mesha transit. One projected table puts 2032 (transit
  at 22:31) a day later.
- **Sade Sati** joins retrograde exits shorter than 90 days into one arc, but a date inside such an
  exit reads inactive, with `nextArcStart` at the return.

**Festival dating** follows the reference almanac's day choice when a tithi
touches two days: the first of two sunrise days (the later one for the Teej and
Gangaur Tritiya vratas and Rath Yatra); the day holding more of madhyahna (Ganesh
and Vinayaka Chaturthi), of aparahna (Mahalaya, Bhai Dooj), of pradosha (Diwali,
Dhanteras, Pradosh vrat) or of the nishita muhurta (Shivaratri, Sharad Purnima); the
first whose midday (Vasant Panchami) or aparahna (both Vat Savitri vratas) follows the
tithi's start; three muhurtas after sunrise for Raksha Bandhan,
Nag Panchami and Akshaya Tritiya, six for Yajur Upakarma; the Holika Dahan ladder, with Holi on
the next day; Chhath counted from its Shashthi. Rules with few published years to
check against can still drift ±1 day. The exact list is
[documented](https://dharmagya.app/docs/panchang-ts/accuracy#festival-tradeoff).

**Detection conventions:** Aadal / Vidaal follow the classical Moon-from-Sun
nakshatra-distance rule, not the Tamil-Vakya weekday rule. Varjyam lists every
window whose start falls in the Hindu day (the almanac's attribution; Mula carries two
tyajya spells). Do Ghati does not rotate by weekday.

---

## Performance

📖 [Full performance notes →](https://dharmagya.app/docs/panchang-ts/performance)

Measured at Pune, Apple M-series, Node (median of 11 processes, the three builds
interleaved). **Distinct days** is the calendar-scan cost; **same day repeated** is
what a UI re-rendering one date sees. The last two columns are the published 5.3.0
and 4.3.1 packages, benchmarked beside this release.

| `getDailyPanchang` call | Distinct days | Same day repeated | 5.3.0 (distinct) | 4.3.1 (distinct) |
|---|---|---|---|---|
| Default (all sections + end-times) | **~0.30 ms** | **~0.10 ms** | ~0.41 ms | ~5.83 ms |
| `sections: []` + `computeEndTimes: false` | ~0.16 ms | ~0.05 ms | ~0.26 ms | n/a |
| `getInstantPanchang` | ~0.13 ms | ~0.02 ms | ~0.22 ms | ~0.44 ms |

**A default day is ~1.4× cheaper than 5.3.0 and ~20× cheaper than 4.3.1**, a
repeated day ~1.9× and ~66×. The levers:

- **`sections`** skips the optional ephemeris-backed blocks (`'festivals'`,
  `'eclipse'`, `'moonTimes'`, `'lunarWindows'`). A narrowed call's values equal
  the full call's and omitted sections sit at their documented `null` / `[]`,
  with three couplings: `'festivals'` also fills `moon.rise` and
  `inauspicious.bhadra`, which it needs, and the Surya/Chandra Grahan entry in
  `festivals` comes with `'eclipse'`, so `['festivals']` alone omits it.
- **`computeEndTimes: false`** drops the published end times and the yoga and
  karana transition searches (`specialYogas` still covers the whole day);
  ~2-5%. Use it to drop fields you don't want, not to go faster.

Range helpers narrow internally: `computeEkadashiDatesForYear` **~16 ms/year**
(5.3.0: ~19, 4.3.1: ~2,410), `computeFestivalsInRange` **~79 ms/year** (~136, ~2,230),
`computeSankrantisForYear` **~2.8 ms/year** (~3.3, ~160). Solar rise/set events are
cached process-wide (bounded, 20k entries), which also makes them
single-valued.

One deliberate regression: raw chart primitives (`computeRashiChart`,
`computeNavamsa`) cost ~0.18 ms vs ~0.10 in 4.3.1 (5.3.0: ~0.32), the price of an
order-of-magnitude accuracy gain against JPL DE441. `computeShadbala` /
`computeBhavaBala` went the other way, ~3.6× to 3.7× faster than 4.3.1.

---

## Error Handling

📖 [Errors & Compatibility →](https://dharmagya.app/docs/panchang-ts/errors)

```typescript
import { PanchangError } from 'panchang-ts';

try {
  getDailyPanchang(date, location, options);
} catch (e) {
  if (e instanceof PanchangError) {
    console.error(e.code);     // e.g. 'INVALID_LATITUDE', 'INVALID_TIMEZONE'
    console.error(e.message);
  }
}
```

Error codes: `INVALID_DATE`, `INVALID_LATITUDE`, `INVALID_LONGITUDE`,
`INVALID_ELEVATION`, `INVALID_TIMEZONE`, `INVALID_AYANAMSA`, `INVALID_INPUT`,
`TIMEZONE_RESOLUTION_FAILED`, `NO_SUNRISE`, `NO_SUNSET`, `SEARCH_DIVERGED`,
`CIRCUMPOLAR` and `PLACIDUS_DIVERGED` (Placidus-KP houses beyond the polar
circles, |latitude| above about 66.56°; whole-sign and equal houses still work
there), `SAHAM_DEPENDENCY_ERROR` (an internal Varshaphala saham ordering fault).

**Polar locations.** `getDailyPanchang` and `getInstantPanchang` return `null`
rather than throwing: the Hindu day is undefined when sunrise can't be
computed, including on the civil day a polar night or midnight sun ends,
whose first sunrise belongs to the next day. The low-level `getSunrise` /
`getSunset` primitives still throw
`PanchangError(NO_SUNRISE)` / `PanchangError(NO_SUNSET)` for direct callers
who need the precise reason. `getMoonrise` / `getMoonset` return `null` (normal
for the Moon).

---

## Compatibility

| Environment | Support |
|---|---|
| Node.js ≥ 22 (per the package `engines` field) | Supported |
| React Native (Hermes) | Supported (pass `timezone` as number) |
| Expo (managed + bare) | Supported |
| Browser (modern, ESM) | Supported |
| Browser (legacy / IE) | Not supported |

The build targets ES2020 (ESM + CJS, full `.d.ts`), has **zero runtime
dependencies**, and is `sideEffects: false`.

---

## Acknowledgements

As of v5 the package has **no runtime dependencies**: the ephemeris, ΔT model
and event searches are the library's own. Two projects still deserve credit:
[astronomy-engine](https://github.com/cosinekitty/astronomy) by Don Cross (MIT),
the runtime engine through 4.x and now the dev-time baseline the own ephemeris
is tested against, and the algorithms of Jean Meeus's *Astronomical Algorithms*,
which underpin the rise/set and node models.

## License

MIT
