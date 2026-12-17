import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const script = resolve(dirname(fileURLToPath(import.meta.url)), 'generate-allure-report.sh');
const temporary = mkdtempSync(join(tmpdir(), 'allure-report-check-'));
const previous = [{ uuid: 'previous-1' }, { uuid: 'previous-2' }];
const scenarios = [
  { name: 'first-run', previous: [], exit: 0 },
  { name: 'append-current', exit: 0 },
  { name: 'partial-results', exit: 0 },
  { name: 'no-results', exit: 1, error: 'Нет файлов *-result.json', noCli: true },
  { name: 'empty-results', exit: 1, error: 'Нет файлов *-result.json', noCli: true },
  { name: 'unrelated-results', exit: 1, error: 'Нет файлов *-result.json', noCli: true },
  { name: 'unchanged-history', exit: 1, error: 'не добавила ровно одну запись' },
  { name: 'wrong-report', exit: 1, error: 'не соответствует UUID текущего отчёта' },
  { name: 'reused-report', exit: 1, error: 'уже был в истории' },
  { name: 'lost-history', exit: 1, error: 'не добавила ровно одну запись' },
  { name: 'reordered-history', exit: 1, error: 'удалены или переставлены' },
  { name: 'invalid-history', exit: 1, error: 'некорректный JSONL' },
  { name: 'missing-summary', exit: 1, error: 'нет корректного summary.json' },
  { name: 'missing-html', exit: 1, error: 'отсутствует или пуст файл' },
  { name: 'cli-error', exit: 7, error: 'генератор завершился с кодом 7' },
];

// Генератор подменён: проверяем передачу снимков и защиту истории без npm, браузера и сети.
const fakeCli = `#!/usr/bin/env node
const fs = require('node:fs');
const mode = process.env.ALLURE_CHECK_SCENARIO;
fs.writeFileSync('npx-arguments.json', JSON.stringify(process.argv.slice(2)));
if (mode === 'cli-error') process.exit(7);
fs.mkdirSync('site/allure-report', {recursive:true});
if (mode !== 'missing-html') fs.writeFileSync('site/allure-report/index.html', '<!doctype html><title>Fixture</title>');
const before = fs.existsSync('history.jsonl')
  ? fs.readFileSync('history.jsonl','utf8').trim().split(/\\r?\\n/).filter(Boolean).map(JSON.parse) : [];
const id = mode === 'reused-report' ? before.at(-1).uuid : 'current-report';
if (mode !== 'missing-summary') fs.writeFileSync('site/allure-report/summary.json', JSON.stringify({meta:{reportId:id}}));
let after = [...before, {uuid:mode === 'wrong-report' ? 'different-report' : id}];
if (mode === 'unchanged-history') after = before;
if (mode === 'lost-history') after = [{uuid:id}];
if (mode === 'reordered-history') after = [...before.reverse(), {uuid:id}];
fs.writeFileSync('history.jsonl', mode === 'invalid-history' ? 'broken' : after.map(JSON.stringify).join('\\n')+'\\n');
`;

try {
  for (const scenario of scenarios) {
    const root = join(temporary, scenario.name);
    for (const folder of ['scripts/testops', 'bin', 'tmp']) mkdirSync(join(root, folder), { recursive: true });
    copyFileSync(script, join(root, 'scripts/testops/generate-allure-report.sh'));
    writeFileSync(join(root, 'bin/npx'), fakeCli, { mode: 0o755 });
    const initial = scenario.previous ?? previous;
    if (initial.length) writeFileSync(join(root, 'history.jsonl'), initial.map(JSON.stringify).join('\n') + '\n');

    const resultDirectories = scenario.name === 'no-results' ? [] : ['api', 'ui'];
    for (const stage of resultDirectories) {
      const directory = join(root, `target/testops/${stage}/allure-results`);
      mkdirSync(directory, { recursive: true });
      if (['empty-results', 'unrelated-results'].includes(scenario.name)
          || (scenario.name === 'partial-results' && stage === 'api')) continue;
      writeFileSync(join(directory, 'fixture-result.json'), JSON.stringify({ uuid: stage, status: 'passed' }));
    }
    if (scenario.name === 'unrelated-results') {
      mkdirSync(join(root, 'target/allure-results'), { recursive: true });
      writeFileSync(join(root, 'target/allure-results/old-result.json'), '{}');
    }

    const result = spawnSync('bash', ['scripts/testops/generate-allure-report.sh'], {
      cwd: root,
      env: {
        ...process.env,
        PATH: `${join(root, 'bin')}:${process.env.PATH}`,
        TMPDIR: join(root, 'tmp'),
        ALLURE_VERSION: '3.34.1',
        ALLURE_CHECK_SCENARIO: scenario.name,
      },
      encoding: 'utf8',
    });
    const log = result.stdout + result.stderr;
    assert.equal(result.status, scenario.exit, `${scenario.name}: ${log}`);
    if (scenario.error) assert.ok(log.includes(scenario.error), `${scenario.name}: ${log}`);
    assert.deepEqual(readdirSync(join(root, 'tmp')), [], `${scenario.name}: temporary history snapshot leaked`);
    if (scenario.noCli) {
      assert.equal(existsSync(join(root, 'npx-arguments.json')), false, scenario.name);
    } else {
      const args = JSON.parse(readFileSync(join(root, 'npx-arguments.json'), 'utf8'));
      assert.ok(args.includes('target/testops/ui/allure-results'), scenario.name);
      assert.equal(args.includes('target/testops/api/allure-results'), scenario.name !== 'partial-results', scenario.name);
    }
    console.log(`OK: ${scenario.name}`);
  }
  console.log(`Allure report checks passed: ${scenarios.length} scenarios.`);
} finally {
  rmSync(temporary, { recursive: true, force: true });
}
