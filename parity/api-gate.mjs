/**
 *   node parity/api-gate.mjs <replay> <language> [golden]
 *
 * Compares a replay of the public API calls (one JSON line per call, {"id", "result"}) with
 * testdata/goldens/api/api-golden.json. Every result has to match byte for byte. There is no
 * tolerance and no pin: a result is the same JSON in every language or it is a defect.
 */
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const COMMITTED = join(dirname(dirname(fileURLToPath(import.meta.url))), 'testdata', 'goldens', 'api', 'api-golden.json');
const SHOWN = 20;

const [replayPath, language, golden = COMMITTED] = process.argv.slice(2);
if (!replayPath || !language) {
  console.error('api-gate: usage: node api-gate.mjs <replay> <language> [golden]');
  process.exit(2);
}

/** Where two JSON values first differ, as a path and the two values there. */
function firstDifference(want, got, path = 'result') {
  const both = want !== null && got !== null && typeof want === 'object' && typeof got === 'object';
  if (both && Array.isArray(want) === Array.isArray(got)) {
    for (const k of new Set([...Object.keys(want), ...Object.keys(got)])) {
      if (JSON.stringify(want[k]) !== JSON.stringify(got[k])) return firstDifference(want[k], got[k], `${path}.${k}`);
    }
    return `${path}: the keys come in another order, or a number is written another way`;
  }
  const show = (v) => (JSON.stringify(v) ?? 'absent').slice(0, 160);
  return `${path}: want ${show(want)}, got ${show(got)}`;
}

let calls, lines;
try {
  calls = JSON.parse(readFileSync(golden, 'utf8')).calls;
  lines = readFileSync(replayPath, 'utf8').split('\n').filter(Boolean);
} catch (e) {
  console.error(`api-gate: ${e.message}`);
  process.exit(2);
}

const problems = [];
if (lines.length !== calls.length) problems.push(`${lines.length} results for ${calls.length} calls`);
calls.slice(0, lines.length).forEach(({ id, result }, i) => {
  if (lines[i] === JSON.stringify({ id, result })) return;
  let got;
  try { got = JSON.parse(lines[i]); } catch { problems.push(`${id}: line ${i + 1} is not JSON`); return; }
  problems.push(got.id === id ? `${id}  ${firstDifference(result, got.result)}` : `line ${i + 1} should be ${id}, is ${got.id}`);
});

if (problems.length) {
  console.error(`api gate, ${language}: ${problems.length} problem(s)`);
  for (const p of problems.slice(0, SHOWN)) console.error(`  ${p}`);
  if (problems.length > SHOWN) console.error(`  and ${problems.length - SHOWN} more`);
  process.exit(1);
}
console.log(`  ok    api gate, ${language}: ${calls.length} public calls, every result byte for byte`);
