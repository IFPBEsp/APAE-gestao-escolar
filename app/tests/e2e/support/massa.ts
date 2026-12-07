import { randomBytes } from 'node:crypto';

/** Identificador único da execução, usado para diferenciar a massa entre execuções. */
export function gerarRunId(): string {
  return `${Date.now().toString(36)}${randomBytes(3).toString('hex')}`;
}

function digitoVerificador(digitos: number[]): number {
  const pesoInicial = digitos.length + 1;
  const soma = digitos.reduce((acc, d, i) => acc + d * (pesoInicial - i), 0);
  const resto = (soma * 10) % 11;
  return resto === 10 ? 0 : resto;
}

/** Verifica os dígitos verificadores de um CPF (aceita com ou sem máscara). */
export function cpfEhValido(cpf: string): boolean {
  const numeros = cpf.replace(/\D/g, '');
  if (numeros.length !== 11 || /^(\d)\1{10}$/.test(numeros)) return false;

  const digitos = [...numeros].map(Number);
  return (
    digitoVerificador(digitos.slice(0, 9)) === digitos[9] &&
    digitoVerificador(digitos.slice(0, 10)) === digitos[10]
  );
}

/**
 * Gera um CPF válido (11 dígitos, sem máscara) derivado do runId.
 * Os 9 dígitos-base vêm de um hash FNV-1a do runId, então runIds diferentes
 * produzem CPFs diferentes; sequências repetidas (111.111.111-11) são evitadas.
 */
export function cpfValidoUnico(runId: string): string {
  let hash = 0x811c9dc5;
  for (const char of runId) {
    hash ^= char.codePointAt(0)!;
    hash = Math.imul(hash, 0x01000193) >>> 0;
  }

  const base = [...String(hash % 1_000_000_000).padStart(9, '0')].map(Number);
  if (base.every((d) => d === base[0])) {
    base[8] = (base[8] + 1) % 10;
  }

  const dv1 = digitoVerificador(base);
  const dv2 = digitoVerificador([...base, dv1]);
  return [...base, dv1, dv2].join('');
}

export function formatarCpf(cpf: string): string {
  const n = cpf.replace(/\D/g, '');
  return `${n.slice(0, 3)}.${n.slice(3, 6)}.${n.slice(6, 9)}-${n.slice(9, 11)}`;
}

export type MassaProfessor = {
  nome: string;
  cpf: string;
  email: string;
  telefone: string;
  endereco: {
    cep: string;
    estado: string;
    cidade: string;
    bairro: string;
    rua: string;
    numero: string;
    complemento: string;
  };
  dataNascimento: string;
  formacao: string;
  dataContratacao: string;
};

export function massaProfessor(runId: string): MassaProfessor {
  return {
    nome: `Professor E2E ${runId}`,
    cpf: cpfValidoUnico(runId),
    email: `prof.e2e.${runId}@example.test`,
    telefone: '(83) 99999-0000',
    endereco: {
      cep: '58135-000',
      estado: 'PB',
      cidade: 'Esperança',
      bairro: 'Centro',
      rua: 'Rua E2E',
      numero: '100',
      complemento: 'Sala 1',
    },
    dataNascimento: '1990-05-10',
    formacao: 'Licenciatura em Educação Especial',
    dataContratacao: '2026-02-01',
  };
}
