/**
 * Compares the zone data each port reads on this machine with Node's, in every zone: the whole of 2025,
 * and 2090, which only a rule carried forward reaches. The functions on top of the data are the
 * `timezone` golden's to hold.
 *
 * Zone data changes several times a year, so a difference is allowed once it is explained in
 * `zone-differences.json`, for the two versions it was seen between, and an explanation that is no
 * longer needed is refused too.
 */

import { execFile } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

import { ruleOf, yearSpan, zoneNames } from './timezones.src';

const repo = process.env['PARITY_REPO']!;
const YEARS = [2025, 2090];
const names = zoneNames(repo);
const spans = YEARS.map(yearSpan);

function run(dir: string, command: string, args: readonly string[]): Promise<string[]> {
  return new Promise((resolve, reject) => {
    const child = execFile(command, [...args, ...spans.flat().map(String)],
      { cwd: join(repo, dir), maxBuffer: 1 << 28 },
      (error, stdout) => (error ? reject(error) : resolve(stdout.trimEnd().split('\n'))));
    child.stdin!.end(`${names.join('\n')}\n`);
  });
}

function systemVersion(): string {
  const file = join(process.env['TZDIR'] ?? '/usr/share/zoneinfo', 'tzdata.zi');
  return (existsSync(file) && /^# version (\S+)/.exec(readFileSync(file, 'utf8'))?.[1]) || 'unknown';
}

// Started before Node's own turn, which takes the longest.
const started = Promise.all([
  run('source/rust', 'cargo', ['run', '--quiet', '--release', '--locked', '--package', 'panchang-parity',
    '--features', 'internals', '--bin', 'zones', '--']),
  run('source/java', 'java',
    ['-cp', 'target/classes:target/test-classes', 'io.github.ishankgupta95.panchang.parity.ZoneRules']),
]);
await new Promise((resolve) => setTimeout(resolve, 0));

const node = process.versions['tz']!;
const want = names.map((name) => JSON.stringify(spans.map(([from, to]) => ruleOf(name, from, to))));
console.log(`node: tz ${node}, ${names.length} zones, ${YEARS.join(' and ')}`);

const [rust, java] = await started;
const ports = [
  { port: 'rust', source: 'the system', version: systemVersion(), rules: rust },
  { port: 'java', source: 'the JDK', version: java[0]!, rules: java.slice(1) },
];

type Explained = { node: string; other: string; zones: Record<string, string> };
const explained = JSON.parse(readFileSync(join(repo, 'parity/zone-differences.json'), 'utf8')) as Explained[];

let failed = false;
for (const { port, source, version, rules } of ports) {
  if (rules.length !== names.length) throw new Error(`${port} answered ${rules.length} of ${names.length} zones`);
  const reasons = explained.find((e) => e.node === node && e.other === version)?.zones ?? {};
  const different = names.filter((_, i) => rules[i] !== want[i]);
  console.log(`${port}: tz ${version} from ${source}: ${names.length - different.length} the same, ${different.length} not`);
  for (const name of different) {
    const i = names.indexOf(name);
    const reason = reasons[name];
    if (reason === undefined) failed = true;
    console.log(`  ${reason === undefined ? 'FAIL' : 'known'} ${name}: ${reason ?? 'not explained'}`);
    console.log(`       node ${want[i]}\n       ${port} ${rules[i]}`);
  }
  for (const name of Object.keys(reasons).filter((n) => !different.includes(n))) {
    failed = true;
    console.log(`  FAIL ${name}: explained in zone-differences.json, but it is the same`);
  }
}
if (failed) {
  console.log(`time zones: FAILED. If the data is the cause, explain it in parity/zone-differences.json.`);
  process.exit(1);
}
console.log('time zones: OK');
