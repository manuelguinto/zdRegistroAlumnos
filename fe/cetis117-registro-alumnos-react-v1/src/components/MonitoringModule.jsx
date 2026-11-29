import { useEffect, useState } from 'react'
import {
  consultarFaltasMonitoreo,
  consultarFaltasPorGrupo,
  consultarResumenMonitoreo,
  consultarRetardosMonitoreo,
  consultarSuspensionesActivasMonitoreo,
  exportarMonitoreo,
} from '../api'
import { ExcelIcon } from './Icons'

const secciones = [
  { id: 'resumen', label: 'Resumen' },
  { id: 'faltas', label: 'Alumnos que faltaron' },
  { id: 'retardos', label: 'Alumnos con retardo' },
  { id: 'grupos', label: 'Faltas por grupo' },
  { id: 'suspensiones', label: 'Suspensiones activas' },
]

function fechaHoy() {
  const partes = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Mexico_City', year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date())
  const valor = Object.fromEntries(partes.map(({ type, value }) => [type, value]))
  return `${valor.year}-${valor.month}-${valor.day}`
}

function nombreGrupo(grupo) {
  return grupo?.grupo || grupo?.nombreGrupo || grupo?.nombre || 'Grupo sin nombre'
}

function fechaCorta(fecha) {
  if (!fecha) return ''
  const partes = fecha.split('-')
  return partes.length === 3 ? `${partes[2]}/${partes[1]}/${partes[0]}` : fecha
}

export default function MonitoringModule({ codigo, grupos = [] }) {
  const [seccion, setSeccion] = useState('resumen')
  const [fecha, setFecha] = useState(fechaHoy)
  const [filtros, setFiltros] = useState({ idGrupo: '', nombre: '', iniciales: '' })
  const [aplicados, setAplicados] = useState({ idGrupo: '', nombre: '', iniciales: '' })
  const [datos, setDatos] = useState(null)
  const [filas, setFilas] = useState([])
  const [cargando, setCargando] = useState(false)
  const [exportando, setExportando] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    let vigente = true
    setCargando(true)
    setError('')
    const consulta = seccion === 'resumen'
      ? consultarResumenMonitoreo(fecha, codigo).then(resultado => ({ tipo: 'resumen', resultado }))
      : seccion === 'faltas'
        ? consultarFaltasMonitoreo(fecha, aplicados, codigo).then(resultado => ({ tipo: 'filas', resultado }))
        : seccion === 'retardos'
          ? consultarRetardosMonitoreo(fecha, aplicados, codigo).then(resultado => ({ tipo: 'filas', resultado }))
          : seccion === 'grupos'
            ? consultarFaltasPorGrupo(fecha, aplicados.idGrupo, codigo).then(resultado => ({ tipo: 'filas', resultado }))
            : consultarSuspensionesActivasMonitoreo(aplicados, codigo).then(resultado => ({ tipo: 'filas', resultado }))

    consulta.then(({ tipo, resultado }) => {
      if (!vigente) return
      if (tipo === 'resumen') setDatos(resultado)
      else setFilas(resultado || [])
    }).catch(err => {
      if (vigente) setError(err.message || 'No se pudo cargar la información de monitoreo.')
    }).finally(() => vigente && setCargando(false))
    return () => { vigente = false }
  }, [seccion, fecha, aplicados, codigo])

  function aplicarFiltros(event) {
    event.preventDefault()
    setAplicados({ ...filtros })
  }

  async function exportar(tipo) {
    setExportando(true)
    setError('')
    try {
      const filtrosExportacion = tipo === 'RESUMEN' ? {} : tipo === 'FALTAS_GRUPO'
        ? { idGrupo: aplicados.idGrupo }
        : aplicados
      const blob = await exportarMonitoreo(tipo, fecha, filtrosExportacion, codigo)
      const url = URL.createObjectURL(blob)
      const enlace = document.createElement('a')
      enlace.href = url
      enlace.download = `monitoreo-${tipo.toLowerCase()}-${fecha}.xls`
      document.body.appendChild(enlace)
      enlace.click()
      enlace.remove()
      URL.revokeObjectURL(url)
    } catch (err) {
      setError(err.message || 'No se pudo exportar el archivo XLS.')
    } finally {
      setExportando(false)
    }
  }

  const tipoExportacion = { resumen: 'RESUMEN', faltas: 'FALTAS', retardos: 'RETARDOS', grupos: 'FALTAS_GRUPO', suspensiones: 'SUSPENSIONES_ACTIVAS' }[seccion]

  return (
    <section className="space-y-5" aria-label="Monitoreo escolar">
      <div className="app-card p-3 sm:p-4">
        <nav aria-label="Submenú de monitoreo" className="grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-5">
          {secciones.map(opcion => (
            <button key={opcion.id} type="button" onClick={() => setSeccion(opcion.id)}
              aria-current={seccion === opcion.id ? 'page' : undefined}
              className={`min-h-11 rounded-xl px-3 py-2 text-sm font-extrabold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-cetis-wine ${seccion === opcion.id ? 'bg-cetis-wine text-white' : 'text-cetis-wine hover:bg-cetis-cream'}`}>
              {opcion.label}
            </button>
          ))}
        </nav>
      </div>

      <section className="app-card overflow-hidden">
        <div className="flex flex-col gap-4 border-b border-[#eadfce] p-5 sm:flex-row sm:items-end sm:justify-between sm:p-6">
          <div>
            <h2 className="text-xl font-black text-cetis-wine">{secciones.find(x => x.id === seccion)?.label}</h2>
            <p className="mt-1 text-sm text-cetis-muted">{seccion === 'suspensiones' ? 'Alumnos con una suspensión vigente.' : `Indicadores de asistencia del ${fecha}.`}</p>
          </div>
          <div className="flex flex-wrap items-end gap-3">
            {seccion !== 'suspensiones' && <label className="text-sm font-semibold text-slate-800">Fecha
              <input type="date" value={fecha} onChange={e => setFecha(e.target.value)} className="mt-1 block rounded-xl border border-[#dfd2c0] bg-white px-3 py-2" />
            </label>}
            <button type="button" onClick={() => exportar(tipoExportacion)} disabled={exportando || cargando} className="btn-export gap-2">
              <ExcelIcon className="h-5 w-5 shrink-0" />
              {exportando ? 'Preparando XLS…' : 'Exportar a XLS'}
            </button>
          </div>
        </div>

        {error && <p role="alert" className="mx-5 mt-4 rounded-xl border border-red-200 bg-red-50 p-3 text-sm font-semibold text-red-800 sm:mx-6">{error}</p>}

        {(seccion === 'faltas' || seccion === 'retardos' || seccion === 'grupos' || seccion === 'suspensiones') && (
          <form onSubmit={aplicarFiltros} className={`grid gap-3 border-b border-[#eadfce] p-5 sm:grid-cols-2 ${seccion === 'grupos' ? 'lg:grid-cols-[minmax(15rem,24rem)_auto]' : 'lg:grid-cols-[1fr_1.1fr_0.8fr_auto]'} sm:p-6`}>
            <label className="text-sm font-semibold">Grupo
              <select value={filtros.idGrupo} onChange={e => setFiltros(f => ({ ...f, idGrupo: e.target.value }))} className="mt-1 block w-full rounded-xl border border-[#dfd2c0] bg-white px-3 py-2.5">
                <option value="">Todos los grupos</option>
                {grupos.map((grupo, index) => <option key={grupo.idGrupo || index} value={grupo.idGrupo}>{grupo.nombre || grupo.nombreGrupo || 'Grupo sin nombre'}</option>)}
              </select>
            </label>
            {seccion !== 'grupos' && <>
              <label className="text-sm font-semibold">Nombre del alumno
                <input value={filtros.nombre} onChange={e => setFiltros(f => ({ ...f, nombre: e.target.value }))} placeholder="Buscar por nombre" className="mt-1 block w-full rounded-xl border border-[#dfd2c0] px-3 py-2.5" />
              </label>
              <label className="text-sm font-semibold">Iniciales
                <input value={filtros.iniciales} onChange={e => setFiltros(f => ({ ...f, iniciales: e.target.value }))} placeholder="Ej. MSGG" className="mt-1 block w-full rounded-xl border border-[#dfd2c0] px-3 py-2.5" />
              </label>
            </>}
            <button type="submit" className="btn-primary self-end justify-self-start">Aplicar filtros</button>
          </form>
        )}

        {cargando ? <p className="p-10 text-center text-sm text-cetis-muted">Cargando monitoreo…</p> :
          seccion === 'resumen' ? <Resumen datos={datos} /> :
            seccion === 'faltas' ? <Tabla filas={filas} vacio="No hay alumnos ausentes para los filtros seleccionados." columnas={[
              ['grupo', 'Grupo'], ['nombre', 'Alumno'], ['iniciales', 'Iniciales'], ['estado', 'Estado'],
            ]} /> :
              seccion === 'retardos' ? <Tabla filas={filas} vacio="No hay alumnos con retardo para los filtros seleccionados." columnas={[
                ['grupo', 'Grupo'], ['nombre', 'Alumno'], ['iniciales', 'Iniciales'], ['horaProgramada', 'Hora programada'], ['horaEntrada', 'Entrada'], ['minutosRetardo', 'Minutos de retardo'],
              ]} /> : seccion === 'grupos' ? <Tabla filas={filas} vacio="No hay grupos con datos para esta fecha." columnas={[
                ['grupo', 'Grupo'], ['inscritos', 'Inscritos'], ['suspendidos', 'Suspendidos'], ['elegibles', 'Alumnos considerados'], ['registrados', 'Registrados'], ['faltas', 'Faltas'], ['porcentajeAsistencia', 'Asistencia (%)'],
              ]} /> : <Tabla filas={filas} vacio="No hay suspensiones activas en este momento." columnas={[
                ['periodo', 'Periodo'], ['nombreGrupo', 'Grupo'], ['nombreAlumno', 'Alumno'], ['iniciales', 'Iniciales'], ['estado', 'Estado'], ['severidad', 'Severidad'], ['motivoSuspension', 'Motivo de suspensión'], ['nombreSuspendio', 'Suspendió'], ['nombreTutor', 'Tutor'], ['telefonoTutor', 'Teléfono del tutor'],
              ]} />}
      </section>
    </section>
  )
}

function Resumen({ datos }) {
  const indicadores = [
    ['Alumnos registrados', datos?.alumnosRegistrados ?? 0, 'bg-emerald-50 text-emerald-800'],
    ['Alumnos que faltaron', datos?.alumnosFaltaron ?? 0, 'bg-rose-50 text-rose-800'],
    ['Suspendidos hoy', datos?.alumnosSuspendidos ?? 0, 'bg-red-50 text-red-800'],
    ['Alumnos con retardo', datos?.alumnosConRetardo ?? 0, 'bg-amber-50 text-amber-900'],
  ]
  return <div className="space-y-6 p-5 sm:p-6">
    <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      {indicadores.map(([titulo, valor, clase]) => <article key={titulo} className={`rounded-2xl p-5 ${clase}`}>
        <p className="text-sm font-bold">{titulo}</p><p className="mt-2 text-3xl font-black">{valor}</p>
      </article>)}
    </div>
    <div className="grid gap-4 lg:grid-cols-2">
      <GrupoDestacado titulo="Mayor asistencia" grupo={datos?.grupoMayorAsistencia} />
      <GrupoDestacado titulo="Menor asistencia" grupo={datos?.grupoMenorAsistencia} />
    </div>
    <div className="overflow-hidden rounded-2xl border border-red-200">
      <div className="flex flex-wrap items-center justify-between gap-3 bg-red-50 px-4 py-3"><div><h3 className="font-black text-red-900">Suspensiones críticas activas hoy</h3>
        <p className="text-sm text-red-800">Se muestra el alumno y el grupo al que pertenece.</p></div>
        <span className="rounded-full bg-red-100 px-3 py-1 text-sm font-black text-red-900">{datos?.suspendidosCriticos?.length ?? 0}</span></div>
      <Tabla filas={datos?.suspendidosCriticos || []} vacio="No hay alumnos con suspensión crítica vigente hoy." columnas={[
        ['grupo', 'Grupo'], ['nombre', 'Alumno'], ['iniciales', 'Iniciales'], ['severidad', 'Severidad'], ['periodo', 'Periodo'], ['motivo', 'Motivo'],
      ]} compacto />
    </div>
  </div>
}

function GrupoDestacado({ titulo, grupo }) {
  return <article className="rounded-2xl border border-[#eadfce] bg-[#faf6ef] p-5">
    <p className="text-sm font-bold uppercase tracking-wide text-cetis-muted">{titulo}</p>
    {grupo ? <>
      <h3 className="mt-2 text-2xl font-black text-cetis-wine">{nombreGrupo(grupo)}</h3>
      <p className="mt-2 text-sm text-cetis-muted">{grupo.porcentajeAsistencia}% · {grupo.registrados} de {grupo.elegibles} alumnos considerados</p>
    </> : <p className="mt-2 text-sm text-cetis-muted">Sin grupos con alumnos considerados hoy.</p>}
  </article>
}

function Tabla({ filas = [], columnas, vacio, compacto = false }) {
  if (!filas.length) return <p className="p-8 text-center text-sm text-cetis-muted">{vacio}</p>
  return <div className="overflow-x-auto">
    <table className="w-full min-w-[680px] text-left text-sm">
      <thead className="bg-[#f8f3e9] text-cetis-wine"><tr>{columnas.map(([, titulo]) => <th key={titulo} className="px-4 py-3 font-black">{titulo}</th>)}</tr></thead>
      <tbody>{filas.map((fila, i) => <tr key={`${fila.nombre || fila.nombreAlumno || fila.grupo || fila.nombreGrupo || 'fila'}-${i}`} className="border-t border-[#eee5d8] align-top">
        {columnas.map(([llave]) => <td key={llave} className={`px-4 ${compacto ? 'py-3' : 'py-4'} ${llave === 'nombre' ? 'font-semibold text-slate-900' : 'text-slate-700'}`}>
          {llave === 'periodo' ? <div className="whitespace-nowrap">{fechaCorta(fila.fechaInicioSuspencion || fila.fechaInicio) || '—'}{(fila.fechaFinSuspencion || fila.fechaFin) && <span className="mt-1 block text-xs text-cetis-muted">Fin: {fechaCorta(fila.fechaFinSuspencion || fila.fechaFin)}</span>}</div> : <>{fila[llave] ?? '—'}{llave === 'porcentajeAsistencia' && fila[llave] != null ? '%' : ''}{llave === 'minutosRetardo' && fila[llave] != null ? ' min' : ''}</>}
        </td>)}
      </tr>)}</tbody>
    </table>
  </div>
}
