import { NextResponse } from 'next/server'
import type { NextRequest } from 'next/server'

const COOKIE_SESSAO = 'apae_session'
const BACKEND_URL = process.env.BACKEND_URL || 'http://localhost:8080'

// Pergunta ao backend quem é o dono da sessão; o papel não vem do cliente
async function obterRole(request: NextRequest): Promise<string | null> {
  const sessao = request.cookies.get(COOKIE_SESSAO)?.value
  if (!sessao) return null

  try {
    const resposta = await fetch(`${BACKEND_URL}/gestao-escolar/api/auth/me`, {
      headers: { cookie: `${COOKIE_SESSAO}=${sessao}` },
      cache: 'no-store',
    })
    if (!resposta.ok) return null
    const dados = await resposta.json()
    return dados.role ?? null
  } catch {
    return null
  }
}

export async function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl

  const exigeAdmin = pathname.startsWith('/admin')
  const exigeProfessor = pathname.startsWith('/professor')

  if (!exigeAdmin && !exigeProfessor) {
    return NextResponse.next()
  }

  const role = await obterRole(request)
  const roleEsperado = exigeAdmin ? 'ADMIN' : 'TEACHER'

  if (role !== roleEsperado) {
    const loginUrl = request.nextUrl.clone()
    loginUrl.pathname = '/login'
    loginUrl.search = exigeAdmin ? '?tipo=admin' : '?tipo=professor'
    return NextResponse.redirect(loginUrl)
  }

  return NextResponse.next()
}

export const config = {
  matcher: ['/', '/admin/:path*', '/professor/:path*'],
}
