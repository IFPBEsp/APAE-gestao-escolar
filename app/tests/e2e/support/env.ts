import fs from 'node:fs';
import path from 'node:path';

const envFile = path.resolve(__dirname, '../../../.env.e2e');
if (fs.existsSync(envFile)) {
  process.loadEnvFile(envFile);
}

function lerVariavel(nome: string, padrao: string): string {
  const valor = process.env[nome]?.trim();
  return valor ? valor : padrao;
}

function semBarraFinal(url: string): string {
  let fim = url.length;
  while (fim > 0 && url[fim - 1] === '/') fim--;
  return url.slice(0, fim);
}

export const e2eEnv = {
  baseURL: semBarraFinal(lerVariavel('E2E_BASE_URL', 'http://localhost:3002/gestao-escolar')),
  apiURL: semBarraFinal(lerVariavel('E2E_API_URL', 'http://localhost:8081/gestao-escolar/api')),
  user: lerVariavel('E2E_USER', 'admin@teste.local'),
  password: lerVariavel('E2E_PASSWORD', '12345678'),
  allowRemote: lerVariavel('E2E_ALLOW_REMOTE', '').toLowerCase() === 'true',
};

export const ADMIN_STORAGE_STATE = path.resolve(__dirname, '../.auth/admin.json');

const HOSTS_LOCAIS = new Set(['localhost', '127.0.0.1', '[::1]', '::1']);

function ehLocal(url: string, nome: string): boolean {
  let host: string;
  try {
    host = new URL(url).hostname;
  } catch {
    throw new Error(`[E2E] ${nome} não é uma URL válida: "${url}"`);
  }
  return HOSTS_LOCAIS.has(host);
}


export function garantirAmbienteLocal(): void {
  if (e2eEnv.allowRemote) return;

  const remotas = [
    ['E2E_BASE_URL', e2eEnv.baseURL],
    ['E2E_API_URL', e2eEnv.apiURL],
  ].filter(([nome, url]) => !ehLocal(url, nome));

  if (remotas.length > 0) {
    const lista = remotas.map(([nome, url]) => `  - ${nome}=${url}`).join('\n');
    throw new Error(
      '[E2E] Execução bloqueada: a suíte cria e apaga dados e só roda contra localhost.\n' +
        `${lista}\n` +
        'Se for intencional, defina E2E_ALLOW_REMOTE=true.',
    );
  }
}
