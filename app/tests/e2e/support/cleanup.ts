import fs from 'node:fs';
import { request } from '@playwright/test';
import { ADMIN_STORAGE_STATE, e2eEnv } from './env';

type StorageState = {
  origins: { origin: string; localStorage: { name: string; value: string }[] }[];
};

export function lerTokenAdmin(storageStatePath: string = ADMIN_STORAGE_STATE): string {
  const state = JSON.parse(fs.readFileSync(storageStatePath, 'utf-8')) as StorageState;
  const token = state.origins
    .flatMap((o) => o.localStorage)
    .find((item) => item.name === 'token')?.value;

  if (!token) {
    throw new Error(`[E2E] Token não encontrado no localStorage de ${storageStatePath}`);
  }
  return token;
}

export async function apagarTurma(turmaId: string): Promise<void> {
  if (!turmaId) {
    throw new Error('[E2E] apagarTurma precisa do id da turma.');
  }

  const api = await request.newContext({
    extraHTTPHeaders: { Authorization: `Bearer ${lerTokenAdmin()}` },
  });

  try {
    const resposta = await api.delete(`${e2eEnv.apiURL}/turmas/${encodeURIComponent(turmaId)}`);
    if (!resposta.ok() && resposta.status() !== 404) {
      throw new Error(
        `[E2E] Falha ao apagar a turma ${turmaId}: HTTP ${resposta.status()} ${await resposta.text()}`,
      );
    }
  } finally {
    await api.dispose();
  }
}

export async function inativarProfessor(professorId: string): Promise<void> {
  if (!professorId) {
    throw new Error('[E2E] inativarProfessor precisa do id do professor.');
  }

  const api = await request.newContext({
    extraHTTPHeaders: { Authorization: `Bearer ${lerTokenAdmin()}` },
  });

  try {
    const resposta = await api.patch(
      `${e2eEnv.apiURL}/professores/${encodeURIComponent(professorId)}/inativar`,
    );
    if (!resposta.ok() && resposta.status() !== 404) {
      throw new Error(
        `[E2E] Falha ao inativar o professor ${professorId}: HTTP ${resposta.status()} ${await resposta.text()}`,
      );
    }
  } finally {
    await api.dispose();
  }
}
