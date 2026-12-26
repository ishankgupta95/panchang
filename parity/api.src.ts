/**
 * The public API stage: calls to the package's public functions with the results the TypeScript
 * gives, in one JSON file that every language replays through its own public API. The dump calls
 * internal packages, so it cannot see a public function that swaps two arguments or drops one.
 *
 * An argument is plain JSON, in the order of the TypeScript signature, except for these objects:
 *
 *   {"$date": iso}                    an instant
 *   {"$result": id, "path": [...]}    the result of an earlier call, or a value inside it
 *   {"$stockRule": occasion}          a stock muhurta rule
 *   {"$siderealMoon": ayanamsa}       a function of an instant: the Moon's sidereal longitude
 *   {"$tropicalMoon": d}              a function of an instant: Lahiri longitude + ayanamsa + d
 *   {"$tropicalSun": d}               the same for the Sun
 *   {"$name": prefix}                 a function that puts the prefix before its argument
 *
 * `null` stands for an argument or option left out. A `result` is what `JSON.stringify` writes, with
 * `null` for undefined, a sorted array for a Set and {"_error": code} for an error. A RangeError or
 * TypeError has no code of its own and is written as INVALID_INPUT.
 */
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';

import * as root from '../source/ts/src/index';
import * as eclipses from '../source/ts/src/calendar/eclipsesTable';
import * as festivals from '../source/ts/src/calendar/festivalsTable';
import * as moonPhases from '../source/ts/src/calendar/moonPhasesTable';
import * as muhurta from '../source/ts/src/muhurta/muhurtaTable';

type Json = null | boolean | number | string | readonly Json[] | { readonly [key: string]: Json };
interface Call { id: string; fn?: string; value?: string; args?: readonly Json[] }

const REPO = process.env['PARITY_REPO'] ?? process.cwd();
const GOLDEN = join(process.env['GOLDENS_OUT'] ?? join(REPO, 'testdata', 'goldens'), 'api', 'api-golden.json');

const API: Record<string, unknown> = { ...root, ...eclipses, ...festivals, ...moonPhases, ...muhurta };

// ── Running a call ─────────────────────────────────────────────────────────

const results = new Map<string, unknown>();

function revive(v: Json): unknown {
  if (v === null || typeof v !== 'object') return v ?? undefined;
  if (Array.isArray(v)) return v.map(revive);
  const o = v as Record<string, Json>;
  const key = Object.keys(o)[0] ?? '';
  const arg = o[key];
  switch (key) {
    case '$date': return new Date(arg as string);
    case '$result': {
      if (!results.has(arg as string)) throw new Error(`no earlier call ${String(arg)}`);
      return ((o['path'] ?? []) as (string | number)[])
        .reduce<unknown>((at, k) => (at as Record<string, unknown>)[k], results.get(arg as string));
    }
    case '$stockRule': return root.STOCK_MUHURTA_RULES[arg as string];
    case '$siderealMoon': return (d: Date) => root.getSiderealMoonLongitude(d, arg as root.AyanamsaType);
    case '$tropicalMoon':
      return (d: Date) => root.getSiderealMoonLongitude(d, 'lahiri') + root.getAyanamsa(d, 'lahiri') + (arg as number);
    case '$tropicalSun':
      return (d: Date) => root.getSiderealSunLongitude(d, 'lahiri') + root.getAyanamsa(d, 'lahiri') + (arg as number);
    case '$name': return (x: number | string) => `${String(arg)}${x}`;
    default: return Object.fromEntries(Object.entries(o).filter(([, x]) => x !== null).map(([k, x]) => [k, revive(x)]));
  }
}

function run(call: Call): Json {
  let out: unknown;
  if (call.value !== undefined) {
    out = API[call.value];
    if (out === undefined) throw new Error(`${call.id}: the package exports no ${call.value}`);
  } else {
    const fn = API[call.fn ?? ''];
    if (typeof fn !== 'function') throw new Error(`${call.id}: the package exports no function ${String(call.fn)}`);
    try {
      out = (fn as (...a: unknown[]) => unknown)(...(call.args ?? []).map(revive));
    } catch (e) {
      if (e instanceof root.PanchangError) return { _error: e.code };
      if (e instanceof RangeError || e instanceof TypeError) return { _error: 'INVALID_INPUT' };
      throw e;
    }
  }
  results.set(call.id, out);
  const text = JSON.stringify(out ?? null, (_key, v: unknown) => {
    if (typeof v === 'number' && !Number.isFinite(v)) throw new Error(`${call.id}: a non-finite number`);
    return v instanceof Set ? [...v].sort((a, b) => Number(a) - Number(b)) : v;
  });
  return JSON.parse(text) as Json;
}

// ── The calls ──────────────────────────────────────────────────────────────

const calls: Call[] = [];
/** Pairs of calls whose results must differ: proof that the changed argument reaches the answer. */
const mustDiffer: [string, string][] = [];

const D = (iso: string): Json => ({ $date: iso });
const R = (id: string, ...path: (string | number)[]): Json => (path.length ? { $result: id, path } : { $result: id });

function call(id: string, fn: string, ...args: Json[]): void {
  calls.push({ id, fn, args });
}
/** A second call to a function, whose answer has to differ from the call named by `from`. */
function vary(from: string, id: string, fn: string, ...args: Json[]): void {
  call(id, fn, ...args);
  mustDiffer.push([from, id]);
}

const PUNE = { latitude: 18.5204, longitude: 73.8567 };
const VARANASI = { latitude: 25.3176, longitude: 82.9739, elevation: 81 };
const NEW_YORK = { latitude: 40.7128, longitude: -74.006 };
const SYDNEY = { latitude: -33.8688, longitude: 151.2093 };
const TROMSO = { latitude: 69.6492, longitude: 18.9553 };
const IST = 330;
const NYC = 'America/New_York';
const AYANAMSAS = ['lahiri', 'raman', 'krishnamurti', 'true-chitra', 'thirukanitham'] as const;

for (const name of Object.keys(API).filter((k) => typeof API[k] !== 'function').sort()) {
  calls.push({ id: `value/${name}`, value: name });
}

// Location and time. The mode has no default outside TypeScript, so it is always given.
call('reference/traditional', 'referenceLocation', 'traditional');
vary('reference/traditional', 'reference/modern', 'referenceLocation', 'modern');
call('resolve/traditional', 'resolveLocation', null, 'traditional');
vary('resolve/traditional', 'resolve/modern', 'resolveLocation', null, 'modern');
vary('resolve/traditional', 'resolve/own', 'resolveLocation', NEW_YORK, 'modern');
call('resolve/bad-latitude', 'resolveLocation', { latitude: 91, longitude: 0 }, 'modern');
call('format/ist', 'formatInZone', D('2026-03-08T06:59:59.999Z'), IST);
vary('format/ist', 'format/marquesas', 'formatInZone', D('2026-03-08T06:59:59.999Z'), -570);

// The day and the instant
const DAY = D('2026-01-14T06:00:00.000Z');
call('daily/pune', 'getDailyPanchang', DAY, PUNE, { timezone: IST });
vary('daily/pune', 'daily/every-option', 'getDailyPanchang', DAY, PUNE, {
  timezone: 'Asia/Kolkata', ayanamsa: 'raman', language: 'hi', masaSystem: 'amanta', computeEndTimes: true,
  janmaRashi: 4, janmaNakshatra: 11, region: 'tamil-nadu',
});
vary('daily/pune', 'daily/no-end-times', 'getDailyPanchang', DAY, PUNE, { timezone: IST, computeEndTimes: false });
vary('daily/pune', 'daily/no-sections', 'getDailyPanchang', DAY, PUNE, { timezone: IST, sections: [] });
vary('daily/no-sections', 'daily/festivals-only', 'getDailyPanchang', DAY, PUNE, { timezone: IST, sections: ['festivals'] });
vary('daily/no-sections', 'daily/two-sections', 'getDailyPanchang', DAY, PUNE, { timezone: IST, sections: ['moonTimes', 'lunarWindows'] });
call('daily/all-sections', 'getDailyPanchang', DAY, PUNE, { timezone: IST, sections: ['festivals', 'eclipse', 'moonTimes', 'lunarWindows'] });
call('daily/new-york-spring-forward', 'getDailyPanchang', D('2026-03-08T17:00:00.000Z'), NEW_YORK, { timezone: NYC });
call('daily/sydney-autumn-back', 'getDailyPanchang', D('2026-04-05T02:00:00.000Z'), SYDNEY, { timezone: 'Australia/Sydney', sections: ['eclipse'] });
call('daily/varanasi-eclipse', 'getDailyPanchang', D('2009-07-22T06:00:00.000Z'), VARANASI, { timezone: IST, sections: ['eclipse'] });
call('daily/polar-day', 'getDailyPanchang', D('2026-06-21T10:00:00.000Z'), TROMSO, { timezone: 'Europe/Oslo' });
call('daily/bad-location', 'getDailyPanchang', DAY, { latitude: 0, longitude: 181 }, { timezone: IST });
call('daily/bad-zone', 'getDailyPanchang', DAY, PUNE, { timezone: 'Asia/Nowhere' });
call('daily/bad-janma', 'getDailyPanchang', DAY, PUNE, { timezone: IST, janmaRashi: 12 });
call('instant/pune', 'getInstantPanchang', DAY, PUNE);
vary('instant/pune', 'instant/every-option', 'getInstantPanchang', DAY, PUNE, {
  ayanamsa: 'krishnamurti', language: 'hi', masaSystem: 'amanta', computeEndTimes: false,
  janmaRashi: 7, janmaNakshatra: 3, region: 'kerala',
});
vary('instant/pune', 'instant/sydney', 'getInstantPanchang', DAY, SYDNEY);
call('instant/bad-location', 'getInstantPanchang', DAY, { latitude: -91, longitude: 0 });

// Rise and set. The limit has no default outside TypeScript, so it is always given.
for (const [fn, polar] of [
  ['getSunrise', '2026-06-01T00:00:00.000Z'], ['getSunset', '2026-06-01T00:00:00.000Z'],
  ['getMoonrise', '2026-06-13T00:00:00.000Z'], ['getMoonset', '2026-06-27T00:00:00.000Z'],
] as const) {
  call(`${fn}/pune`, fn, DAY, PUNE, 2);
  vary(`${fn}/pune`, `${fn}/new-york`, fn, DAY, NEW_YORK, 2);
  vary(`${fn}/pune`, `${fn}/later`, fn, D('2026-01-20T00:00:00.000Z'), PUNE, 2);
  call(`${fn}/polar-short-limit`, fn, D(polar), TROMSO, 1);
  vary(`${fn}/polar-short-limit`, `${fn}/polar-long-limit`, fn, D(polar), TROMSO, 80);
}
for (const a of AYANAMSAS) {
  call(`ayanamsa/${a}`, 'getAyanamsa', DAY, a);
  call(`sidereal-sun/${a}`, 'getSiderealSunLongitude', DAY, a);
  call(`sidereal-moon/${a}`, 'getSiderealMoonLongitude', DAY, a);
  if (a !== 'lahiri') for (const q of ['ayanamsa', 'sidereal-sun', 'sidereal-moon']) mustDiffer.push([`${q}/lahiri`, `${q}/${a}`]);
}
call('ayanamsa/default', 'getAyanamsa', DAY);
vary('ayanamsa/lahiri', 'ayanamsa/1900', 'getAyanamsa', D('1900-01-01T00:00:00.000Z'), 'lahiri');

// Charts: two births that share nothing, the second with every option set
const BIRTH_A = D('1990-05-15T04:30:00.000Z');
const BIRTH_B = D('1985-11-03T21:07:42.250Z');
const OPTIONS_B = { ayanamsa: 'raman', language: 'hi', houseSystem: 'placidus-kp', nodeType: 'true' };
for (const [name, fn] of [
  ['rashi', 'computeRashiChart'], ['navamsa', 'computeNavamsa'], ['bhava', 'computeBhava'],
  ['shadbala', 'computeShadbala'], ['bhava-bala', 'computeBhavaBala'], ['upagrahas', 'computeUpagrahas'],
  ['kp-cusps', 'computeKpCuspalSubLords'], ['prashna', 'computePrashnaChart'],
] as const) {
  call(`${name}/a`, fn, BIRTH_A, PUNE);
  vary(`${name}/a`, `${name}/a-options`, fn, BIRTH_A, PUNE, OPTIONS_B);
  vary(`${name}/a-options`, `${name}/b`, fn, BIRTH_B, NEW_YORK, OPTIONS_B);
}
call('bhava/equal', 'computeBhava', BIRTH_A, PUNE, { houseSystem: 'equal' });
mustDiffer.push(['bhava/a', 'bhava/equal']);
call('rashi/polar-placidus', 'computeRashiChart', BIRTH_A, TROMSO, { houseSystem: 'placidus-kp' });
call('rashi/bad-location', 'computeRashiChart', BIRTH_A, { latitude: 95, longitude: 0 });
for (const d of ['D2', 'D3', 'D7', 'D9', 'D10', 'D12', 'D30']) {
  call(`divisional/${d}`, 'computeDivisionalChart', BIRTH_A, PUNE, d);
  if (d !== 'D2') mustDiffer.push(['divisional/D2', `divisional/${d}`]);
}
vary('divisional/D10', 'divisional/D10-options', 'computeDivisionalChart', BIRTH_B, NEW_YORK, 'D10', OPTIONS_B);
for (const fn of ['computeLagna', 'computeHoraLagna', 'computeGhatiLagna', 'computeBhavaLagna', 'computeSripatiLagna']) {
  call(`${fn}/a`, fn, BIRTH_A, PUNE);
  vary(`${fn}/a`, `${fn}/a-raman`, fn, BIRTH_A, PUNE, 'raman');
  vary(`${fn}/a`, `${fn}/a-hi`, fn, BIRTH_A, PUNE, 'lahiri', 'hi');
  vary(`${fn}/a-raman`, `${fn}/b`, fn, BIRTH_B, NEW_YORK, 'raman', 'en');
}
call('sripati-cusps/a', 'computeSripatiLagna', BIRTH_A, PUNE, null, null, { includeCusps: true });
vary('sripati-cusps/a', 'sripati-cusps/b', 'computeSripatiLagna', BIRTH_B, NEW_YORK, 'raman', 'hi', { includeCusps: true });
call('planets/a', 'computePlanetaryPositions', BIRTH_A, 'lahiri');
vary('planets/a', 'planets/a-raman', 'computePlanetaryPositions', BIRTH_A, 'raman');
vary('planets/a', 'planets/a-named', 'computePlanetaryPositions', BIRTH_A, 'lahiri', { $name: 'nakshatra ' }, { $name: 'rashi ' });
vary('planets/a', 'planets/a-true-node', 'computePlanetaryPositions', BIRTH_A, 'lahiri', null, null, 'true');
for (const [name, fn] of [['varshaphala', 'computeVarshaphala'], ['tithi-pravesha', 'computeTithiPravesha']] as const) {
  call(`${name}/a-36`, fn, BIRTH_A, 36, PUNE);
  vary(`${name}/a-36`, `${name}/a-37`, fn, BIRTH_A, 37, PUNE);
  vary(`${name}/a-36`, `${name}/a-36-options`, fn, BIRTH_A, 36, PUNE, OPTIONS_B);
}

// Readings of a chart
for (const c of ['a', 'b'] as const) {
  const chart = R(`rashi/${c}`);
  call(`argala/${c}`, 'computeArgala', chart);
  vary(`argala/${c}`, `argala/${c}-trikona`, 'computeArgala', chart, { includeTrikonargala: true });
  call(`arudhas/${c}`, 'computeArudhas', chart);
  vary(`arudhas/${c}`, `arudhas/${c}-hi`, 'computeArudhas', chart, 'hi');
  call(`ashtakavarga/${c}`, 'computeAshtakavarga', chart);
  vary(`ashtakavarga/${c}`, `ashtakavarga/${c}-reduced`, 'computeAshtakavarga', chart, { reductions: true });
  call(`aspects/${c}`, 'computeAspects', chart);
  vary(`aspects/${c}`, `aspects/${c}-nodes`, 'computeAspects', chart, { nodeAspects: '5-and-9' });
  call(`karakas/${c}`, 'computeJaiminiKarakas', chart);
  vary(`karakas/${c}`, `karakas/${c}-eight`, 'computeJaiminiKarakas', chart, { variant: '8-jaimini' });
  call(`kaal-sarp/${c}`, 'computeKaalSarp', chart);
  call(`mangal/${c}`, 'computeMangalDosha', chart);
  call(`pitru/${c}`, 'computePitruDosha', chart);
  call(`kp-significators/${c}`, 'computeKpSignificators', chart);
  call(`yogas/${c}`, 'computeYogas', chart);
  vary(`yogas/${c}`, `yogas/${c}-typed`, 'computeYogas', chart, { types: ['mahapurusha', 'raja'] });
  call(`yogas/${c}-navamsa`, 'computeYogas', chart, { navamsa: R(`navamsa/${c}`), nodeAspects: '5-and-9' });
}
for (const q of ['argala', 'arudhas', 'ashtakavarga', 'aspects', 'karakas', 'mangal', 'kp-significators', 'yogas']) mustDiffer.push([`${q}/a`, `${q}/b`]);
call('kaal-sarp/active', 'computeRashiChart', D('2025-06-15T06:00:00.000Z'), PUNE);
call('kaal-sarp/active-reading', 'computeKaalSarp', R('kaal-sarp/active'));
call('pitru/active', 'computeRashiChart', D('2025-03-29T01:30:00.000Z'), PUNE);
call('pitru/active-reading', 'computePitruDosha', R('pitru/active'));
call('mangal-pair/a-b', 'computeMangalCompatibility', R('rashi/a'), R('rashi/b'));
call('mangal-pair/b-a', 'computeMangalCompatibility', R('rashi/b'), R('rashi/a'));

// Dashas
const AS_OF = D('2026-01-01T00:00:00.000Z');
const EARLIER = D('2005-01-01T00:00:00.000Z');
for (const fn of ['computeVimshottariDasha', 'computeAshtottariDasha', 'computeYoginiDasha']) {
  call(`${fn}/a`, fn, BIRTH_A, 287.125, AS_OF);
  vary(`${fn}/a`, `${fn}/moon`, fn, BIRTH_A, 63.5, AS_OF);
  vary(`${fn}/a`, `${fn}/earlier`, fn, BIRTH_A, 287.125, EARLIER);
}
call('vimshottari-from-birth/a', 'computeVimshottariDashaFromBirth', BIRTH_A, 'lahiri', AS_OF);
vary('vimshottari-from-birth/a', 'vimshottari-from-birth/kp', 'computeVimshottariDashaFromBirth', BIRTH_A, 'krishnamurti', AS_OF);
vary('vimshottari-from-birth/a', 'vimshottari-from-birth/earlier', 'computeVimshottariDashaFromBirth', BIRTH_A, 'lahiri', EARLIER);
const MAHA = 'computeVimshottariDasha/a';
call('pratyantar/first', 'computeVimshottariPratyantar', R(MAHA, 'mahaDashas', 1, 'antarDashas', 2));
vary('pratyantar/first', 'pratyantar/second', 'computeVimshottariPratyantar', R(MAHA, 'mahaDashas', 3, 'antarDashas', 0));
call('pratyantar-in/birth', 'computeVimshottariPratyantarIn', R(MAHA, 'mahaDashas', 0), R(MAHA, 'mahaDashas', 0, 'antarDashas', 0));
vary('pratyantar-in/birth', 'pratyantar-in/later', 'computeVimshottariPratyantarIn', R(MAHA, 'mahaDashas', 2), R(MAHA, 'mahaDashas', 2, 'antarDashas', 4));
call('chara/a', 'computeCharaDasha', BIRTH_A, PUNE, 'lahiri', AS_OF);
vary('chara/a', 'chara/earlier', 'computeCharaDasha', BIRTH_A, PUNE, 'lahiri', EARLIER);
vary('chara/a', 'chara/b', 'computeCharaDasha', BIRTH_B, NEW_YORK, 'raman', AS_OF);
call('narayan/a', 'computeNarayanDasha', BIRTH_A, PUNE, 'lahiri', { asOfDate: AS_OF });
vary('narayan/a', 'narayan/earlier', 'computeNarayanDasha', BIRTH_A, PUNE, 'lahiri', { asOfDate: EARLIER });
vary('narayan/a', 'narayan/b', 'computeNarayanDasha', BIRTH_B, NEW_YORK, 'raman', { asOfDate: AS_OF });
vary('narayan/a', 'narayan/variable', 'computeNarayanDasha', BIRTH_A, PUNE, 'lahiri', { duration: 'variable', asOfDate: AS_OF });
vary('narayan/variable', 'narayan/variable-b', 'computeNarayanDasha', BIRTH_B, NEW_YORK, 'raman', { duration: 'variable', asOfDate: EARLIER });
// A birth where the two ayanamsas put the ascendant in different signs.
const NEAR_CUSP = D('1985-11-03T07:30:00.000Z');
call('chara/cusp', 'computeCharaDasha', NEAR_CUSP, NEW_YORK, 'lahiri', AS_OF);
vary('chara/cusp', 'chara/cusp-raman', 'computeCharaDasha', NEAR_CUSP, NEW_YORK, 'raman', AS_OF);
for (const duration of ['fixed', 'variable']) {
  call(`narayan/cusp-${duration}`, 'computeNarayanDasha', NEAR_CUSP, NEW_YORK, 'lahiri', { duration, asOfDate: AS_OF });
  vary(`narayan/cusp-${duration}`, `narayan/cusp-${duration}-raman`, 'computeNarayanDasha', NEAR_CUSP, NEW_YORK, 'raman', { duration, asOfDate: AS_OF });
}
call('sade-sati/meena', 'computeSadeSati', 11, AS_OF, 'lahiri');
vary('sade-sati/meena', 'sade-sati/tula', 'computeSadeSati', 6, AS_OF, 'lahiri');
vary('sade-sati/meena', 'sade-sati/earlier', 'computeSadeSati', 11, EARLIER, 'lahiri');
vary('sade-sati/meena', 'sade-sati/raman', 'computeSadeSati', 11, AS_OF, 'raman');
call('sade-sati/bad-rashi', 'computeSadeSati', 12, AS_OF, 'lahiri');

// Matching and small lookups
const BOY = { rashi: 3, nakshatra: 7 };
const GIRL = { rashi: 10, nakshatra: 23 };
const BOY_FULL = { ...BOY, lagnaRashi: 2, navamsaRashi: 5, nakshatraPada: 3 };
const GIRL_FULL = { ...GIRL, lagnaRashi: 5, navamsaRashi: 2, nakshatraPada: 1 };
call('ashtakoot/pair', 'computeAshtakoot', BOY, GIRL);
vary('ashtakoot/pair', 'ashtakoot/swapped', 'computeAshtakoot', GIRL, BOY);
vary('ashtakoot/pair', 'ashtakoot/full', 'computeAshtakoot', BOY_FULL, GIRL_FULL);
call('ashtakoot/gana', 'computeAshtakoot', { rashi: 0, nakshatra: 0 }, { rashi: 0, nakshatra: 2 });
vary('ashtakoot/gana', 'ashtakoot/gana-cancelled', 'computeAshtakoot', { rashi: 0, nakshatra: 0 }, { rashi: 0, nakshatra: 2 }, { ganaCancellation: true });
call('ashtakoot/bad-nakshatra', 'computeAshtakoot', { rashi: 0, nakshatra: 27 }, GIRL);
call('pathu/pair', 'computePathuPorutham', BOY, GIRL);
vary('pathu/pair', 'pathu/swapped', 'computePathuPorutham', GIRL, BOY);
call('kp-sub-lord/first', 'computeKpSubLord', 0);
vary('kp-sub-lord/first', 'kp-sub-lord/other', 'computeKpSubLord', 211.8765);
call('dignity/sun-aries', 'computeDignity', 'Sun', 0);
vary('dignity/sun-aries', 'dignity/sun-libra', 'computeDignity', 'Sun', 6);
vary('dignity/sun-libra', 'dignity/saturn-libra', 'computeDignity', 'Saturn', 6);
call('dignity/bad-rashi', 'computeDignity', 'Moon', 12);
for (const [name, fn] of [['chandra-balam', 'computeChandraBalam'], ['tarabala', 'computeTarabala']] as const) {
  call(`${name}/2-9`, fn, 2, 9);
  vary(`${name}/2-9`, `${name}/9-2`, fn, 9, 2);
  vary(`${name}/2-9`, `${name}/2-9-hi`, fn, 2, 9, 'hi');
  call(`${name}/bad`, fn, 2, 27);
}
call('anandadi/3-10', 'computeAnandadiYoga', 3, 10);
vary('anandadi/3-10', 'anandadi/5-3', 'computeAnandadiYoga', 5, 3);
vary('anandadi/3-10', 'anandadi/3-10-hi', 'computeAnandadiYoga', 3, 10, 'hi');
call('ganda-mula/ashwini', 'computeGandaMula', 0);
vary('ganda-mula/ashwini', 'ganda-mula/ashwini-hi', 'computeGandaMula', 0, 'hi');
vary('ganda-mula/ashwini', 'ganda-mula/none', 'computeGandaMula', 5);
for (const [i, deg] of [299.99, 300, 359.9, 0].entries()) call(`panchaka/${i}`, 'computePanchaka', deg);
mustDiffer.push(['panchaka/0', 'panchaka/1'], ['panchaka/2', 'panchaka/3']);
for (let v = 0; v < 7; v++) {
  call(`panchaka-type/${v}`, 'classifyPanchaka', v);
  call(`vara-tithi/${v}`, 'computeVaraTithiYogas', v, 2 * v + 1);
}
call('panchaka-type/bad', 'classifyPanchaka', 7);
call('panchaka-dosha/roga', 'isPanchakaDosha', 'roga');
vary('panchaka-dosha/roga', 'panchaka-dosha/samanya', 'isPanchakaDosha', 'samanya');

// Windows of one day. Three unequal gaps, so a swapped argument moves the answer.
const RISE = D('2026-01-14T01:40:00.000Z');
const SET = D('2026-01-14T12:50:00.000Z');
const NEXT = D('2026-01-15T01:40:20.000Z');
for (const [name, fn] of [['rahu', 'computeRahuKalam'], ['gulika', 'computeGulikaKalam'], ['yamaganda', 'computeYamaganda']] as const) {
  call(`${name}/wednesday`, fn, RISE, SET, 3);
  vary(`${name}/wednesday`, `${name}/saturday`, fn, RISE, SET, 6);
}
call('abhijit/any', 'computeAbhijitMuhurta', RISE, SET);
vary('abhijit/any', 'abhijit/wednesday', 'computeAbhijitMuhurta', RISE, SET, 3);
call('abhijit/thursday', 'computeAbhijitMuhurta', RISE, SET, 4);
for (const fn of ['computeBrahmaMuhurta', 'computeVijayaMuhurta', 'computeMadhyahna']) call(`${fn}/day`, fn, RISE, SET);
for (const fn of ['computeNishitaMuhurta', 'computeSayahnaSandhya']) call(`${fn}/night`, fn, SET, NEXT);
call('godhuli/day', 'computeGodhuliMuhurta', SET);
call('pratah/day', 'computePratahSandhya', RISE, SET, NEXT);
call('do-ghati/day', 'computeDoGhati', RISE, SET, NEXT, { $name: 'slot ' }, { $name: 'quality ' });
call('gowri/wednesday', 'computeGowriPanchangam', RISE, SET, NEXT, 3, { $name: 'slot ' }, { $name: 'quality ' });
vary('gowri/wednesday', 'gowri/sunday', 'computeGowriPanchangam', RISE, SET, NEXT, 0, { $name: 'slot ' }, { $name: 'quality ' });
for (const [name, fn] of [['amrit-kala', 'computeAmritKalaWindows'], ['varjyam-windows', 'computeVarjyamWindows'], ['panchaka-rahita', 'computePanchakaRahita']] as const) {
  call(`${name}/day`, fn, RISE, NEXT, { $siderealMoon: 'lahiri' });
  call(`${name}/boundary`, fn, D('2026-01-20T01:40:00.000Z'), D('2026-01-21T01:40:20.000Z'), { $siderealMoon: 'lahiri' });
  vary(`${name}/boundary`, `${name}/boundary-raman`, fn, D('2026-01-20T01:40:00.000Z'), D('2026-01-21T01:40:20.000Z'), { $siderealMoon: 'raman' });
}
const VARJYAM_DAY = [D('2026-01-17T01:40:00.000Z'), D('2026-01-18T01:40:00.000Z')] as const;
call('varjyam/18', 'computeVarjyam', 18, ...VARJYAM_DAY, { $siderealMoon: 'lahiri' });
vary('varjyam/18', 'varjyam/17', 'computeVarjyam', 17, ...VARJYAM_DAY, { $siderealMoon: 'lahiri' });
vary('varjyam/18', 'varjyam/18-raman', 'computeVarjyam', 18, ...VARJYAM_DAY, { $siderealMoon: 'raman' });
call('varjyam/bad', 'computeVarjyam', 27, RISE, NEXT, { $siderealMoon: 'lahiri' });
call('panchaka-onset/inside', 'findPanchakaOnset', D('2026-01-22T12:00:00.000Z'), { $siderealMoon: 'lahiri' });
vary('panchaka-onset/inside', 'panchaka-onset/raman', 'findPanchakaOnset', D('2026-01-22T12:00:00.000Z'), { $siderealMoon: 'raman' });

// Eclipses and Moon phases
const FROM = D('2026-01-01T00:00:00.000Z');
for (const [name, fn, from, later] of [
  ['solar', 'getUpcomingSolarEclipse', D('2027-01-01T00:00:00.000Z'), D('2030-01-01T00:00:00.000Z')],
  ['lunar', 'getUpcomingLunarEclipse', FROM, D('2027-02-25T00:00:00.000Z')],
] as const) {
  call(`${name}/varanasi`, fn, from, VARANASI, 400);
  vary(`${name}/varanasi`, `${name}/hi`, fn, from, VARANASI, 400, 'hi');
  vary(`${name}/varanasi`, `${name}/later`, fn, later, VARANASI, 400);
  vary(`${name}/varanasi`, `${name}/too-soon`, fn, from, VARANASI, 10);
  call(`${name}/seen-varanasi`, 'isEclipseVisibleAnyPhase', R(`${name}/varanasi`), VARANASI);
  call(`${name}/seen-new-york`, 'isEclipseVisibleAnyPhase', R(`${name}/varanasi`), NEW_YORK);
  call(`${name}/seen-sydney`, 'isEclipseVisibleAnyPhase', R(`${name}/varanasi`), SYDNEY);
}
const ECLIPSE_DAY = [D('2009-07-21T23:50:00.000Z'), D('2009-07-22T23:50:30.000Z')] as const;
call('eclipse-day/varanasi', 'getEclipseDuringDay', ...ECLIPSE_DAY, VARANASI);
vary('eclipse-day/varanasi', 'eclipse-day/new-york', 'getEclipseDuringDay', ...ECLIPSE_DAY, NEW_YORK);
vary('eclipse-day/varanasi', 'eclipse-day/hi', 'getEclipseDuringDay', ...ECLIPSE_DAY, VARANASI, 'hi');
call('eclipse-day/none', 'getEclipseDuringDay', RISE, NEXT, VARANASI);
call('eclipse-day/own-longitudes', 'getEclipseDuringDay', ...ECLIPSE_DAY, VARANASI, 'en', { tropicalMoon: { $tropicalMoon: 0 }, tropicalSun: { $tropicalSun: 0 } });
call('eclipse-day/far-longitudes', 'getEclipseDuringDay', ...ECLIPSE_DAY, VARANASI, 'en', { tropicalMoon: { $tropicalMoon: 90 }, tropicalSun: { $tropicalSun: 0 } });
mustDiffer.push(['eclipse-day/own-longitudes', 'eclipse-day/far-longitudes']);
call('eclipses-range/varanasi', 'computeEclipsesInRange', FROM, D('2027-12-31T00:00:00.000Z'), VARANASI);
vary('eclipses-range/varanasi', 'eclipses-range/new-york', 'computeEclipsesInRange', FROM, D('2027-12-31T00:00:00.000Z'), NEW_YORK);
vary('eclipses-range/varanasi', 'eclipses-range/shorter', 'computeEclipsesInRange', FROM, D('2026-06-01T00:00:00.000Z'), VARANASI);
call('eclipses-year/2028', 'computeEclipsesForYear', 2028, VARANASI, { timezone: IST });
vary('eclipses-year/2028', 'eclipses-year/2028-kiritimati', 'computeEclipsesForYear', 2028, VARANASI, { timezone: 'Pacific/Kiritimati' });
vary('eclipses-year/2028', 'eclipses-year/2026', 'computeEclipsesForYear', 2026, VARANASI, { timezone: IST });
call('eclipses-next/3', 'getUpcomingEclipses', FROM, VARANASI, 3);
vary('eclipses-next/3', 'eclipses-next/1', 'getUpcomingEclipses', FROM, VARANASI, 1);
const MARCH = [D('2026-03-01T00:00:00.000Z'), D('2026-04-15T00:00:00.000Z')] as const;
call('phases-range/spring', 'computeMoonPhasesInRange', ...MARCH);
call('phases-range/old-name', 'getMoonPhasesInRange', ...MARCH);
call('phases-year/2028', 'computeMoonPhasesForYear', 2028, { timezone: IST });
vary('phases-year/2028', 'phases-year/2028-kiritimati', 'computeMoonPhasesForYear', 2028, { timezone: 'Pacific/Kiritimati' });

// The calendar
const YEARLY = { timezone: NYC, ayanamsa: 'raman', masaSystem: 'amanta', language: 'hi', region: 'gujarat' };
for (const [name, fn] of [['ekadashi', 'computeEkadashiDatesForYear'], ['sankranti', 'computeSankrantisForYear'], ['festivals-year', 'computeFestivalsForYear']] as const) {
  call(`${name}/2026`, fn, 2026, PUNE, { timezone: IST });
  vary(`${name}/2026`, `${name}/2027`, fn, 2027, PUNE, { timezone: IST });
  vary(`${name}/2026`, `${name}/2026-options`, fn, 2026, NEW_YORK, YEARLY);
}
const APRIL = [D('2026-04-08T00:00:00.000Z'), D('2026-04-22T00:00:00.000Z')] as const;
const REGIONS = [
  'all', 'tamil-nadu', 'kerala', 'karnataka', 'andhra-pradesh', 'telangana', 'west-bengal', 'odisha', 'assam', 'bihar',
  'jharkhand', 'gujarat', 'maharashtra', 'goa', 'rajasthan', 'punjab', 'haryana', 'himachal-pradesh', 'uttarakhand',
  'uttar-pradesh', 'madhya-pradesh', 'nepal', 'tamil', 'bengal', 'north-india',
];
for (const region of REGIONS) {
  call(`festivals-range/${region}`, 'computeFestivalsInRange', ...APRIL, PUNE, { timezone: IST, region });
  call(`new-year/${region}`, 'getHinduNewYear', 2026, region, PUNE, { timezone: IST });
}
vary('festivals-range/all', 'festivals-range/options', 'computeFestivalsInRange', ...APRIL, NEW_YORK, YEARLY);
vary('new-year/tamil-nadu', 'new-year/ayanamsa', 'getHinduNewYear', 2026, 'tamil-nadu', PUNE, { timezone: IST, ayanamsa: 'raman' });
vary('new-year/gujarat', 'new-year/options', 'getHinduNewYear', 2027, 'gujarat', NEW_YORK, { timezone: NYC, ayanamsa: 'raman', masaSystem: 'amanta', language: 'hi' });
call('to-hindu/pune', 'convertGregorianToHindu', DAY, PUNE, { timezone: IST });
vary('to-hindu/pune', 'to-hindu/options', 'convertGregorianToHindu', DAY, PUNE, { timezone: IST, ayanamsa: 'raman', masaSystem: 'amanta', language: 'hi' });
vary('to-hindu/pune', 'to-hindu/later', 'convertGregorianToHindu', D('2026-06-01T06:00:00.000Z'), NEW_YORK, { timezone: NYC });
call('to-hindu/tithi-near-sunrise', 'convertGregorianToHindu', D('2026-06-15T06:00:00.000Z'), PUNE, { timezone: IST });
vary('to-hindu/tithi-near-sunrise', 'to-hindu/equator', 'convertGregorianToHindu', D('2026-06-15T06:00:00.000Z'), { latitude: 0, longitude: 0 }, { timezone: IST });
const JYESHTHA = { vikramSamvat: 2083, masaIndex: 2, paksha: 'shukla', pakshaTithi: 5 };
call('to-gregorian/jyeshtha', 'convertHinduToGregorian', JYESHTHA, PUNE, { timezone: IST });
vary('to-gregorian/jyeshtha', 'to-gregorian/adhika', 'convertHinduToGregorian', { ...JYESHTHA, adhikaOnly: true }, PUNE, { timezone: IST });
vary('to-gregorian/jyeshtha', 'to-gregorian/krishna', 'convertHinduToGregorian', { ...JYESHTHA, paksha: 'krishna' }, PUNE, { timezone: IST });
vary('to-gregorian/krishna', 'to-gregorian/krishna-amanta', 'convertHinduToGregorian', { ...JYESHTHA, paksha: 'krishna' }, PUNE, { timezone: IST, masaSystem: 'amanta' });
call('to-gregorian/bad-tithi', 'convertHinduToGregorian', { ...JYESHTHA, pakshaTithi: 16 }, PUNE, { timezone: IST });
for (const [name, fn] of [['kali-yuga', 'getKaliYugaYear'], ['samvat', 'computeSamvat']] as const) {
  call(`${name}/january`, fn, DAY);
  vary(`${name}/january`, `${name}/may`, fn, D('2026-05-01T00:00:00.000Z'));
}

// Muhurta
const RARE_RULE = {
  occasion: 'rare', name: 'A rule few days pass', auspiciousTithis: [1, 4], inauspiciousTithis: [0, 2, 3, 6, 7, 8, 13],
  auspiciousNakshatras: [3, 11], inauspiciousNakshatras: [0, 1, 2, 5, 6, 8, 9, 10, 14, 15, 16, 17, 18, 19, 20, 24, 25, 26],
  auspiciousVaras: [4], inauspiciousVaras: [0, 1, 2, 5, 6], auspiciousYogas: [1, 2], inauspiciousYogas: [0, 5, 8, 11, 14, 20],
  bhadra: 'exclude', excludeEkadashi: true, requirePaksha: 'shukla', excludeAdhikaMasa: true, excludeEclipse: true,
  excludeGandaMula: true, excludePanchaka: true, excludeKharmas: true, excludeChaturmas: true, excludeAmavasya: true,
  excludeSolarMonths: [3], excludeLunarMonths: [0], excludePitruPaksha: true, excludeCombustion: true, varaTithiYogas: false,
  window: {
    nakshatras: [3, 4, 11, 12, 21], tithis: [1, 2, 4, 6, 9, 10], varas: [1, 3, 4, 5], excludeYogas: [16, 26], excludeVishti: true,
    excludeFixedKaranas: true, excludeGandanta: true, daylightShare: 0.75, latestStartHours: 7.5,
  },
};
const SCORE_DAY = D('2026-02-20T17:00:00.000Z');
for (const occasion of Object.keys(root.STOCK_MUHURTA_RULES)) {
  call(`score/${occasion}`, 'scoreMuhurta', SCORE_DAY, PUNE, { $stockRule: occasion }, { timezone: IST });
}
vary('score/vivah', 'score/options', 'scoreMuhurta', SCORE_DAY, NEW_YORK, { $stockRule: 'vivah' }, { timezone: NYC, ayanamsa: 'raman', language: 'hi', masaSystem: 'amanta' });
const NAKSHATRA_DAY = D('2026-02-10T17:00:00.000Z');
call('score/nakshatra', 'scoreMuhurta', NAKSHATRA_DAY, PUNE, { $stockRule: 'vivah' }, { timezone: IST });
vary('score/nakshatra', 'score/ayanamsa', 'scoreMuhurta', NAKSHATRA_DAY, PUNE, { $stockRule: 'vivah' }, { timezone: IST, ayanamsa: 'raman' });
call('score/rare', 'scoreMuhurta', SCORE_DAY, PUNE, RARE_RULE, { timezone: IST });
call('score/no-day', 'scoreMuhurta', D('2026-06-21T10:00:00.000Z'), TROMSO, { $stockRule: 'vivah' }, { timezone: 'Europe/Oslo' });
const WEEK = [D('2026-02-05T00:00:00.000Z'), D('2026-02-08T00:00:00.000Z')] as const;
call('muhurta-range/failures', 'computeAuspiciousDatesInRange', { $stockRule: 'vivah' }, ...WEEK, PUNE, { timezone: IST, includeFailures: true });
vary('muhurta-range/failures', 'muhurta-range/passes', 'computeAuspiciousDatesInRange', { $stockRule: 'vivah' }, ...WEEK, PUNE, { timezone: IST });
call('muhurta-range/old-name', 'findAuspiciousDates', { $stockRule: 'vivah' }, ...WEEK, PUNE, { timezone: IST });
call('muhurta-year/rare', 'computeAuspiciousDatesForYear', 2026, RARE_RULE, PUNE, { timezone: IST });
vary('muhurta-year/rare', 'muhurta-year/rare-2027', 'computeAuspiciousDatesForYear', 2027, RARE_RULE, PUNE, { timezone: IST });
vary('muhurta-year/rare', 'muhurta-year/ayanamsa', 'computeAuspiciousDatesForYear', 2026, RARE_RULE, PUNE, { timezone: IST, ayanamsa: 'raman' });

// Table files, and the readers on them
const TABLE = { timezoneOffsetMinutes: IST, startYear: 2026, endYear: 2026, generatedAt: '2026-01-01T00:00:00.000Z' };
const TABLE_B = { timezoneOffsetMinutes: -300, startYear: 2027, endYear: 2027, referenceLocation: 'New York', generatedAt: '2026-02-02T00:00:00.000Z', note: 'a note' };
const HINDI = { languages: ['hi'] };
const CALENDAR_B = { ayanamsa: 'raman', masaSystem: 'amanta' };
call('table/festivals', 'buildFestivalsTable', { ...TABLE, location: PUNE });
vary('table/festivals', 'table/festivals-options', 'buildFestivalsTable', { ...TABLE_B, ...CALENDAR_B, ...HINDI, location: NEW_YORK, region: 'kerala' });
call('table/eclipses', 'buildEclipsesTable', { ...TABLE, location: PUNE });
vary('table/eclipses', 'table/eclipses-all', 'buildEclipsesTable', { ...TABLE, location: PUNE, visibleOnly: false });
vary('table/eclipses', 'table/eclipses-options', 'buildEclipsesTable', { ...TABLE_B, ...HINDI, location: NEW_YORK });
call('table/phases', 'buildMoonPhasesTable', TABLE);
vary('table/phases', 'table/phases-options', 'buildMoonPhasesTable', { ...TABLE_B, ...HINDI });
call('table/muhurta', 'buildMuhurtaTable', { ...TABLE, location: PUNE, rule: { $stockRule: 'vivah' } });
vary('table/muhurta', 'table/muhurta-options', 'buildMuhurtaTable', {
  ...TABLE_B, ...CALENDAR_B, language: 'hi', location: NEW_YORK, rule: RARE_RULE, includeFailures: true,
});
/** The layout before v5, which the readers still accept. */
const OLD_FESTIVALS = {
  _meta: { referenceLocation: 'x', latitude: 1, longitude: 2, timezoneOffsetMinutes: 330, ayanamsa: 'lahiri', masaSystem: 'purnimanta', languages: ['en', 'hi'], startYear: 2020, endYear: 2021, generatedAt: 'then', note: 'n' },
  years: { 2020: [{ date: '2020-03-10', festivals: [{ name: { en: 'Holi', hi: 'होली' }, type: 'major', description: { en: 'Colours', hi: 'रंग' } }] }], 2021: [] },
};
const OLD_PHASES = {
  _meta: { referenceLocation: 'x', timezoneOffsetMinutes: 330, languages: ['en', 'hi'], startYear: 2020, endYear: 2021, generatedAt: 'then', note: 'n' },
  years: { 2020: [{ date: '2020-03-09', phases: [{ phase: 'full', name: { en: 'Full Moon', hi: 'पूर्णिमा' }, time: '2020-03-09T23:18:00+05:30' }] }], 2021: [] },
};
const readers: [string, string, Json, string, boolean][] = [
  ['festivals', 'Festivals', R('table/festivals'), '2026-01-14', true],
  ['festivals-old', 'Festivals', OLD_FESTIVALS, '2020-03-10', true],
  ['eclipses', 'Eclipses', R('table/eclipses-all'), '2026-03-03', true],
  ['phases', 'MoonPhases', R('table/phases'), '2026-01-03', true],
  ['phases-old', 'MoonPhases', OLD_PHASES, '2020-03-09', true],
  ['muhurta', 'Muhurta', R('table/muhurta'), '2026-02-06', false],
];
for (const [name, kind, file, date, localized] of readers) {
  const year = Number(date.slice(0, 4));
  call(`read/${name}/range`, `read${kind}YearRange`, file);
  call(`read/${name}/year`, `read${kind}ForYear`, file, year);
  vary(`read/${name}/year`, `read/${name}/missing-year`, `read${kind}ForYear`, file, 1999);
  call(`read/${name}/key`, `read${kind}ForDate`, file, date);
  call(`read/${name}/date`, `read${kind}ForDate`, file, D(`${date}T00:00:00.000Z`));
  vary(`read/${name}/key`, `read/${name}/no-entry`, `read${kind}ForDate`, file, `${year}-12-25`);
  if (!localized) continue;
  vary(`read/${name}/year`, `read/${name}/year-hi`, `read${kind}ForYear`, file, year, 'hi');
  vary(`read/${name}/key`, `read/${name}/key-hi`, `read${kind}ForDate`, file, date, 'hi');
  vary(`read/${name}/date`, `read/${name}/date-hi`, `read${kind}ForDate`, file, D(`${date}T00:00:00.000Z`), 'hi');
}
call('read/muhurta/occasion', 'readMuhurtaOccasion', R('table/muhurta'));
call('read/muhurta/best-3', 'readBestMuhurtaDays', R('table/muhurta'), 3);
vary('read/muhurta/best-3', 'read/muhurta/best-0', 'readBestMuhurtaDays', R('table/muhurta'), 0);

// ── Checks on the list itself ──────────────────────────────────────────────

/** Every export has to be used, be the same function as one that is, or be the error class. */
function assertCovered(): void {
  const used = new Set(calls.map((c) => c.fn ?? c.value));
  const usedValues = new Set([...used].map((n) => API[n ?? '']));
  const missed = Object.keys(API).filter((n) => !used.has(n) && !usedValues.has(API[n]) && n !== 'PanchangError');
  if (missed.length) throw new Error(`no call uses these exports: ${missed.join(', ')}`);
}

function generate(): void {
  assertCovered();
  const ids = new Set<string>();
  const lines: string[] = [];
  const text = new Map<string, string>();
  for (const c of calls) {
    if (ids.has(c.id)) throw new Error(`two calls are named ${c.id}`);
    ids.add(c.id);
    // Through JSON, so the generator runs exactly what a replay reads.
    const stored = JSON.parse(JSON.stringify(c)) as Call;
    const result = run(stored);
    text.set(c.id, JSON.stringify(result));
    lines.push(JSON.stringify({ ...stored, result }));
  }
  const same = mustDiffer.filter(([a, b]) => text.get(a) === text.get(b));
  if (same.length) throw new Error(`these pairs should differ and do not:\n  ${same.map((p) => p.join('  ')).join('\n  ')}`);
  const errors = calls.filter((c) => text.get(c.id)?.startsWith('{"_error"')).map((c) => c.id);
  const unexpected = errors.filter((id) => !/bad-|\/bad$|polar|no-day/.test(id));
  if (unexpected.length) throw new Error(`unexpected errors: ${unexpected.map((id) => `${id} ${String(text.get(id))}`).join(', ')}`);

  const meta = JSON.stringify({
    generator: 'parity/api.src.ts (bash parity/api.sh --generate)',
    claim: 'Every language gives these results through its public API, byte for byte. The argument forms are described in parity/api.src.ts.',
  });
  mkdirSync(dirname(GOLDEN), { recursive: true });
  writeFileSync(GOLDEN, `{"_meta":${meta},"calls":[\n${lines.join(',\n')}\n]}\n`);
  console.log(`wrote ${GOLDEN}: ${calls.length} calls, ${errors.length} of them errors`);
}

function replay(out: string): void {
  const golden = JSON.parse(readFileSync(GOLDEN, 'utf8')) as { calls: Call[] };
  writeFileSync(out, golden.calls.map((c) => `${JSON.stringify({ id: c.id, result: run(c) })}\n`).join(''));
}

const target = process.argv[2];
if (target === '--generate') generate();
else if (target) replay(target);
else throw new Error('usage: api.src.ts <out> | --generate');
