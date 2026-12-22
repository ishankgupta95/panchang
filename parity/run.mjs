/**
 *   node parity/run.mjs [stage...] [--lang <name>|all] [--allow-pin-drift]
 *
 * One TypeScript dump per stage, compared with the dump of every language asked for. A language is
 * a file in `languages/`: its `dump` and `api` commands write their document to stdout.
 *
 * Exit codes: 0 clean, 1 a gate failed, 2 the run could not start or a dump crashed.
 */
import { spawn } from 'node:child_process';
import { closeSync, mkdirSync, openSync, readFileSync, readdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = dirname(fileURLToPath(import.meta.url));
const REPO = dirname(HERE);
const OUT = join(HERE, 'out');

class Stop extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

const LANGUAGES = readdirSync(join(HERE, 'languages'))
  .filter((f) => f.endsWith('.json')).map((f) => f.slice(0, -'.json'.length)).sort();
const DUMP_STAGES = Object.keys(JSON.parse(readFileSync(join(HERE, 'bands.json'), 'utf8')).stages);
const STAGES = [...DUMP_STAGES, 'api'];

function parseArgs(argv) {
  const stages = [];
  const flags = [];
  let lang = 'all';
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--lang') lang = argv[++i] ?? '';
    else if (a.startsWith('--lang=')) lang = a.slice('--lang='.length);
    else if (a === '--allow-pin-drift') flags.push(a);
    else if (STAGES.includes(a)) stages.push(a);
    else throw new Stop(2, `unknown argument ${a}; stages are ${STAGES.join(', ')}`);
  }
  if (lang !== 'all' && !LANGUAGES.includes(lang)) {
    throw new Stop(2, `no language "${lang}" in parity/languages; have ${LANGUAGES.join(', ')}`);
  }
  return { stages: stages.length ? stages : STAGES, flags, langs: lang === 'all' ? LANGUAGES : [lang] };
}

/** Resolves with the exit code. `stdoutPath` sends the child's stdout to a file. */
function run(command, args, { cwd = REPO, env = {}, stdoutPath } = {}) {
  return new Promise((resolve, reject) => {
    const fd = stdoutPath ? openSync(stdoutPath, 'w') : null;
    const child = spawn(command, args, {
      cwd, env: { ...process.env, ...env }, stdio: ['ignore', fd ?? 'inherit', 'inherit'],
    });
    const finish = (settle, value) => { if (fd !== null) closeSync(fd); settle(value); };
    child.on('error', (e) => finish(reject, new Stop(2, `${command}: ${e.message}`)));
    child.on('close', (code) => finish(resolve, code ?? 2));
  });
}

async function must(what, exitCode, promise) {
  const code = await promise;
  if (code !== 0) throw new Stop(exitCode, `${what} failed with exit code ${code}`);
}

const configs = new Map(LANGUAGES.map((l) => [l, JSON.parse(readFileSync(join(HERE, 'languages', `${l}.json`), 'utf8'))]));

/** Runs a language's `dump` or `api` command into `out/`, and returns the file. */
async function produce(lang, kind, name, env = {}) {
  const spec = configs.get(lang)[kind];
  if (!spec) throw new Stop(2, `parity/languages/${lang}.json has no "${kind}" command`);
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
  for (const l of langs) {
    heading(`${stage}: ${l} against ts`);
    await must(`${stage} gate, ${l}`, 1,
      run('node', ['--max-old-space-size=4096', join(HERE, 'gate.mjs'), stage, l, ...flags]));
    if (stage === 'full') {
      await must(`table gate, ${l}`, 1, run('node', [join(HERE, 'tables-gate.mjs'), l, ...flags]));
    }
  }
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
  const { stages, flags, langs } = parseArgs(process.argv.slice(2));
  mkdirSync(OUT, { recursive: true });
  for (const stage of stages) {
    if (stage === 'api') await apiStage(langs);
    else await dumpStage(stage, langs, flags);
  }
  console.log(`\nparity: passed: ${stages.join(' ')}, for ${langs.join(' ')}`);
} catch (e) {
  if (!(e instanceof Stop)) throw e;
  console.error(`\nparity: ${e.message}`);
  process.exitCode = e.code;
}
