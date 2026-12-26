/**
 * Writes the data tables of the Rust and Java ports from the TypeScript that owns them.
 * Run through `tables.sh`.
 *
 *   write <dir>    <dir>/rust and <dir>/java
 *   prove <dir>    the same, plus a program in each language that prints every value it can read,
 *                  and <dir>/expected.txt, what they must print
 */

import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';

import { JAVA_PACKAGE, MODULES, type BorrowedEnum, type ModuleSpec, type Shape } from './spec';

const REPO = process.env['TABLES_REPO']!;
const WIDTH = 100;

type Fields = Readonly<Record<string, unknown>>;
type StructShape = Extract<Shape, { k: 'struct' }>;

const fail = (message: string): never => {
  throw new Error(`tables: ${message}`);
};

const last = <T>(items: readonly T[]): T | undefined => items[items.length - 1];
const words = (name: string): string[] =>
  name.replace(/([a-z0-9])([A-Z])/g, '$1_$2').split(/[_\s-]+/).filter(Boolean).map((w) => w.toLowerCase());
const snake = (name: string): string => words(name).join('_');
const screaming = (name: string): string => snake(name).toUpperCase();
const pascal = (name: string): string => words(name).map((w) => w[0]!.toUpperCase() + w.slice(1)).join('');
const camel = (name: string): string => {
  const joined = pascal(name);
  return joined[0]!.toLowerCase() + joined.slice(1);
};
/** `short` is a Java keyword; the result's JSON key is still `short`. */
const component = (name: string): string => (name === 'short' ? 'shortName' : camel(name));
const indent = (text: string, by = '    '): string =>
  text.split('\n').map((line) => (line === '' ? line : by + line)).join('\n');

/** `items` on one line when they fit after `used` columns, else filled to the page width. */
function bracket(open: string, items: readonly string[], close: string, used: number): string {
  const flat = `${open}${items.join(', ')}${close}`;
  if (!flat.includes('\n') && used + flat.length <= WIDTH) return flat;
  const lines: string[] = [];
  let line = '';
  for (const item of items) {
    if (item.includes('\n') || (line !== '' && line.length + item.length + 2 > WIDTH - 12)) {
      if (line !== '') lines.push(line);
      line = '';
    }
    if (item.includes('\n')) lines.push(`${item},`);
    else line += `${line === '' ? '' : ' '}${item},`;
  }
  if (line !== '') lines.push(line);
  const body = lines.join('\n');
  // Java takes no trailing comma in an argument list; Rust takes one anywhere.
  return `${open}\n${indent(close === ')' ? body.slice(0, -1) : body)}\n${close}`;
}

// ---- what the TypeScript says ----------------------------------------------------------------

const typeScript = (spec: ModuleSpec): string => readFileSync(join(REPO, 'source/ts/src', spec.source), 'utf8');

const commentLines = (raw: string): string[] => {
  const lines = raw.split('\n').map((line) => line.replace(/^\s*\*? ?/, '').trimEnd());
  while (lines[0] === '') lines.shift();
  while (last(lines) === '') lines.pop();
  // Some comments align their continuation lines one space further in.
  const [first, ...rest] = lines;
  return first !== undefined && rest.every((line) => line === '' || line.startsWith(' '))
    ? [first, ...rest.map((line) => line.slice(1))]
    : lines;
};

const COMMENT = String.raw`\/\*\*((?:(?!\*\/)[\s\S])*)\*\/`;

const docOf = (source: string, name: string): string[] =>
  commentLines(new RegExp(`${COMMENT}\\s*export (?:const|type|interface|function) ${name}\\b`).exec(source)?.[1] ?? '');
const valueDocOf = (spec: ModuleSpec, source: string, name: string): string[] => {
  const doc = docOf(source, name);
  return doc.length > 0 ? doc : commentLines(spec.docs?.[name] ?? '');
};
const fieldDocOf = (source: string, name: string): string[] =>
  commentLines(new RegExp(`${COMMENT}\\s*(?:readonly )?${name}\\??:`).exec(source)?.[1] ?? '');

function headerOf(spec: ModuleSpec): string[] {
  const own = commentLines(new RegExp(`^${COMMENT}\\n\\n`).exec(typeScript(spec))?.[1] ?? '');
  if (own[0]?.startsWith('GENERATED FILE')) own.splice(0, own.indexOf('') + 1);
  return [
    `GENERATED FILE: do not edit. Written from \`source/ts/src/${spec.source}\` by`,
    '`bash generate/tables/tables.sh`.',
    ...(own.length > 0 ? ['', ...own] : []),
  ];
}

function membersOf(spec: ModuleSpec, name: string): readonly string[] {
  const given = spec.enums?.[name];
  if (given) return given;
  const borrowed = Object.values(spec.borrowed ?? {}).find((b) => b.name === name);
  if (borrowed) return borrowed.members;
  return unionIn(typeScript(spec), name);
}

function unionIn(source: string, name: string, field?: string): string[] {
  const start = field === undefined ? `export type ${name} =` : `^  ${field}\\?:`;
  const union = new RegExp(`${start}([^;]*);`, 'm').exec(source)?.[1] ?? fail(`no type ${name}`);
  return [...union.matchAll(/'([^']*)'/g)].map((m) => m[1]!);
}

/** Every borrowed enum once, with all its members. */
function borrowedEnums(): (BorrowedEnum & { readonly all: readonly string[] })[] {
  const found = new Map(MODULES.flatMap((spec) => Object.values(spec.borrowed ?? {})).map((b) => [b.name, b]));
  return [...found.values()].map((b) => {
    const all = unionIn(readFileSync(join(REPO, 'source/ts/src', b.source), 'utf8'), b.name, b.field);
    if (b.members.some((m, i) => all[i] !== m)) fail(`${b.name}: the members used are not its first ones`);
    return { ...b, all };
  });
}

function structsIn(shape: Shape): StructShape[] {
  switch (shape.k) {
    case 'struct': return [...Object.values(shape.fields).flatMap(structsIn), shape];
    case 'array': case 'list': case 'map': case 'by': case 'optional': case 'ref': return structsIn(shape.of);
    default: return [];
  }
}

const HOME = new Map<string, ModuleSpec>();
for (const spec of MODULES) {
  for (const shape of Object.values(spec.structs ?? {})) for (const s of structsIn(shape)) HOME.set(s.name, spec);
}

/** Nothing exported may be left out, and nothing listed may have gone. */
function checkComplete(spec: ModuleSpec): void {
  const same = (what: string, found: readonly string[], listed: readonly string[]): void => {
    const missing = found.filter((x) => !listed.includes(x));
    const extra = listed.filter((x) => !found.includes(x));
    if (missing.length + extra.length > 0) {
      fail(`${spec.source}: ${what} not in the spec [${missing.join(', ')}], in the spec but not exported [${extra.join(', ')}]`);
    }
  };
  same('exports', Object.keys(spec.exports), [...Object.keys(spec.values), ...Object.keys(spec.functions ?? {})]);
  const types = [...typeScript(spec).matchAll(/^export (?:type|interface) (\w+)/gm)].map((m) => m[1]!);
  // The stock rules' structs are declared here and not there: see the spec.
  const declared = [...Object.keys(spec.enums ?? {}), ...Object.keys(spec.borrowed ?? {}), ...Object.keys(spec.structs ?? {})];
  same('types', types, declared.filter((name) => name !== 'StockMuhurtaRule' && name !== 'StockWindowRule'));
}

/** The listed values in the order the TypeScript declares them. */
function valuesOf(spec: ModuleSpec): [string, Shape][] {
  const source = typeScript(spec);
  const at = (name: string): number => source.search(new RegExp(`^export const ${name}\\b`, 'm'));
  return Object.entries(spec.values).sort(([a], [b]) => at(a) - at(b));
}

const keysOf = (value: unknown): string[] =>
  value instanceof Map ? [...value.keys()].map(String) : Object.keys(value as Fields);
const entriesOf = (value: unknown): [unknown, unknown][] =>
  value instanceof Map ? [...value] : Object.entries(value as Fields);
const itemsOf = (value: unknown, where: string): unknown[] =>
  Array.isArray(value) || value instanceof Set || value instanceof Float64Array || value instanceof Int8Array
    ? [...(value as Iterable<unknown>)]
    : fail(`${where}: not a list`);

const LIMITS: Readonly<Record<string, number>> = { i8: 127, i32: 2 ** 31 - 1, usize: 2 ** 31 - 1 };

function number(shape: Shape, value: unknown, where: string): string {
  if (typeof value !== 'number' || !Number.isFinite(value)) return fail(`${where}: not a finite number`);
  if (shape.k !== 'f64') {
    const max = LIMITS[shape.k]!;
    if (!Number.isInteger(value) || Object.is(value, -0) || value > max || value < (shape.k === 'usize' ? 0 : -max)) {
      return fail(`${where}: ${value} is not an ${shape.k}`);
    }
    return String(value);
  }
  // String() is the shortest decimal that reads back to the same double, in any language.
  const text = Object.is(value, -0) ? '-0' : String(value);
  return /[.e]/.test(text) ? text : `${text}.0`;
}

function text(value: unknown, where: string, escape: (code: string) => string): string {
  if (typeof value !== 'string') return fail(`${where}: not a string`);
  const body = value.replace(/["\\]/g, '\\$&')
    .replace(/\p{C}/gu, (c) => escape(c.codePointAt(0)!.toString(16)));
  return `"${body}"`;
}

function member(spec: ModuleSpec, name: string, value: unknown, where: string): string {
  if (!membersOf(spec, name).includes(value as string)) fail(`${where}: ${String(value)} is not a ${name}`);
  return value as string;
}

/** The members in enum order, once the record is known to have exactly those keys. */
function byMember(spec: ModuleSpec, name: string, value: unknown, where: string): unknown[] {
  const members = membersOf(spec, name);
  if (keysOf(value).slice().sort().join() !== [...members].sort().join()) fail(`${where}: keys are not the members of ${name}`);
  return members.map((m) => (value as Fields)[m]);
}

function checkFields(shape: StructShape, value: unknown, where: string): void {
  const unknown = keysOf(value).filter((key) => !(key in shape.fields));
  if (unknown.length > 0) fail(`${where}: ${shape.name} has no field ${unknown.join(', ')}`);
}

function exportNamed(spec: ModuleSpec, value: unknown, where: string): string {
  return Object.keys(spec.exports).find((name) => spec.exports[name] === value) ?? fail(`${where}: not an export`);
}

// ---- Rust ------------------------------------------------------------------------------------

/** `life` is empty in a `static`, where `'static` is what a bare `&` means. */
function rustType(shape: Shape, value: unknown, life: '' | "'static "): string {
  switch (shape.k) {
    case 'str': return `&${life}str`;
    case 'enum': return shape.name;
    case 'struct': return shape.name;
    case 'array': {
      const items = itemsOf(value, 'type');
      return `[${rustType(shape.of, items[0], life)}; ${items.length}]`;
    }
    case 'by': {
      const entries = Object.values(value as Fields);
      return `[${rustType(shape.of, entries[0], life)}; ${entries.length}]`;
    }
    case 'list': return `&${life}[${rustType(shape.of, undefined, life)}]`;
    case 'map': return `&${life}[(${rustType(shape.key, undefined, life)}, ${rustType(shape.of, undefined, life)})]`;
    case 'optional': return `Option<${rustType(shape.of, undefined, life)}>`;
    case 'ref': return `&${life}${rustType(shape.of, undefined, life)}`;
    default: return shape.k;
  }
}

function rustValue(spec: ModuleSpec, shape: Shape, value: unknown, where: string, used: number): string {
  const each = (of: Shape, items: readonly unknown[]): string[] =>
    items.map((item, i) => rustValue(spec, of, item, `${where}[${i}]`, 8));
  switch (shape.k) {
    case 'str': return text(value, where, (code) => `\\u{${code}}`);
    case 'bool': return typeof value === 'boolean' ? String(value) : fail(`${where}: not a boolean`);
    case 'enum': return `${shape.name}::${pascal(member(spec, shape.name, value, where))}`;
    case 'array': {
      const items = itemsOf(value, where);
      if (shape.of.k === 'array' && new Set(items.map((x) => itemsOf(x, where).length)).size > 1) fail(`${where}: rows differ in length`);
      return bracket('[', each(shape.of, items), ']', used);
    }
    case 'by': return bracket('[', each(shape.of, byMember(spec, shape.name, value, where)), ']', used);
    case 'list': return bracket('&[', each(shape.of, itemsOf(value, where)), ']', used);
    case 'map': return bracket('&[', entriesOf(value).map(([key, of]) =>
      `(${rustValue(spec, shape.key, key, where, 8)}, ${rustValue(spec, shape.of, of, `${where}.${String(key)}`, 8)})`), ']', used);
    case 'optional': return value === undefined ? 'None' : `Some(${rustValue(spec, shape.of, value, where, used + 6)})`;
    case 'ref': return `&${screaming(exportNamed(spec, value, where))}`;
    case 'struct': {
      checkFields(shape, value, where);
      const fields = Object.entries(shape.fields).map(([name, of]) => {
        const start = `${snake(name)}: `;
        return `${start}${rustValue(spec, of, (value as Fields)[name], `${where}.${name}`, 9 + start.length)}`;
      });
      const flat = `${shape.name} { ${fields.join(', ')} }`;
      return !flat.includes('\n') && used + flat.length <= WIDTH
        ? flat
        : `${shape.name} {\n${fields.map((f) => indent(`${f},`)).join('\n')}\n}`;
    }
    default: return number(shape, value, where);
  }
}

const rustDoc = (lines: readonly string[], mark = '///'): string =>
  lines.map((line) => (line === '' ? `${mark}\n` : `${mark} ${line}\n`)).join('');

function rustFile(spec: ModuleSpec): string {
  const source = typeScript(spec);
  const parts: string[] = [];

  const borrowed = new Set(Object.values(spec.values).flatMap(structsIn).map((s) => s.name)
    .filter((name) => HOME.get(name) !== spec));
  if (borrowed.size > 0) parts.push(`use super::types::${bracket('{', [...borrowed].sort(), '}', 20)};\n`);

  for (const b of Object.values(spec.borrowed ?? {})) parts.push(`use crate::${b.rust}::${b.name};\n`);

  for (const name of Object.keys(spec.enums ?? {})) {
    const members = membersOf(spec, name);
    const all = members.map((m) => `${name}::${pascal(m)}`);
    // rustfmt's `array_width`: a list of up to 60 columns stays on its line.
    const flat = `[${all.join(', ')}]`;
    parts.push([
      `${rustDoc(docOf(source, name))}#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]\npub enum ${name} {`,
      ...members.map((m) => `    ${pascal(m)},`),
      `}\n\nimpl ${name} {`,
      `    pub const ALL: [${name}; ${members.length}] = ${flat.length <= 60 ? flat : `[\n${all.map((m) => `        ${m},`).join('\n')}\n    ]`};\n`,
      "    pub const fn as_str(self) -> &'static str {\n        match self {",
      ...members.map((m) => `            ${name}::${pascal(m)} => "${m}",`),
      '        }\n    }\n}\n',
    ].join('\n'));
  }

  const seen = new Set<string>();
  for (const [exported, top] of Object.entries(spec.structs ?? {})) {
    for (const shape of structsIn(top)) {
      if (seen.has(shape.name)) continue;
      seen.add(shape.name);
      const sample = sampleOf(exported, shape.name);
      parts.push([
        `${rustDoc(shape.name === exported ? docOf(source, exported) : [])}#[derive(Clone, Copy, Debug, PartialEq)]\npub struct ${shape.name} {`,
        ...Object.entries(shape.fields).map(([name, of]) =>
          indent(`${rustDoc(fieldDocOf(source, name))}pub ${snake(name)}: ${rustType(of, (sample as Fields)[name], "'static ")},`)),
        '}\n',
      ].join('\n'));
    }
  }

  for (const [name, shape] of valuesOf(spec)) {
    const value = spec.exports[name];
    const scalar = ['i32', 'usize', 'f64'].includes(shape.k);
    const start = `pub ${scalar ? 'const' : 'static'} ${screaming(name)}: ${rustType(shape, value, '')} = `;
    const item = `${start}${rustValue(spec, shape, value, name, start.length + 1)};\n`;
    // rustfmt would put most of these one number to a line.
    const skip = item.trimEnd().includes('\n') ? '#[rustfmt::skip]\n' : '';
    parts.push(`${rustDoc(valueDocOf(spec, source, name))}${skip}${item}`);
  }

  for (const [name, f] of Object.entries(spec.functions ?? {})) parts.push(`${rustDoc(docOf(source, name))}${f.rust}\n`);
  // Several real phases are close to pi/2, and clippy takes them for a mistyped constant.
  const allow = spec.split ? '\n#![allow(clippy::approx_constant)]\n' : '';
  return `${rustDoc(headerOf(spec), '//!')}${allow}\n${parts.join('\n')}`;
}

/** A value holding the named struct, for the lengths of its fixed lists. */
function sampleOf(exported: string, name: string): unknown {
  const find = (shape: Shape, value: unknown): unknown => {
    if (value === undefined) return undefined;
    if (shape.k === 'struct') {
      if (shape.name === name) return value;
      return Object.entries(shape.fields).map(([key, of]) => find(of, (value as Fields)[key])).find((x) => x !== undefined);
    }
    if (shape.k === 'optional') return find(shape.of, value);
    return shape.k === 'array' ? find(shape.of, itemsOf(value, name)[0]) : undefined;
  };
  for (const spec of MODULES) {
    for (const [key, shape] of Object.entries(spec.values)) {
      if (!structsIn(shape).some((s) => s.name === exported)) continue;
      const found = find(shape, spec.exports[key]);
      if (found !== undefined) return found;
    }
  }
  return fail(`no value of ${name}`);
}

// ---- Java ------------------------------------------------------------------------------------

const PRIMITIVE: Readonly<Record<string, string>> = { f64: 'double', i32: 'int', usize: 'int', i8: 'byte', bool: 'boolean' };
const BOXED: Readonly<Record<string, string>> = { f64: 'Double', i32: 'Integer', usize: 'Integer', i8: 'Byte', bool: 'Boolean' };

/** Fixed lists of numbers are primitive arrays; every other list is an immutable `List`. */
const isPrimitiveArray = (shape: Shape): boolean =>
  (shape.k === 'array' || shape.k === 'by') && (shape.of.k in PRIMITIVE || isPrimitiveArray(shape.of));

const javaClass = (spec: ModuleSpec): string => last(spec.java.split('/'))!;

function javaStruct(spec: ModuleSpec, name: string): string {
  const home = HOME.get(name)!;
  return home === spec || name === javaClass(home) ? name : `${javaClass(home)}.${name}`;
}

function javaType(spec: ModuleSpec, shape: Shape, boxed = false): string {
  switch (shape.k) {
    case 'str': return 'String';
    case 'enum': return shape.name;
    case 'struct': return javaStruct(spec, shape.name);
    case 'array': case 'by': case 'list':
      return isPrimitiveArray(shape) ? `${javaType(spec, shape.of)}[]` : `List<${javaType(spec, shape.of, true)}>`;
    case 'map': return `Map<${javaType(spec, shape.key, true)}, ${javaType(spec, shape.of, true)}>`;
    case 'optional': return javaType(spec, shape.of, true);
    case 'ref': return javaType(spec, shape.of, boxed);
    default: return (boxed ? BOXED : PRIMITIVE)[shape.k]!;
  }
}

function javaValue(spec: ModuleSpec, shape: Shape, value: unknown, where: string, used: number): string {
  const each = (of: Shape, items: readonly unknown[]): string[] =>
    items.map((item, i) => javaValue(spec, of, item, `${where}[${i}]`, 12));
  switch (shape.k) {
    case 'str': return text(value, where, (code) =>
      code.length > 4 ? fail(`${where}: U+${code} needs a surrogate pair`) : `\\u${code.padStart(4, '0')}`);
    case 'bool': return String(value);
    case 'enum': return `${shape.name}.${screaming(member(spec, shape.name, value, where))}`;
    case 'array': case 'by': case 'list': {
      const items = shape.k === 'by' ? byMember(spec, shape.name, value, where) : itemsOf(value, where);
      return isPrimitiveArray(shape)
        ? bracket('{', each(shape.of, items), '}', used)
        : bracket('List.of(', each(shape.of, items), ')', used);
    }
    case 'map': return `${mapMethod(where)}()`;
    case 'optional': return value === undefined ? 'null' : javaValue(spec, shape.of, value, where, used);
    case 'ref': return screaming(exportNamed(spec, value, where));
    case 'struct': return bracket(`new ${javaStruct(spec, shape.name)}(`,
      Object.entries(shape.fields).map(([name, of]) => javaValue(spec, of, (value as Fields)[name], `${where}.${name}`, 12)), ')', used);
    default: return number(shape, value, where);
  }
}

function javaDoc(lines: readonly string[]): string {
  if (lines.length === 0) return '';
  const safe = lines.map((l) => l.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;'));
  if (safe.length === 1 && safe[0]!.length + 8 <= WIDTH) return `/** ${safe[0]} */\n`;
  return `/**\n${safe.map((l) => (l === '' ? ' *\n' : ` * ${l}\n`)).join('')} */\n`;
}

/**
 * One statement an entry. Written as nested `Map.entry(...)` arguments instead, the 123 festival
 * names keep javac busy for minutes, inferring their types.
 */
function javaMap(spec: ModuleSpec, shape: Extract<Shape, { k: 'map' }>, value: unknown, where: string): string {
  const type = javaType(spec, shape);
  const puts = entriesOf(value).map(([key, of]) =>
    `map.put(${javaValue(spec, shape.key, key, where, 8)}, ${javaValue(spec, shape.of, of, `${where}.${String(key)}`, 12)});`);
  return `private static ${type} ${mapMethod(where)}() {\n    ${type} map = new LinkedHashMap<>();\n${indent(puts.join('\n'))}\n    return Collections.unmodifiableMap(map);\n}\n`;
}

const mapMethod = (where: string): string => camel(last(where.split('.'))!);

/** Every map below a value, with its path. */
function mapsIn(shape: Shape, value: unknown, where: string): [Extract<Shape, { k: 'map' }>, unknown, string][] {
  if (shape.k === 'map') return [[shape, value, where]];
  return shape.k === 'struct'
    ? Object.entries(shape.fields).flatMap(([name, of]) => mapsIn(of, (value as Fields)[name], `${where}.${name}`))
    : [];
}

const javaBorrowed = (b: BorrowedEnum): string =>
  `${JAVA_PACKAGE.replace(/\.internal$/, '')}.${b.java.replace(/\//g, '.')}.${b.name}`;

function javaFile(spec: ModuleSpec): string {
  const source = typeScript(spec);
  const name = javaClass(spec);
  const parts: string[] = [];
  const tables: string[] = [];

  const record = (shape: StructShape, body: string, doc: readonly string[]): string => {
    const fields = Object.entries(shape.fields).map(([field, of]) => `        ${javaType(spec, of)} ${component(field)}`);
    const params = Object.keys(shape.fields).flatMap((field) => {
      const [first, ...rest] = fieldDocOf(source, field);
      return first === undefined ? [] : [`@param ${component(field)} ${first}`, ...rest];
    });
    return `${javaDoc([...doc, ...(doc.length > 0 && params.length > 0 ? [''] : []), ...params])}public record ${shape.name}(\n${fields.join(',\n')}\n) {${body}}\n`;
  };

  for (const type of Object.keys(spec.enums ?? {})) {
    parts.push([
      `${javaDoc(docOf(source, type))}public enum ${type} {`,
      `${membersOf(spec, type).map((m) => `    ${screaming(m)}("${m}")`).join(',\n')};\n`,
      '    private final String value;\n',
      `    ${type}(String value) {\n        this.value = value;\n    }\n`,
      '    /** The name used in results. */\n    public String value() {\n        return value;\n    }\n}\n',
    ].join('\n'));
  }

  const structs = [...new Map(Object.values(spec.structs ?? {}).flatMap(structsIn).map((s) => [s.name, s])).values()];
  const outer = structs.find((s) => s.name === name);
  for (const shape of structs) {
    if (shape !== outer) parts.push(record(shape, '', shape.name in (spec.structs ?? {}) ? docOf(source, shape.name) : []));
  }

  for (const [key, shape] of valuesOf(spec)) {
    const constant = screaming(key);
    const start = `public static final ${javaType(spec, shape)} ${constant} = `;
    const written = (used: number): string => javaValue(spec, shape, spec.exports[key], key, used);
    if (spec.split && shape.k === 'array') {
      const holder = pascal(key);
      parts.push(`${javaDoc(valueDocOf(spec, source, key))}${start}${holder}.VALUES;\n`);
      tables.push(`private static final class ${holder} {\n${indent(`static final ${javaType(spec, shape)} VALUES = ${written(WIDTH)};`)}\n}\n`);
    } else {
      parts.push(`${javaDoc(valueDocOf(spec, source, key))}${start}${written(start.length + 5)};\n`);
    }
  }

  for (const [key, f] of Object.entries(spec.functions ?? {})) parts.push(`${javaDoc(docOf(source, key))}${f.java}\n`);
  for (const [key, shape] of Object.entries(spec.values)) {
    for (const [of, value, where] of mapsIn(shape, spec.exports[key], key)) parts.push(javaMap(spec, of, value, where));
  }
  parts.push(...tables);

  const all = parts.join('\n');
  const uses = `${all}${outer ? record(outer, '', []) : ''}`;
  const imports = [
    ...Object.values(spec.borrowed ?? {}).map((b) => javaBorrowed(b)),
    ...(uses.includes('LinkedHashMap') ? ['java.util.Collections', 'java.util.LinkedHashMap'] : []),
    ...(/\bList\b/.test(uses) ? ['java.util.List'] : []),
    ...(/\bMap\b/.test(uses) ? ['java.util.Map'] : []),
  ].map((i) => `import ${i};\n`).join('');

  const body = indent(parts.join('\n'));
  const head = `package ${JAVA_PACKAGE}.${dirname(spec.java).replace(/\//g, '.')};\n\n${imports === '' ? '' : `${imports}\n`}`;
  return outer
    ? `${head}${record(outer, `\n${body}`, headerOf(spec))}`
    : `${head}${javaDoc(headerOf(spec))}public final class ${name} {\n    private ${name}() {}\n\n${body}}\n`;
}

// ---- proof: read every value back ------------------------------------------------------------

const bits = (value: number): string => {
  const view = new DataView(new ArrayBuffer(8));
  view.setFloat64(0, value);
  return view.getBigUint64(0).toString(16).padStart(16, '0');
};

/** Records whose keys are data, so their order is compared as well. A `Map`'s always is. */
const KEY_ORDER = /\.festivalNames$|:STOCK_MUHURTA_RULES$/;

/** Walks whatever the module exports. Never looks at the spec, so an omission there shows up here. */
function expected(path: string, value: unknown, out: string[]): void {
  if (value === undefined) return;
  if (typeof value === 'number') out.push(`${path}=${bits(value)}`);
  else if (typeof value === 'string' || typeof value === 'boolean') out.push(`${path}=${value}`);
  else if (Array.isArray(value) || ArrayBuffer.isView(value) || value instanceof Set) {
    [...(value as unknown as Iterable<unknown>)].forEach((item, i) => expected(`${path}[${i}]`, item, out));
  } else {
    if (value instanceof Map || KEY_ORDER.test(path)) out.push(`${path}#order=${keysOf(value).join(',')}`);
    for (const [key, item] of entriesOf(value)) expected(`${path}.${String(key)}`, item, out);
  }
}

interface Reader {
  /** Prints `label=value` for a scalar; `label` is an expression holding the path. */
  readonly scalar: (shape: Shape, expr: string, path: string) => string;
  readonly join: (path: string, literal: string, expr?: string, close?: string) => string;
  readonly each: (shape: Shape, expr: string, index: string, item: string, body: string) => string;
  readonly map: (shape: Shape, expr: string, key: string, item: string, path: string, body: string) => string;
  readonly by: (name: string, shape: Shape, expr: string, key: string, item: string, body: string) => string;
  readonly optional: (expr: string, item: string, body: string) => string;
  readonly field: (expr: string, name: string) => string;
  readonly key: (shape: Shape, key: string) => string;
}

function read(r: Reader, shape: Shape, expr: string, path: string, depth = 0): string {
  const key = `k${depth}`;
  const item = `v${depth}`;
  const next = (of: Shape, p: string): string => read(r, of, item, p, depth + 1);
  switch (shape.k) {
    case 'array': case 'list': return r.each(shape, expr, key, item, next(shape.of, r.join(path, '[', key, ']')));
    case 'by': return r.by(shape.name, shape, expr, key, item, next(shape.of, r.join(path, '.', r.key({ k: 'enum', name: shape.name }, key))));
    case 'map': return r.map(shape, expr, key, item, path, next(shape.of, r.join(path, '.', r.key(shape.key, key))));
    case 'optional': return r.optional(expr, item, next(shape.of, path));
    case 'ref': return read(r, shape.of, expr, path, depth);
    case 'struct': return Object.entries(shape.fields)
      .map(([name, of]) => read(r, of, r.field(expr, name), r.join(path, `.${name}`), depth + 1)).join('\n');
    default: return r.scalar(shape, expr, path);
  }
}

const RUST_READER: Reader = {
  scalar: (shape, expr, path) => {
    if (shape.k === 'enum') return `println!("{}={}", ${path}, ${expr}.as_str());`;
    if (shape.k === 'str' || shape.k === 'bool') return `println!("{}={}", ${path}, ${expr});`;
    return `println!("{}={:016x}", ${path}, (${expr} as f64).to_bits());`;
  },
  join: (path, literal, expr, close = '') =>
    `format!("{}${literal}${expr ? '{}' : ''}${close}", ${path}${expr ? `, ${expr}` : ''})`,
  each: (_, expr, index, item, body) => `for (${index}, ${item}) in ${expr}.iter().copied().enumerate() {\n${indent(body)}\n}`,
  map: (_, expr, key, item, path, body) =>
    `println!("{}#order={}", ${path}, ${expr}.iter().map(|e| e.0.to_string()).collect::<Vec<_>>().join(","));\nfor (${key}, ${item}) in ${expr}.iter().copied() {\n${indent(body)}\n}`,
  by: (name, _, expr, key, item, body) => `for ${key} in ${name}::ALL.iter().copied().take(${expr}.len()) {\n    let ${item} = ${expr}[${key} as usize];\n${indent(body)}\n}`,
  optional: (expr, item, body) => `if let Some(${item}) = ${expr} {\n${indent(body)}\n}`,
  field: (expr, name) => `${expr}.${snake(name)}`,
  key: (shape, key) => (shape.k === 'enum' ? `${key}.as_str()` : key),
};

const javaReader = (spec: ModuleSpec): Reader => {
  const get = (shape: Shape, expr: string, i: string): string => (isPrimitiveArray(shape) ? `${expr}[${i}]` : `${expr}.get(${i})`);
  const of = (shape: Shape): string => ('of' in shape ? javaType(spec, shape.of) : fail('no element'));
  return {
    scalar: (shape, expr, path) => {
      if (shape.k === 'enum') return `out.println(${path} + "=" + ${expr}.value());`;
      if (shape.k === 'str' || shape.k === 'bool') return `out.println(${path} + "=" + ${expr});`;
      return `out.println(${path} + "=" + bits(${expr}));`;
    },
    join: (path, literal, expr, close = '') => `${path} + "${literal}"${expr ? ` + ${expr}` : ''}${close === '' ? '' : ` + "${close}"`}`,
    each: (shape, expr, index, item, body) =>
      `for (int ${index} = 0; ${index} < ${expr}.${isPrimitiveArray(shape) ? 'length' : 'size()'}; ${index}++) {\n    ${of(shape)} ${item} = ${get(shape, expr, index)};\n${indent(body)}\n}`,
    map: (shape, expr, key, item, path, body) =>
      `out.println(${path} + "#order=" + ${expr}.keySet().stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(",")));\nfor (var ${key} : ${expr}.keySet()) {\n    ${of(shape)} ${item} = ${expr}.get(${key});\n${indent(body)}\n}`,
    by: (name, shape, expr, key, item, body) =>
      `for (${name} ${key} : ${name}.values()) {\n    if (${key}.ordinal() == ${expr}.${isPrimitiveArray(shape) ? 'length' : 'size()'}) break;\n    ${of(shape)} ${item} = ${get(shape, expr, `${key}.ordinal()`)};\n${indent(body)}\n}`,
    optional: (expr, item, body) => `if (${expr} != null) {\n    var ${item} = ${expr};\n${indent(body)}\n}`,
    field: (expr, name) => `${expr}.${component(name)}()`,
    key: (shape, key) => (shape.k === 'enum' ? `${key}.value()` : key),
  };
};

/** `f(argument)` for every argument in the function's domain. */
function calls(spec: ModuleSpec): { name: string; label: string; argument: string | number }[] {
  return Object.entries(spec.functions ?? {}).flatMap(([name, { domain }]) => {
    const args = typeof domain === 'string'
      ? membersOf(spec, domain)
      : Array.from({ length: domain[1] - domain[0] + 1 }, (_, i) => domain[0] + i);
    return args.map((argument) => ({ name, label: `${spec.source}:${name}(${argument})`, argument }));
  });
}

function listing(): string {
  const out: string[] = [];
  for (const spec of MODULES) {
    for (const [name, value] of Object.entries(spec.exports)) {
      if (typeof value !== 'function') expected(`${spec.source}:${name}`, value, out);
    }
    for (const { name, label, argument } of calls(spec)) {
      const result = (spec.exports[name] as (a: unknown) => number | null)(argument);
      out.push(`${label}=${result === null ? 'null' : bits(result)}`);
    }
  }
  return `${out.sort().join('\n')}\n`;
}

/** The borrowed enums that one Rust module, or one Java class, holds. */
function borrowedFrom(language: 'rust' | 'java'): [string, ReturnType<typeof borrowedEnums>][] {
  const homes = new Map<string, ReturnType<typeof borrowedEnums>>();
  for (const b of borrowedEnums()) homes.set(b[language], [...(homes.get(b[language]) ?? []), b]);
  return [...homes];
}

/** The proof compiles without the hand-written types, so it has its own copy of what they lend. */
const rustStandIn = ([home, enums]: ReturnType<typeof borrowedFrom>[number]): string => `pub mod ${home} {
${enums.map((b) => `    #[derive(Clone, Copy, Debug, PartialEq)]
    pub enum ${b.name} { ${b.all.map(pascal).join(', ')} }
    impl ${b.name} {
        pub const ALL: &'static [${b.name}] = &[${b.all.map((m) => `${b.name}::${pascal(m)}`).join(', ')}];
        pub fn as_str(self) -> &'static str {
            match self { ${b.all.map((m) => `${b.name}::${pascal(m)} => "${m}"`).join(', ')} }
        }
    }`).join('\n')}
}
`;

function javaStandIn([home, enums]: ReturnType<typeof borrowedFrom>[number]): string {
  const [pack, holder] = [javaBorrowed(enums[0]!).split('.').slice(0, -2).join('.'), last(home.split('/'))];
  return `package ${pack};

public final class ${holder} {
${enums.map((b) => `    public enum ${b.name} {
        ${b.all.map((m) => `${screaming(m)}("${m}")`).join(', ')};
        private final String value;
        ${b.name}(String value) { this.value = value; }
        public String value() { return value; }
    }`).join('\n')}
}
`;
}

function rustProgram(): string {
  interface Tree { [part: string]: Tree }
  const tree: Tree = {};
  for (const spec of MODULES) spec.rust.split('/').reduce((node, part) => (node[part] ??= {}), tree);
  const mods = (node: Tree): string => Object.entries(node)
    .map(([name, inner]) => (Object.keys(inner).length === 0 ? `pub mod ${name};` : `pub mod ${name} {\n${indent(mods(inner))}\n}`)).join('\n');

  const bodies = MODULES.map((spec, i) => {
    const values = Object.entries(spec.values)
      .map(([name, shape]) => read(RUST_READER, shape, screaming(name), `"${spec.source}:${name}"`));
    const functions = calls(spec).map(({ name, label, argument }) => {
      const type = spec.functions![name]!.domain;
      const call = `${snake(name)}(${typeof type === 'string' ? `${type}::${pascal(String(argument))}` : argument})`;
      return name === 'vedhaOf'
        ? `println!("${label}={}", ${call}.map_or("null".to_string(), |v| format!("{:016x}", (v as f64).to_bits())));`
        : `println!("${label}={:016x}", (${call} as f64).to_bits());`;
    });
    if (values.length + functions.length === 0) return '';
    return `fn m${i}() {\n    use crate::${spec.rust.replace(/\//g, '::')}::*;\n${indent([...values, ...functions].join('\n'))}\n}\n`;
  });
  const main = bodies.map((body, i) => (body === '' ? '' : `    m${i}();\n`)).join('');
  return `${mods(tree)}\n\n${borrowedEnums().map((b) => `#[allow(unused_imports)]\nuse crate::${b.rust}::${b.name};\n`).join('')}${borrowedFrom('rust').map(rustStandIn).join('\n')}\n${bodies.join('\n')}\nfn main() {\n${main}}\n`;
}

function javaProgram(): string {
  const bodies = MODULES.map((spec, i) => {
    const reader = javaReader(spec);
    const values = Object.entries(spec.values)
      .map(([name, shape]) => read(reader, shape, `${javaClass(spec)}.${screaming(name)}`, `"${spec.source}:${name}"`));
    const functions = calls(spec).map(({ name, label, argument }) => {
      const type = spec.functions![name]!.domain;
      const call = `${javaClass(spec)}.${name}(${typeof type === 'string' ? `${type}.${screaming(String(argument))}` : argument})`;
      return name === 'vedhaOf'
        ? `out.println("${label}=" + (${call} == null ? "null" : bits(${call})));`
        : `out.println("${label}=" + bits(${call}));`;
    });
    return `static void m${i}() {\n${indent([...values, ...functions].join('\n'))}\n}\n`;
  });
  const imports = MODULES.flatMap((spec) => {
    const full = `${JAVA_PACKAGE}.${spec.java.replace(/\//g, '.')}`;
    return [`import ${full};`, ...(spec.enums || spec.structs ? [`import ${full}.*;`] : [])];
  });
  imports.push(...borrowedEnums().map((b) => `import ${javaBorrowed(b)};`));
  return `import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
${imports.join('\n')}

public final class Main {
    static final PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);

    static String bits(double value) {
        return String.format("%016x", Double.doubleToRawLongBits(value));
    }

${indent(bodies.join('\n'))}
    public static void main(String[] args) {
${MODULES.map((_, i) => `        m${i}();\n`).join('')}        out.flush();
    }
}
`;
}

// ---- main ------------------------------------------------------------------------------------

const [mode, target] = process.argv.slice(2);
if ((mode !== 'write' && mode !== 'prove') || !target) fail('usage: write <dir> | prove <dir>');

const save = (path: string, content: string): void => {
  const file = join(target!, path);
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, content);
};

for (const spec of MODULES) {
  checkComplete(spec);
  save(`rust/${spec.rust}.rs`, rustFile(spec));
  save(`java/${JAVA_PACKAGE.replace(/\./g, '/')}/${spec.java}.java`, javaFile(spec));
}
if (mode === 'prove') {
  save('rust/main.rs', rustProgram());
  save('java/Main.java', javaProgram());
  for (const home of borrowedFrom('java')) save(`stand-in/${home[0]}.java`, javaStandIn(home));
  save('expected.txt', listing());
}
console.log(`tables: wrote ${MODULES.length} files a language`);
