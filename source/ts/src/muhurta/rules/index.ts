/**
 * Lists drawn from Muhurta-chintamani Chs. 4, 9, 16; Muhurta-darpana; BPHS Ch. 28;
 * K.S. Charak's *Predictive Astrology* Ch. 23; the tithi x vara combinations live in
 * `varaTithiYogas.ts`. Tithi 0..14 Shukla, 15..29 Krishna; vara 0 = Sunday … 6 = Saturday.
 */

import type { MuhurtaRule, MuhurtaWindowRule } from '../engine';

/** Tithi *number* `n` (1..14) in both pakshas: quality belongs to the number, not the fortnight. */
const bothPakshas = (...numbers: readonly number[]): readonly number[] =>
  numbers.flatMap((n) => [n - 1, n + 14]).sort((a, b) => a - b);

const PURNIMA = 14;
const AMAVASYA = 29;

/** Rikta ("empty") tithis, avoided for every mangala karya. */
const RIKTA = /* @__PURE__ */ bothPakshas(4, 9, 14);

const ASHTAMI = /* @__PURE__ */ bothPakshas(8);

const N = {
  ashwini: 0, bharani: 1, krittika: 2, rohini: 3, mrigashira: 4,
  ardra: 5, punarvasu: 6, pushya: 7, ashlesha: 8, magha: 9,
  purvaPhalguni: 10, uttaraPhalguni: 11, hasta: 12, chitra: 13,
  swati: 14, vishakha: 15, anuradha: 16, jyeshtha: 17, mula: 18,
  purvaAshadha: 19, uttaraAshadha: 20, shravana: 21, dhanishtha: 22,
  shatabhisha: 23, purvaBhadrapada: 24, uttaraBhadrapada: 25, revati: 26,
} as const;

const DAKSHINAYANA = [3, 4, 5, 6, 7, 8];
const MEENA = 11;

const VYATIPATA = 16;
const VAIDHRITI = 26;
/** Vishkambha, Atiganda, Shula, Ganda, Vyaghata, Vajra, Vyatipata, Parigha, Vaidhriti. */
const NINE_BAD_YOGAS = [0, 5, 8, 9, 12, 14, VYATIPATA, 18, VAIDHRITI];

/** What every samskara avoids whatever its own lists say: Bhadra, Vyatipata and Vaidhriti. */
const COMMON_BARS = { excludeYogas: [VYATIPATA, VAIDHRITI], excludeVishti: true } as const satisfies MuhurtaWindowRule;

/** The nakshatras most child samskaras share. */
const SAMSKARA_NAKSHATRAS = [
  N.ashwini, N.rohini, N.mrigashira, N.punarvasu, N.pushya, N.uttaraPhalguni, N.hasta, N.chitra,
  N.swati, N.anuradha, N.uttaraAshadha, N.shravana, N.dhanishtha, N.shatabhisha, N.uttaraBhadrapada, N.revati,
];

const VIVAH_NAKSHATRAS = [
  N.rohini, N.mrigashira, N.magha, N.uttaraPhalguni, N.hasta, N.swati,
  N.anuradha, N.mula, N.uttaraAshadha, N.uttaraBhadrapada, N.revati,
];

/**
 * The windows are those the reference almanac prints: any weekday and any tithi, while one of the eleven nakshatras
 * runs, outside the nine bad yogas, Bhadra, the fixed karanas and gandanta. The tithi and weekday lists, which it gives
 * as advice, only rank the days.
 *
 * The months are the North Indian custom: no wedding in Kharmas, in Chaturmas, or with the Sun in Karka even before
 * Chaturmas opens. Tamil custom allows Panguni (Meena) and Aavani (Simha), and avoids Aadi, Purattasi and Margazhi:
 * spread this rule with both flags off and `excludeSolarMonths: [3, 5, 8]`.
 */
export const vivahRule: MuhurtaRule = {
  occasion: 'vivah',
  name: 'Vivah (wedding)',
  auspiciousTithis: bothPakshas(2, 3, 5, 7, 11, 13),
  inauspiciousTithis: [...RIKTA, ...ASHTAMI, PURNIMA, AMAVASYA],
  auspiciousNakshatras: VIVAH_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  inauspiciousVaras: [0, 2, 6],
  excludeAdhikaMasa: true,
  excludeKharmas: true,
  excludeChaturmas: true,
  excludeSolarMonths: [3],
  excludeCombustion: true,
  window: {
    nakshatras: VIVAH_NAKSHATRAS,
    excludeYogas: NINE_BAD_YOGAS,
    excludeVishti: true,
    excludeFixedKaranas: true,
    excludeGandanta: true,
  },
};

const GRIHA_PRAVESH_NAKSHATRAS = [
  N.rohini, N.mrigashira, N.uttaraPhalguni, N.chitra, N.anuradha,
  N.uttaraAshadha, N.uttaraBhadrapada, N.revati,
];
const GRIHA_PRAVESH_TITHIS = [1, 2, 4, 6, 9, 10, 12, 15, 16, 17, 19, 21, 24, 25];

/**
 * The windows are those the reference almanac prints, which do not avoid Bhadra. It chooses housewarming days by the
 * lunar month, not by Kharmas or Chaturmas: only Vaishakha, Jyeshtha, Kartika, Margashirsha, Magha and Phalguna
 * (amanta). Set `excludeKharmas` and `excludeChaturmas` too for the stricter custom.
 */
export const grihaPraveshRule: MuhurtaRule = {
  occasion: 'grihaPravesh',
  name: 'Griha Pravesh (housewarming)',
  auspiciousTithis: GRIHA_PRAVESH_TITHIS,
  auspiciousNakshatras: GRIHA_PRAVESH_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5, 6],
  inauspiciousVaras: [0, 2],
  excludeAdhikaMasa: true,
  excludeAmavasya: true,
  excludeLunarMonths: [0, 3, 4, 5, 6, 9],
  excludeCombustion: true,
  window: {
    nakshatras: GRIHA_PRAVESH_NAKSHATRAS,
    tithis: GRIHA_PRAVESH_TITHIS,
    varas: [1, 3, 4, 5, 6],
  },
};

/** On the eleventh or twelfth day after the birth no muhurta is needed. No month bars it, nor does combustion. */
export const namakaranaRule: MuhurtaRule = {
  occasion: 'namakarana',
  name: 'Namakarana (naming ceremony)',
  auspiciousTithis: bothPakshas(1, 2, 3, 5, 7, 10, 11, 12, 13),
  auspiciousNakshatras: SAMSKARA_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  excludeEclipse: true,
  window: {
    nakshatras: SAMSKARA_NAKSHATRAS,
    tithis: bothPakshas(1, 2, 3, 5, 7, 10, 11, 12, 13),
    varas: [1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

/** Vijayadashami, inside Chaturmas, is the best-known day for it, so no month is barred. */
export const vidyarambhRule: MuhurtaRule = {
  occasion: 'vidyarambh',
  name: 'Vidyarambh (commencement of education)',
  auspiciousTithis: bothPakshas(2, 3, 5, 6, 10, 11, 12),
  auspiciousNakshatras: SAMSKARA_NAKSHATRAS,
  auspiciousVaras: [0, 3, 4, 5],
  inauspiciousVaras: [1, 2, 6],
  excludeAdhikaMasa: true,
  window: {
    nakshatras: SAMSKARA_NAKSHATRAS,
    tithis: bothPakshas(2, 3, 5, 6, 10, 11, 12),
    varas: [0, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const VAHAN_NAKSHATRAS = [
  N.rohini, N.mrigashira, N.punarvasu, N.pushya, N.anuradha, N.hasta,
  N.chitra, N.swati, N.shravana, N.dhanishtha, N.shatabhisha, N.revati,
];
const VAHAN_TITHIS = [2, 4, 5, 7, 9, 10, 12, PURNIMA, 15, 17, 19, 20, 22, 24, 25, 27];

/**
 * The classical "shopping" muhurta, also used for gold and property. The windows are those the reference almanac
 * prints: Kharmas, Chaturmas, Bhadra and combustion do not bar them, and none may open later than 15 hours after sunrise.
 */
export const vahanKharidiRule: MuhurtaRule = {
  occasion: 'vahanKharidi',
  name: 'Vahan Kharidi (vehicle purchase)',
  auspiciousTithis: VAHAN_TITHIS,
  auspiciousNakshatras: VAHAN_NAKSHATRAS,
  auspiciousVaras: [0, 1, 3, 4, 5],
  inauspiciousVaras: [2, 6],
  excludeAdhikaMasa: true,
  excludePitruPaksha: true,
  window: {
    nakshatras: VAHAN_NAKSHATRAS,
    tithis: VAHAN_TITHIS,
    varas: [0, 1, 3, 4, 5],
    latestStartHours: 15,
  },
};

/** Tied to the child's age, so no month bars it, nor does combustion. */
export const annaprashanRule: MuhurtaRule = {
  occasion: 'annaprashan',
  name: 'Annaprashan (first solid food)',
  auspiciousTithis: [1, 2, 4, 6, 9, 12, PURNIMA, 16, 17, 19, 21],
  auspiciousNakshatras: SAMSKARA_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  window: {
    nakshatras: SAMSKARA_NAKSHATRAS,
    tithis: [1, 2, 4, 6, 9, 12, PURNIMA, 16, 17, 19, 21],
    varas: [1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const MUNDAN_NAKSHATRAS = [
  N.ashwini, N.mrigashira, N.punarvasu, N.pushya, N.hasta, N.chitra,
  N.swati, N.jyeshtha, N.shravana, N.dhanishtha, N.shatabhisha, N.revati,
];

/** Uttarayana without Meena, and by day. Some almanacs do print days in Meena: `excludeSolarMonths: [3, 4, 5, 6, 7, 8]`. */
export const mundanRule: MuhurtaRule = {
  occasion: 'mundan',
  name: 'Mundan (first hair-cutting)',
  auspiciousTithis: bothPakshas(2, 3, 5, 7, 10, 11, 13),
  auspiciousNakshatras: MUNDAN_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  inauspiciousVaras: [2, 6],
  excludeAdhikaMasa: true,
  excludeEclipse: true,
  excludeChaturmas: true,
  excludeSolarMonths: [...DAKSHINAYANA, MEENA],
  excludeCombustion: true,
  window: {
    nakshatras: MUNDAN_NAKSHATRAS,
    tithis: bothPakshas(2, 3, 5, 7, 10, 11, 13),
    varas: [1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const UPANAYANAM_TITHIS = [1, 2, 4, 9, 10, 11, 16, 17, 19];

/**
 * Uttarayana, in the first two thirds of the day. The texts count Meena among its best months; for the custom that
 * leaves it out as Kharmas, spread this rule with `excludeKharmas`.
 */
export const upanayanamRule: MuhurtaRule = {
  occasion: 'upanayanam',
  name: 'Upanayanam (sacred thread ceremony)',
  auspiciousTithis: UPANAYANAM_TITHIS,
  auspiciousNakshatras: SAMSKARA_NAKSHATRAS,
  auspiciousVaras: [3, 4, 5],
  inauspiciousVaras: [2, 6],
  excludeAdhikaMasa: true,
  excludeEclipse: true,
  excludeChaturmas: true,
  excludeSolarMonths: DAKSHINAYANA,
  excludeCombustion: true,
  window: {
    nakshatras: SAMSKARA_NAKSHATRAS,
    tithis: UPANAYANAM_TITHIS,
    varas: [0, 1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 2 / 3,
  },
};

const KARNAVEDHA_NAKSHATRAS = [
  N.ashwini, N.mrigashira, N.punarvasu, N.pushya, N.hasta, N.chitra,
  N.anuradha, N.shravana, N.dhanishtha, N.revati,
];

export const karnavedhaRule: MuhurtaRule = {
  occasion: 'karnavedha',
  name: 'Karnavedha (ear piercing)',
  auspiciousTithis: [...bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), PURNIMA],
  auspiciousNakshatras: KARNAVEDHA_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  excludeAdhikaMasa: true,
  excludeKharmas: true,
  excludeChaturmas: true,
  window: {
    nakshatras: KARNAVEDHA_NAKSHATRAS,
    tithis: [...bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), PURNIMA],
    varas: [1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

/** Uttarayana of the fifth year. Vijayadashami, which many families use, is outside it: `vidyarambhRule` keeps it. */
export const aksharabhyasamRule: MuhurtaRule = {
  occasion: 'aksharabhyasam',
  name: 'Aksharabhyasam (introduction to letters)',
  auspiciousTithis: bothPakshas(2, 3, 5, 6, 10, 11, 12),
  auspiciousNakshatras: SAMSKARA_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  excludeAdhikaMasa: true,
  excludeSolarMonths: DAKSHINAYANA,
  window: {
    nakshatras: SAMSKARA_NAKSHATRAS,
    tithis: bothPakshas(2, 3, 5, 6, 10, 11, 12),
    varas: [1, 3, 4, 5],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const SEEMANTHAM_NAKSHATRAS = [
  N.rohini, N.mrigashira, N.punarvasu, N.pushya, N.uttaraPhalguni, N.hasta, N.swati,
  N.anuradha, N.mula, N.uttaraAshadha, N.shravana, N.uttaraBhadrapada,
];

/** Tied to the month of pregnancy, so no month bars it, nor does combustion. */
export const seemanthamRule: MuhurtaRule = {
  occasion: 'seemantham',
  name: 'Seemantham (Vedic baby shower)',
  auspiciousTithis: bothPakshas(1, 2, 3, 5, 7, 10, 11, 13),
  auspiciousNakshatras: SEEMANTHAM_NAKSHATRAS,
  auspiciousVaras: [0, 2, 4],
  window: {
    nakshatras: SEEMANTHAM_NAKSHATRAS,
    tithis: bothPakshas(1, 2, 3, 5, 7, 10, 11, 13),
    varas: [0, 2, 4],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const SHOP_NAKSHATRAS = [
  N.rohini, N.punarvasu, N.pushya, N.uttaraPhalguni, N.hasta, N.chitra, N.anuradha,
  N.uttaraAshadha, N.shravana, N.uttaraBhadrapada, N.revati,
];

/** Almanacs agree on leaving out the Rikta tithis, Amavasya, Tuesday and Adhika months, and not on the rest. */
export const shopOpeningRule: MuhurtaRule = {
  occasion: 'shopOpening',
  name: 'Shop / business opening',
  auspiciousTithis: bothPakshas(1, 2, 5, 6, 10, 11, 13),
  auspiciousNakshatras: SHOP_NAKSHATRAS,
  auspiciousVaras: [1, 3, 4, 5],
  inauspiciousVaras: [0, 2, 6],
  excludeAdhikaMasa: true,
  window: {
    nakshatras: SHOP_NAKSHATRAS,
    tithis: [...bothPakshas(1, 2, 3, 5, 6, 7, 8, 10, 11, 12, 13), PURNIMA],
    varas: [0, 1, 3, 4, 5, 6],
    ...COMMON_BARS,
    daylightShare: 1,
  },
};

const TRAVEL_NAKSHATRAS = [
  N.ashwini, N.rohini, N.mrigashira, N.punarvasu, N.pushya, N.uttaraPhalguni, N.hasta, N.anuradha,
  N.uttaraAshadha, N.shravana, N.dhanishtha, N.uttaraBhadrapada, N.revati,
];

/** Ordinary travel, at any hour: no month bars it. */
export const travelStartRule: MuhurtaRule = {
  occasion: 'travelStart',
  name: 'Travel start (Yatra)',
  auspiciousTithis: bothPakshas(2, 3, 5, 6, 7, 10, 11, 12, 13),
  auspiciousNakshatras: TRAVEL_NAKSHATRAS,
  inauspiciousVaras: [2, 6],
  window: {
    nakshatras: TRAVEL_NAKSHATRAS,
    tithis: bothPakshas(2, 3, 5, 6, 7, 10, 11, 12, 13),
    varas: [0, 1, 3, 4, 5],
    ...COMMON_BARS,
  },
};

export const STOCK_MUHURTA_RULES: Record<string, MuhurtaRule> = {
  vivah: vivahRule,
  grihaPravesh: grihaPraveshRule,
  namakarana: namakaranaRule,
  vidyarambh: vidyarambhRule,
  vahanKharidi: vahanKharidiRule,
  annaprashan: annaprashanRule,
  mundan: mundanRule,
  upanayanam: upanayanamRule,
  karnavedha: karnavedhaRule,
  aksharabhyasam: aksharabhyasamRule,
  seemantham: seemanthamRule,
  shopOpening: shopOpeningRule,
  travelStart: travelStartRule,
};
