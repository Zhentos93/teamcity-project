import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('.', import.meta.url));
const localProject = `teamcityproject${process.env.TESTOPS_RUN_ID ? `-${process.env.TESTOPS_RUN_ID}` : ''}`;
const artifacts = resolve(root, process.env.ALLURE_INFRA_ARTIFACTS || `infra/artifacts/${localProject}`);

function readJson(name) {
  try {
    return JSON.parse(readFileSync(resolve(artifacts, name), 'utf8'));
  } catch (error) {
    if (error.code !== 'ENOENT') {
      console.warn(`Allure: не удалось прочитать ${name}; сведения об окружении могут быть неполными.`);
    }
    return null;
  }
}

function text(value) {
  return typeof value === 'string' && value.trim() ? value.trim() : 'не определено';
}

const browser = text(process.env.BROWSER);
const server = readJson('server-version.json');
// Имена профилей ограничены каталогом инфраструктуры; произвольные пути из BROWSER не читаем.
const browserCheck = ['chrome', 'firefox'].includes(browser) ? readJson(`${browser}-check.json`) : null;
const session = browserCheck?.status === 'passed' && Array.isArray(browserCheck.sessions)
  ? browserCheck.sessions.find(item => item?.actualBrowserName === browser)
  : null;

export default {
  name: 'Allure Report',
  historyPath: './history.jsonl',
  appendHistory: true,
  variables: {
    'Окружение': process.env.ALLURE_ENVIRONMENT?.trim() || 'Локальное',
    'TeamCity': text(server?.actual),
    'Браузер UI': browser,
    'Версия браузера (readiness)': text(session?.actualVersion),
  },
};
