import api from "./api";

export const login = async (email, senha) => {
  try {
    const response = await api.post("/auth/login", {
      email,
      senha,
    });
    return response.data;
  } catch (error) {
    throw error;
  }
};

export const primeiroAcesso = async (email, novaSenha) => {
  try {
    const response = await api.post("/auth/primeiro-acesso", {
      email,
      novaSenha,
    });
    return response.data;
  } catch (error) {
    throw error;
  }
};

export const redefinirSenha = async (email, cpf) => {
  try {
    const response = await api.post('/auth/redefinir-senha', {
      email,
      cpf,
    });
    return response.data;
  } catch (error) {
    throw error;
  }
};

export const obterSessao = async () => {
  const response = await api.get("/auth/me");
  return response.data;
};

export const logout = async () => {
  await api.post("/auth/logout");
};
