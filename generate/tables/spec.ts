/**
 * What each TypeScript data file exports and the shape it takes in Rust and Java. Every export
 * must be listed: `tables.src.ts` stops on one that is missing, extra, or not of the shape given.
 */

import * as elp from '../../source/ts/src/astronomy/series/elp2000-82b';
import * as nutation from '../../source/ts/src/astronomy/series/nutation-iau2000';
import * as vsop from '../../source/ts/src/astronomy/series/vsop87d';
import * as specialYogas from '../../source/ts/src/core/specialYogasData';
import * as enModule from '../../source/ts/src/i18n/en';
import * as hiModule from '../../source/ts/src/i18n/hi';
import * as ashtakavarga from '../../source/ts/src/jyotish/ashtakavargaTables';
import * as matching from '../../source/ts/src/jyotish/matchingTables';
import * as pathuPorutham from '../../source/ts/src/jyotish/pathuPoruthamTables';
import * as sahams from '../../source/ts/src/jyotish/sahamsTables';
import * as rules from '../../source/ts/src/muhurta/rules/index';

export type Shape =
  | { readonly k: 'f64' | 'i32' | 'i8' | 'usize' | 'bool' | 'str' }
  | { readonly k: 'enum'; readonly name: string }
  /** Fixed length, known from the value. */
  | { readonly k: 'array'; readonly of: Shape }
  /** Length differs from row to row, or a `Set`. */
  | { readonly k: 'list'; readonly of: Shape }
  /** A `Map`, or a record whose keys are data. Order is kept. */
  | { readonly k: 'map'; readonly key: Shape; readonly of: Shape }
  /** A record with one entry per member of an enum: an array in the enum's order. */
  | { readonly k: 'by'; readonly name: string; readonly of: Shape }
  | { readonly k: 'struct'; readonly name: string; readonly fields: Readonly<Record<string, Shape>> }
  | { readonly k: 'optional'; readonly of: Shape }
  /** Another export of the same file, named instead of written out again. */
  | { readonly k: 'ref'; readonly of: Shape };

const f64: Shape = { k: 'f64' };
const i32: Shape = { k: 'i32' };
const str: Shape = { k: 'str' };
const bool: Shape = { k: 'bool' };
const usize: Shape = { k: 'usize' };
const en = (name: string): Shape => ({ k: 'enum', name });
const array = (of: Shape): Shape => ({ k: 'array', of });
const list = (of: Shape): Shape => ({ k: 'list', of });
const map = (key: Shape, of: Shape): Shape => ({ k: 'map', key, of });
const by = (name: string, of: Shape): Shape => ({ k: 'by', name, of });
const optional = (of: Shape): Shape => ({ k: 'optional', of });
const struct = (name: string, fields: Readonly<Record<string, Shape>>): Shape => ({ k: 'struct', name, fields });

/** A function that lives in a data file. Written by hand here, and compared over its whole domain. */
export interface FunctionSpec {
  readonly rust: string;
  readonly java: string;
  /** Members of this enum, or `[from, to]` inclusive. */
  readonly domain: string | readonly [number, number];
}

/** A union the tables use that the hand-written types already declare. */
export interface BorrowedEnum {
  readonly name: string;
  /** The TypeScript file with the union, under `source/ts/src/`. */
  readonly source: string;
  /** The field that has the union, where it has no name of its own in the source. */
  readonly field?: string;
  /** The ones used, which must be the first ones of the union. */
  readonly members: readonly string[];
  /** The Rust module and the Java class that hold it. */
  readonly rust: string;
  readonly java: string;
}

export interface ModuleSpec {
  /** Under `source/ts/src/`. */
  readonly source: string;
  /** Under the output root, no extension. The Java class is the last part. */
  readonly rust: string;
  readonly java: string;
  readonly exports: Readonly<Record<string, unknown>>;
  /** Members in index order. Taken from the union in the source when `null`. */
  readonly enums?: Readonly<Record<string, readonly string[] | null>>;
  /** The TypeScript's name for the union in this file, and what the ports use for it. */
  readonly borrowed?: Readonly<Record<string, BorrowedEnum>>;
  /** Structs this file declares; those they contain come with them. */
  readonly structs?: Readonly<Record<string, Shape>>;
  readonly values: Readonly<Record<string, Shape>>;
  /** What a public value is, where the TypeScript has no comment to take. */
  readonly docs?: Readonly<Record<string, string>>;
  readonly functions?: Readonly<Record<string, FunctionSpec>>;
  /** Number tables each get a class of their own: Java caps a class initializer at 64 KB. */
  readonly split?: boolean;
}

const series = (exports: Readonly<Record<string, unknown>>): Record<string, Shape> =>
  Object.fromEntries(Object.entries(exports).map(([name, value]) => [
    name,
    value instanceof Float64Array ? array(f64) : value instanceof Int8Array ? array({ k: 'i8' }) : usize,
  ]));

/** How an enum's ordinal replaces the TypeScript's index function. */
const ordinal = (rustName: string, javaName: string, type: string): FunctionSpec => ({
  rust: `pub const fn ${rustName}(v: ${type}) -> usize {\n    v as usize\n}`,
  java: `public static int ${javaName}(${type} v) {\n    return v.ordinal();\n}`,
  domain: type,
});

const names = (...keys: readonly string[]): Record<string, Shape> =>
  Object.fromEntries(keys.map((key) => [key, str]));

const texts = array(str);

const TRANSLATIONS: Shape = struct('PanchangTranslations', {
  tithiNames: texts,
  nakshatraNames: texts,
  yogaNames: texts,
  karanaNames: struct('KaranaNames', { movable: texts, fixed: texts }),
  varaNames: array(struct('VaraName', names('name', 'short'))),
  pakshaNames: struct('PakshaNames', names('shukla', 'krishna')),
  masaNames: texts,
  chandraMasaNames: texts,
  choghadiyaNames: texts,
  gowriNames: texts,
  doGhatiNames: texts,
  grahaNames: texts,
  specialYogaNames: struct('SpecialYogaNames', names(
    'amrit_siddhi', 'sarvartha_siddhi', 'ravi_pushya', 'guru_pushya', 'dwipushkar',
    'tripushkar', 'jwalamukhi', 'aadal', 'vidaal', 'ravi',
  )),
  anandadiYogaNames: texts,
  chandraBalamNames: struct('ChandraBalamNames', names('shubha', 'ashubha')),
  tarabalaNames: struct('TarabalaNames', names(
    'janma', 'sampat', 'vipat', 'kshema', 'pratyari', 'sadhaka', 'vadha', 'mitra', 'ati_mitra',
  )),
  qualityNames: struct('QualityNames', names('auspicious', 'inauspicious', 'neutral')),
  bhadraLocationNames: struct('BhadraLocationNames', names('earth', 'heaven', 'paatal')),
  panchakaTypeNames: struct('PanchakaTypeNames', names('roga', 'raja', 'agni', 'chora', 'mrityu', 'samanya')),
  eclipse: struct('EclipseTranslations', {
    template: str,
    kind: struct('EclipseKindNames', names('solar', 'lunar')),
    subtype: struct('EclipseSubtypeNames', names('partial', 'total', 'annular', 'penumbral')),
    visibility: struct('EclipseVisibilityNames', names('visible', 'notVisible')),
  }),
  festivalNames: map(str, str),
  misc: struct('MiscNames', names('purnima', 'amavasya', 'adhika', 'ekadashi', 'pradosha', 'sankranti')),
});

const SAHAM_FORMULA: Shape = struct('SahamFormula', {
  name: en('SahamName'),
  x: en('SahamOperand'),
  y: en('SahamOperand'),
  z: en('SahamOperand'),
  swap: bool,
});

const indices = optional(list(i32));

const WINDOW_RULE: Shape = struct('StockWindowRule', {
  nakshatras: indices,
  tithis: indices,
  varas: indices,
  excludeYogas: indices,
  excludeVishti: optional(bool),
  excludeFixedKaranas: optional(bool),
  excludeGandanta: optional(bool),
  daylightShare: optional(f64),
  latestStartHours: optional(f64),
});

/**
 * The stock rules' own type, holding the fields they use. The engine's public rule converts from it,
 * so the data does not settle what that type looks like.
 */
const STOCK_RULE: Shape = struct('StockMuhurtaRule', {
  occasion: str,
  name: str,
  auspiciousTithis: indices,
  inauspiciousTithis: indices,
  auspiciousNakshatras: indices,
  auspiciousVaras: indices,
  inauspiciousVaras: indices,
  excludeAdhikaMasa: optional(bool),
  excludeEclipse: optional(bool),
  excludeKharmas: optional(bool),
  excludeChaturmas: optional(bool),
  excludeAmavasya: optional(bool),
  excludeSolarMonths: indices,
  excludeLunarMonths: indices,
  excludePitruPaksha: optional(bool),
  excludeCombustion: optional(bool),
  window: optional(WINDOW_RULE),
});

export const MODULES: readonly ModuleSpec[] = [
  { source: 'astronomy/series/elp2000-82b.ts', rust: 'astronomy/series/elp2000_82b', java: 'astronomy/series/Elp2000', exports: elp, values: series(elp), split: true },
  { source: 'astronomy/series/nutation-iau2000.ts', rust: 'astronomy/series/nutation_iau2000', java: 'astronomy/series/NutationIau2000', exports: nutation, values: series(nutation), split: true },
  { source: 'astronomy/series/vsop87d.ts', rust: 'astronomy/series/vsop87d', java: 'astronomy/series/Vsop87d', exports: vsop, values: series(vsop), split: true },
  { source: 'i18n/types.ts', rust: 'i18n/types', java: 'i18n/PanchangTranslations', exports: {}, structs: { PanchangTranslations: TRANSLATIONS }, values: {} },
  { source: 'i18n/en.ts', rust: 'i18n/en', java: 'i18n/En', exports: enModule, values: { en: TRANSLATIONS } },
  { source: 'i18n/hi.ts', rust: 'i18n/hi', java: 'i18n/Hi', exports: hiModule, values: { hi: TRANSLATIONS } },
  {
    source: 'jyotish/matchingTables.ts',
    rust: 'jyotish/matching_tables',
    java: 'jyotish/MatchingTables',
    exports: matching,
    enums: { Varna: null, Vashya: null, YoniAnimal: null, Gana: null, Nadi: null },
    values: {
      VARNA_RANK: by('Varna', i32),
      RASHI_VARNA: array(en('Varna')),
      RASHI_VASHYA: array(en('Vashya')),
      VASHYA_SCORE: array(array(f64)),
      NAKSHATRA_YONI: array(en('YoniAnimal')),
      YONI_SCORE: array(array(i32)),
      RASHI_LORD: array(i32),
      NAISARGIKA_MAITRI: array(array(i32)),
      GRAHA_MAITRI_SCORE: array(array(f64)),
      NAKSHATRA_GANA: array(en('Gana')),
      GANA_SCORE: array(array(i32)),
      NAKSHATRA_NADI: array(en('Nadi')),
      INAUSPICIOUS_TARA_REMAINDERS: array(i32),
      BHAKOOT_DOSHIC_DISTANCES: array(array(i32)),
    },
    functions: {
      vashyaIndex: ordinal('vashya_index', 'vashyaIndex', 'Vashya'),
      yoniIndex: ordinal('yoni_index', 'yoniIndex', 'YoniAnimal'),
      maitriIdx: {
        rust: 'pub const fn maitri_idx(v: i32) -> usize {\n    (v + 1) as usize\n}',
        java: 'public static int maitriIdx(int v) {\n    return v + 1;\n}',
        domain: [-1, 1],
      },
      ganaIdx: ordinal('gana_idx', 'ganaIdx', 'Gana'),
    },
  },
  {
    source: 'jyotish/pathuPoruthamTables.ts',
    rust: 'jyotish/pathu_porutham_tables',
    java: 'jyotish/PathuPoruthamTables',
    exports: pathuPorutham,
    enums: { Rajju: null },
    values: {
      NAKSHATRA_RAJJU: array(en('Rajju')),
      VEDHA_PAIRS: array(array(i32)),
      MAHENDRA_AUSPICIOUS_DISTANCES: array(i32),
      DINA_AUSPICIOUS_REMAINDERS: array(i32),
      RASHI_DOSHIC_DISTANCES: array(array(i32)),
    },
    functions: {
      vedhaOf: {
        rust: [
          'pub fn vedha_of(nak_idx: i32) -> Option<i32> {',
          '    for [a, b] in VEDHA_PAIRS {',
          '        if a == nak_idx {',
          '            return Some(b);',
          '        }',
          '        if b == nak_idx {',
          '            return Some(a);',
          '        }',
          '    }',
          '    None',
          '}',
        ].join('\n'),
        java: [
          '/** {@code null} when the nakshatra has no vedha. */',
          'public static Integer vedhaOf(int nakIdx) {',
          '    for (int[] pair : VEDHA_PAIRS) {',
          '        if (pair[0] == nakIdx) return pair[1];',
          '        if (pair[1] == nakIdx) return pair[0];',
          '    }',
          '    return null;',
          '}',
        ].join('\n'),
        domain: [0, 26],
      },
    },
  },
  {
    source: 'jyotish/ashtakavargaTables.ts',
    rust: 'jyotish/ashtakavarga_tables',
    java: 'jyotish/AshtakavargaTables',
    exports: ashtakavarga,
    enums: { AshtakavargaContributor: ashtakavarga.ASHTAKAVARGA_CONTRIBUTORS },
    borrowed: {
      AshtakavargaReceiver: {
        name: 'GrahaName',
        source: 'types/jyotish.ts',
        members: ashtakavarga.ASHTAKAVARGA_RECEIVERS,
        rust: 'types',
        java: 'types/Jyotish',
      },
    },
    values: {
      ASHTAKAVARGA_CONTRIBUTORS: array(en('AshtakavargaContributor')),
      ASHTAKAVARGA_RECEIVERS: array(en('GrahaName')),
      BENEFIC_OFFSETS: by('GrahaName', by('AshtakavargaContributor', list(i32))),
      BHINNASHTAKA_TOTAL: by('GrahaName', i32),
      SARVASHTAKA_TOTAL: i32,
      EKADHIPATYA_PAIRS: array(array(i32)),
      TRIKONA_TRIADS: array(array(i32)),
    },
  },
  {
    source: 'jyotish/sahamsTables.ts',
    rust: 'jyotish/sahams_tables',
    java: 'jyotish/SahamsTables',
    exports: sahams,
    enums: { SahamOperand: null },
    borrowed: {
      SahamName: {
        name: 'SahamName',
        source: 'jyotish/sahamsTables.ts',
        members: sahams.ALL_SAHAM_NAMES,
        rust: 'types',
        java: 'types/Jyotish',
      },
    },
    structs: { SahamFormula: SAHAM_FORMULA },
    values: {
      SAHAM_FORMULAS: array(SAHAM_FORMULA),
      ALL_SAHAM_NAMES: array(en('SahamName')),
    },
    docs: { ALL_SAHAM_NAMES: 'Every Saham, in the order of a chart of the year.' },
  },
  {
    source: 'core/specialYogasData.ts',
    rust: 'core/special_yogas_data',
    java: 'core/SpecialYogasData',
    exports: specialYogas,
    values: {
      AMRIT_SIDDHI_TABLE: map(i32, i32),
      SARVARTHA_SIDDHI_TABLE: map(i32, list(i32)),
      PUSHKAR_BHADRA_TITHIS: list(i32),
      PUSHKAR_VARAS: list(i32),
      DWIPUSHKAR_NAKSHATRAS: list(i32),
      TRIPUSHKAR_NAKSHATRAS: list(i32),
      JWALAMUKHI_TABLE: map(i32, list(i32)),
      AADAL_DISTANCES: list(i32),
      VIDAAL_DISTANCES: list(i32),
      RAVI_DISTANCES: list(i32),
    },
    functions: {
      to28: {
        rust: 'pub const fn to28(nak27: i32) -> i32 {\n    if nak27 < 21 {\n        nak27 + 1\n    } else {\n        nak27 + 2\n    }\n}',
        java: 'public static int to28(int nak27) {\n    return nak27 < 21 ? nak27 + 1 : nak27 + 2;\n}',
        domain: [0, 26],
      },
    },
  },
  {
    source: 'muhurta/rules/index.ts',
    rust: 'muhurta/rules',
    java: 'muhurta/Rules',
    exports: rules,
    structs: { StockWindowRule: WINDOW_RULE, StockMuhurtaRule: STOCK_RULE },
    values: {
      ...Object.fromEntries(Object.keys(rules).filter((name) => name.endsWith('Rule')).map((name) => [name, STOCK_RULE])),
      STOCK_MUHURTA_RULES: map(str, { k: 'ref', of: STOCK_RULE }),
    },
  },
];

/** The one place that names the Java package. `internal` because none of these tables is public. */
export const JAVA_PACKAGE = 'io.github.ishankgupta95.panchang.internal';
