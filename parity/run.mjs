/**
 *   node parity/run.mjs [stage...] [--lang <name>|all] [--allow-pin-drift]
 *
 * One TypeScript dump per stage, compared with the dump of every language asked for. A language is
 * a file in `languages/`: its `stages` are those the port has reached, and its `dump` and `api`
 * commands write their document to stdout. A `build` command, when there is one, runs once before.
 *
 * Exit codes: 0 clean, 1 a gate failed, 2 the run could not start or a dump crashed.
 */
import { spawn } from 'node:child_process';
import { closeSync, mkdirSync, openSync, readFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { Stop, checkLanguages, plan } from './stages.mjs';

const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = dirname(HERE);
const OUT = join(HERE, 'out');

const readJson = (...path) => JSON.parse(readFileSync(join(HERE, ...path), 'utf8'));

/** Resolves with the exit code. `stdoutPath` sends the child's stdout to a file, `printed` its output to a list. */
function run(command, args, { cwd = REPO, env = {}, stdoutPath, printed } = {}) {
  return new Promise((resolve, reject) => {
    const fd = stdoutPath ? openSync(stdoutPath, 'w') : null;
    const child = spawn(command, args, {
      cwd, env: { ...process.env, ...env }, stdio: ['ignore', printed ? 'pipe' : fd ?? 'inherit', printed ? 'pipe' : 'inherit'],
    });
    if (printed) for (const stream of [child.stdout, child.stderr]) stream.on('data', (d) => printed.push(d));
    const finish = (settle, value) => { if (fd !== null) closeSync(fd); settle(value); };
    child.on('error', (e) => finish(reject, new Stop(2, `${command}: ${e.message}`)));
    child.on('close', (code) => finish(resolve, code ?? 2));
  });
}

async function must(what, exitCode, promise) {
  const code = await promise;
  if (code !== 0) throw new Stop(exitCode, `${what} failed with exit code ${code}`);
}

const configs = new Map(readdirSync(join(HERE, 'languages'))
  .filter((f) => f.endsWith('.json')).map((f) => f.slice(0, -'.json'.length)).sort()
  .map((l) => [l, readJson('languages', `${l}.json`)]));

async function build(lang) {
  const spec = configs.get(lang).build;
  if (!spec) return;
  const [command, ...args] = spec.run;
  await must(`${lang}: ${spec.run.join(' ')}`, 2, run(command, args, { cwd: join(REPO, spec.dir) }));
}

/** Runs a language's `dump` or `api` command into `out/`, and returns the file. */
async function produce(lang, kind, name, env = {}) {
  const spec = configs.get(lang)[kind];
  const stdoutPath = join(OUT, name);
  const [command, ...args] = spec.run;
  await must(`${lang}: ${spec.run.join(' ')}`, 2, run(command, args, {
    cwd: join(REPO, spec.dir), env: { PARITY_REPO: REPO, PARITY_OUT: OUT, ...env }, stdoutPath,
  }));
  return stdoutPath;
}

const heading = (text) => console.log(`\n== ${text}`);

async function dumpStage(stage, langs, flags) {
  heading(`${stage}: dumping ${['ts', ...langs].join(', ')}`);
  await Promise.all([
    must('ts: dump', 2, run('bash', [join(HERE, 'dump.sh'), `ts-${stage}`], { env: { PARITY_STAGE: stage } })),
    ...langs.map((l) => produce(l, 'dump', `dump-${l}-${stage}.json`, { PARITY_STAGE: stage, PARITY_LABEL: `${l}-${stage}` })),
  ]);
  // Side by side, each printed whole.
  const gates = await Promise.allSettled(langs.map(async (l) => {
    const printed = [];
    try {
      await must(`${stage} gate, ${l}`, 1,
        run('node', ['--max-old-space-size=4096', join(HERE, 'gate.mjs'), stage, l, ...flags], { printed }));
      if (stage === 'full') {
        await must(`table gate, ${l}`, 1, run('node', [join(HERE, 'tables-gate.mjs'), l, ...flags], { printed }));
      }
    } finally {
      heading(`${stage}: ${l} against ts`);
      process.stdout.write(Buffer.concat(printed));
    }
  }));
  for (const g of gates) if (g.status === 'rejected') throw g.reason;
}

async function apiStage(langs) {
  heading(`api: replaying ${['ts', ...langs].join(', ')}`);
  await Promise.all([
    must('ts: api', 2, run('bash', [join(HERE, 'api.sh'), join(OUT, 'api-ts.json')])),
    ...langs.map((l) => produce(l, 'api', `api-${l}.json`)),
  ]);
  for (const l of ['ts', ...langs]) {
    await must(`api gate, ${l}`, 1, run('node', [join(HERE, 'api-gate.mjs'), join(OUT, `api-${l}.json`), l]));
  }
}

try {
  const bands = readJson('bands.json');
  checkLanguages(configs, bands);
  const { stages, flags, langs } = plan(process.argv.slice(2), configs, bands);
  mkdirSync(OUT, { recursive: true });
  await Promise.all(langs.filter((l) => stages.some((s) => s.langs.includes(l))).map(build));
  for (const s of stages) {
    if (s.stage === 'api') await apiStage(s.langs);
    else await dumpStage(s.stage, s.langs, flags);
  }
  console.log('\nparity: passed');
  for (const s of stages) {
    console.log(`  ${s.stage}: ${s.langs.join(', ')}${s.skipped.length ? `; not reached yet: ${s.skipped.join(', ')}` : ''}`);
  }
} catch (e) {
  if (!(e instanceof Stop)) throw e;
  console.error(`\nparity: ${e.message}`);
  process.exitCode = e.code;
}
