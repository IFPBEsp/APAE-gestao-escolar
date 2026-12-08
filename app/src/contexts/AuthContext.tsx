'use client'

import { createContext, useContext, useState, useEffect, ReactNode } from 'react';
import { obterSessao, logout as logoutService } from '@/services/authService';

interface Usuario {
  id: string;
  nome?: string;
  email: string;
  role: string;
}

interface AuthContextType {
  usuario: Usuario | null;
  professorId: string | null;
  loading: boolean;
  login: (usuario: Usuario) => void;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextType | undefined>(undefined);

// Remove restos do armazenamento antigo (token/role no navegador)
function limparArmazenamentoLegado() {
  localStorage.removeItem('usuarioLogado');
  localStorage.removeItem('token');
  localStorage.removeItem('role');
  sessionStorage.removeItem('token');
  document.cookie = 'token=; path=/; max-age=0';
  document.cookie = 'role=; path=/; max-age=0';
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    limparArmazenamentoLegado();

    // A identidade vem do backend, a partir do cookie HttpOnly
    obterSessao()
      // id é nulo para o administrador (igual ao login)
      .then((sessao) => setUsuario({ id: sessao.id as string, email: sessao.email, role: sessao.role }))
      .catch(() => setUsuario(null))
      .finally(() => setLoading(false));
  }, []);

  const login = (novoUsuario: Usuario) => {
    setUsuario(novoUsuario);
  };

  const logout = async () => {
    try {
      await logoutService();
    } catch (error) {
      console.error('Erro ao encerrar sessão:', error);
    }
    setUsuario(null);
    limparArmazenamentoLegado();
  };

  return (
    <AuthContext.Provider
      value={{
        usuario,
        professorId: usuario?.id ?? null,
        loading,
        login,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

// Hook customizado para usar o contexto
export function useAuth() {
  const context = useContext(AuthContext);
  if (context === undefined) {
    throw new Error('useAuth deve ser usado dentro de um AuthProvider');
  }
  return context;
}
