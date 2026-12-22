/**
 * Which stages a run covers, for which languages. Each file in `languages/` lists the stages its
 * port has reached: a run that names no language skips the rest and says so, and asking one
 * language for a stage it has not reached is an error.
 */
export class Stop extends Error {
  constructor(code, message) { super(message); this.code = code; }
}

export const allStages = (bands) => [...Object.keys(bands.stages), 'api'];

/** Throws when a language file is unusable, or when it and `bands.json` disagree. */
export function checkLanguages(configs, bands) {
  const known = allStages(bands);
  const fail = (lang, what) => { throw new Stop(2, `parity/languages/${lang}.json: ${what}`); };
  for (const [lang, config] of configs) {
    if (!Array.isArray(config.stages) || config.stages.length === 0) fail(lang, 'needs "stages", the list of stages the port has reached');
    const unknown = config.stages.find((s) => !known.includes(s));
    if (unknown !== undefined) fail(lang, `unknown stage ${JSON.stringify(unknown)}; stages are ${known.join(', ')}`);
    if (!config.dump) fail(lang, 'has no "dump" command');
    if (config.stages.includes('api') !== Boolean(config.api)) fail(lang, 'an "api" command and the stage "api" go together');
    if (!bands.languages[lang]) fail(lang, 'has no entry under "languages" in bands.json');
    // Without this a stage could leave the list and every run would skip it.
    const pinned = Object.keys(bands.languages[lang].stages).find((s) => !config.stages.includes(s));
    if (pinned !== undefined) fail(lang, `bands.json has pins for stage ${pinned}, which "stages" does not list`);
  }
  for (const lang of Object.keys(bands.languages)) {
    if (!configs.has(lang)) throw new Stop(2, `bands.json has pins for "${lang}", which has no file in parity/languages`);
  }
}

/** `{ stages: [{ stage, langs, skipped }], flags, langs }`, in the order they run. */
export function plan(argv, configs, bands) {
  const known = allStages(bands);
  const languages = [...configs.keys()];
  const named = [];
  const flags = [];
  let lang = 'all';
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i];
    if (a === '--lang') lang = argv[++i] ?? '';
    else if (a.startsWith('--lang=')) lang = a.slice('--lang='.length);
    else if (a === '--allow-pin-drift') flags.push(a);
    else if (known.includes(a)) named.push(a);
    else throw new Stop(2, `unknown argument ${a}; stages are ${known.join(', ')}`);
  }
  if (lang !== 'all' && !languages.includes(lang)) {
    throw new Stop(2, `no language "${lang}" in parity/languages; have ${languages.join(', ')}`);
  }
  const langs = lang === 'all' ? languages : [lang];
  const reached = (l, stage) => configs.get(l).stages.includes(stage);
  const stages = (named.length ? named : known).map((stage) => ({
    stage,
    langs: langs.filter((l) => reached(l, stage)),
    skipped: langs.filter((l) => !reached(l, stage)),
  }));
  const none = stages.find((s) => s.langs.length === 0);
  if (none && named.length) {
    throw new Stop(2, `${langs.join(' and ')} has not reached stage ${none.stage}; see "stages" in parity/languages`);
  }
  return { stages: stages.filter((s) => s.langs.length > 0), flags, langs };
}
