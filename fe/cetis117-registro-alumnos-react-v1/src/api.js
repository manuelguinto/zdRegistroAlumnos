const API_BASE_URL =
  import.meta.env.VITE_API_BASE_URL ||
  'https://zdregistroalumnos-482614074090.us-central1.run.app'

async function request(path, options = {}) {
  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    headers: {
      Accept: 'application/json',
      ...(options.body && !(options.body instanceof FormData) ? { 'Content-Type': 'application/json' } : {}),
      ...(options.headers || {}),
    },
  })

  let data = null

  try {
    data = await response.json()
  } catch {
    data = null
  }

  if (!response.ok) {
    const error = new Error(
      data?.error ||
        data?.mensaje ||
        `Error HTTP ${response.status}`,
    )
    error.detalles = data?.errores || []
    throw error
  }

  return data
}

export function validarAcceso(codigo) {
  return request(
    `/api/acceso/validar?codigo=${encodeURIComponent(codigo)}`,
  )
}

export function consultarAlumnos(codigo, filtros = {}) {
  const params = new URLSearchParams({ codigo })

  Object.entries(filtros).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      params.set(key, String(value).trim())
    }
  })

  return request(`/api/alumnos/consulta?${params.toString()}`)
}

export function obtenerGrupos(codigo) {
  return request(
    `/api/grupos?codigo=${encodeURIComponent(codigo)}`,
  )
}

export function crearAutorizacion(payload) {
  return request('/api/autorizaciones', {
    method: 'POST',
    body: JSON.stringify(payload),
  })
}

export { API_BASE_URL }

export function guardarCatalogo(tipo, datos, codigo) {
  return request(`/api/${tipo}`, {
    method: 'POST',
    headers: { 'X-Codigo-Sistema': codigo },
    body: JSON.stringify(datos),
  })
}

export function importarCatalogo(tipo, archivo, codigo) {
  const body = new FormData()
  body.append('file', archivo)
  return request(`/api/${tipo}/importar`, {
    method: 'POST', headers: { 'X-Codigo-Sistema': codigo }, body,
  })
}

export async function exportarAlumnos(codigo) {
  return exportarCsv('alumnos', codigo)
}

export async function exportarGrupos(codigo) {
  return exportarCsv('grupos', codigo)
}

async function exportarCsv(tipo, codigo) {
  const response = await fetch(`${API_BASE_URL}/api/${tipo}/exportar`, {
    headers: { Accept: 'text/csv', 'X-Codigo-Sistema': codigo },
    cache: 'no-store',
  })
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    throw new Error(data?.error || `No se pudo exportar el archivo (HTTP ${response.status}).`)
  }
  if (!response.headers.get('Content-Type')?.toLowerCase().includes('text/csv')) {
    throw new Error('El servidor no devolvió un archivo CSV. Intenta nuevamente.')
  }
  return response.blob()
}

export function obtenerHorariosGrupo(idGrupo, codigo, tipoHorario = 'SALIDA') {
  return request(`/api/grupos/${encodeURIComponent(idGrupo)}/horarios?tipoHorario=${encodeURIComponent(tipoHorario)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function guardarHorarioGrupo(idGrupo, datos, codigo) {
  return request(`/api/grupos/${encodeURIComponent(idGrupo)}/horarios`, {
    method: 'PUT', headers: { 'X-Codigo-Sistema': codigo }, body: JSON.stringify(datos),
  })
}

export function consultarRetardos(fecha, codigo) {
  return request(`/api/asistencia/retardos?fecha=${encodeURIComponent(fecha)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function listarUsuariosSistema(codigo) {
  return request('/api/usuarios-sistema', {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function crearUsuarioSistema(datos, codigo) {
  return request('/api/usuarios-sistema', {
    method: 'POST',
    headers: { 'X-Codigo-Sistema': codigo },
    body: JSON.stringify(datos),
  })
}

export function actualizarUsuarioSistema(idUsuario, datos, codigo) {
  return request(`/api/usuarios-sistema/${encodeURIComponent(idUsuario)}`, {
    method: 'PUT',
    headers: { 'X-Codigo-Sistema': codigo },
    body: JSON.stringify(datos),
  })
}

export function eliminarUsuarioSistema(idUsuario, codigo) {
  return request(`/api/usuarios-sistema/${encodeURIComponent(idUsuario)}`, {
    method: 'DELETE',
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function listarSuspensiones(codigo, filtros = {}) {
  const params = new URLSearchParams()
  Object.entries(filtros).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      params.set(key, String(value).trim())
    }
  })
  const query = params.size ? `?${params.toString()}` : ''
  return request(`/api/suspensiones${query}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function crearSuspension(datos, codigo) {
  return request('/api/suspensiones', {
    method: 'POST',
    headers: { 'X-Codigo-Sistema': codigo },
    body: JSON.stringify(datos),
  })
}

export function cancelarSuspension(idSuspension, codigo) {
  return request(`/api/suspensiones/${encodeURIComponent(idSuspension)}`, {
    method: 'DELETE',
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

function monitoreoQuery(fecha, filtros = {}) {
  const params = new URLSearchParams()
  if (fecha) params.set('fecha', fecha)
  Object.entries(filtros).forEach(([key, value]) => {
    if (value !== undefined && value !== null && String(value).trim() !== '') params.set(key, String(value).trim())
  })
  return params.toString()
}

export function consultarResumenMonitoreo(fecha, codigo) {
  return request(`/api/monitoreo/resumen?${monitoreoQuery(fecha)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function consultarFaltasMonitoreo(fecha, filtros, codigo) {
  return request(`/api/monitoreo/faltas?${monitoreoQuery(fecha, filtros)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function consultarRetardosMonitoreo(fecha, filtros, codigo) {
  return request(`/api/monitoreo/retardos?${monitoreoQuery(fecha, filtros)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function consultarFaltasPorGrupo(fecha, idGrupo, codigo) {
  return request(`/api/monitoreo/faltas/grupos?${monitoreoQuery(fecha, { idGrupo })}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export function consultarSuspensionesActivasMonitoreo(filtros, codigo) {
  return request(`/api/monitoreo/suspensiones-activas?${monitoreoQuery('', filtros)}`, {
    headers: { 'X-Codigo-Sistema': codigo },
  })
}

export async function exportarMonitoreo(tipo, fecha, filtros, codigo) {
  const query = monitoreoQuery(fecha, { tipo, ...filtros })
  const response = await fetch(`${API_BASE_URL}/api/monitoreo/exportar?${query}`, {
    headers: { Accept: 'application/vnd.ms-excel', 'X-Codigo-Sistema': codigo },
    cache: 'no-store',
  })
  if (!response.ok) {
    const data = await response.json().catch(() => null)
    throw new Error(data?.error || data?.mensaje || `No se pudo exportar el archivo (HTTP ${response.status}).`)
  }
  return response.blob()
}
