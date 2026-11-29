import { useEffect, useState } from 'react'
import { cancelarSuspension, consultarAlumnos, crearSuspension, listarSuspensiones } from '../api'

const SEVERIDADES = [
  { value: 'DISCIPLINARIA', label: 'Disciplinaria', color: 'bg-emerald-500' },
  { value: 'ACUMULADA', label: 'Acumulada', color: 'bg-amber-400' },
  { value: 'CRÍTICA', label: 'Crítica', color: 'bg-rose-600' },
]

function fechaHoy() {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'America/Mexico_City', year: 'numeric', month: '2-digit', day: '2-digit',
  }).format(new Date())
}

function fechaVisible(fecha) {
  if (!fecha) return '—'
  const [year, month, day] = fecha.split('-')
  return year && month && day ? `${day}/${month}/${year}` : fecha
}

function severidadInfo(valor) {
  const clave = String(valor || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toUpperCase()
  return SEVERIDADES.find((item) => item.value.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toUpperCase() === clave)
    || SEVERIDADES[0]
}

function estadoInfo(estado) {
  const catalogo = {
    ACTIVA: ['Activa', 'bg-emerald-100 text-emerald-800'],
    PROGRAMADA: ['Programada', 'bg-sky-100 text-sky-800'],
    FINALIZADA: ['Finalizada', 'bg-slate-100 text-slate-700'],
    CANCELADA: ['Cancelada', 'bg-rose-100 text-rose-800'],
  }
  return catalogo[estado] || [estado || '—', 'bg-slate-100 text-slate-700']
}

export default function SuspensionsModule({ codigo, grupos = [] }) {
  const [suspensiones, setSuspensiones] = useState([])
  const [filtros, setFiltros] = useState({ idGrupo: '', nombre: '', iniciales: '', estado: '' })
  const [cargando, setCargando] = useState(true)
  const [guardando, setGuardando] = useState(false)
  const [error, setError] = useState('')
  const [mensaje, setMensaje] = useState('')
  const [formularioAbierto, setFormularioAbierto] = useState(false)
  const [tipoBusqueda, setTipoBusqueda] = useState('iniciales')
  const [busqueda, setBusqueda] = useState('')
  const [alumnosEncontrados, setAlumnosEncontrados] = useState([])
  const [alumnoSeleccionado, setAlumnoSeleccionado] = useState(null)
  const [fechaInicio, setFechaInicio] = useState(fechaHoy)
  const [fechaFin, setFechaFin] = useState('')
  const [severidad, setSeveridad] = useState('DISCIPLINARIA')
  const [motivo, setMotivo] = useState('')

  useEffect(() => { cargarSuspensiones() }, [])

  async function cargarSuspensiones(filtrosAplicados = filtros) {
    setCargando(true)
    setError('')
    try {
      setSuspensiones(await listarSuspensiones(codigo, filtrosAplicados) || [])
    } catch (err) {
      setError(err.message)
    } finally {
      setCargando(false)
    }
  }

  async function buscarAlumno(event) {
    event?.preventDefault()
    if (!busqueda.trim()) return
    setError('')
    try {
      const filtrosAlumno = tipoBusqueda === 'iniciales'
        ? { iniciales: busqueda.trim().toUpperCase() }
        : { nombre: busqueda.trim() }
      const resultado = await consultarAlumnos(codigo, filtrosAlumno)
      setAlumnosEncontrados(resultado || [])
      if (!resultado?.length) setError('No se encontró ningún alumno con esos datos.')
    } catch (err) {
      setError(err.message)
    }
  }

  async function registrar(event) {
    event.preventDefault()
    if (!alumnoSeleccionado) {
      setError('Busca y selecciona un alumno antes de guardar.')
      return
    }
    setGuardando(true)
    setError('')
    setMensaje('')
    try {
      await crearSuspension({
        idAlumno: alumnoSeleccionado.idAlumno,
        fechaInicioSuspencion: fechaInicio,
        fechaFinSuspencion: fechaFin,
        motivoSuspencion: motivo.trim(),
        severidad,
      }, codigo)
      setMensaje(`Suspensión registrada para ${alumnoSeleccionado.nombreCompleto}.`)
      setFormularioAbierto(false)
      setAlumnoSeleccionado(null)
      setAlumnosEncontrados([])
      setBusqueda('')
      setMotivo('')
      setFechaInicio(fechaHoy())
      setFechaFin('')
      await cargarSuspensiones()
    } catch (err) {
      setError(err.message)
    } finally {
      setGuardando(false)
    }
  }

  async function cancelar(item) {
    if (!window.confirm(`¿Cancelar la suspensión de ${item.nombreAlumno}?`)) return
    setError('')
    setMensaje('')
    try {
      await cancelarSuspension(item.idSuspension, codigo)
      setMensaje(`La suspensión de ${item.nombreAlumno} se canceló.`)
      await cargarSuspensiones()
    } catch (err) {
      setError(err.message)
    }
  }

  function cambiarFiltro(campo, valor) {
    setFiltros((actuales) => ({ ...actuales, [campo]: valor }))
  }

  return (
    <section className="app-card overflow-hidden">
      <div className="flex flex-col gap-4 border-b border-[#eadfce] px-5 py-5 sm:flex-row sm:items-center sm:justify-between sm:px-6">
        <div>
          <h2 className="section-title">Suspensiones</h2>
          <p className="mt-1 text-sm text-cetis-muted">Consulta, registra y cancela suspensiones de alumnos.</p>
        </div>
        <button type="button" className="btn-primary" onClick={() => setFormularioAbierto((abierto) => !abierto)}>
          {formularioAbierto ? 'Cerrar registro' : 'Generar Suspensión'}
        </button>
      </div>

      {error && <p role="alert" className="mx-5 mt-4 rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm font-semibold text-rose-800 sm:mx-6">{error}</p>}
      {mensaje && <p role="status" className="mx-5 mt-4 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-semibold text-emerald-800 sm:mx-6">{mensaje}</p>}

      {formularioAbierto && (
        <form onSubmit={registrar} className="m-5 space-y-5 rounded-2xl border border-slate-200 bg-slate-50 p-4 sm:m-6 sm:p-6">
          <div>
            <h3 className="font-black text-cetis-wine">Nueva suspensión</h3>
            <p className="mt-1 text-sm text-cetis-muted">El usuario que inició sesión quedará registrado como responsable.</p>
          </div>

          <div className="grid gap-3 sm:grid-cols-[180px_1fr_auto]">
            <select className="form-input" value={tipoBusqueda} onChange={(event) => setTipoBusqueda(event.target.value)} aria-label="Buscar alumno por">
              <option value="iniciales">Por iniciales</option>
              <option value="nombre">Por nombre</option>
            </select>
            <input className="form-input" value={busqueda} onChange={(event) => setBusqueda(event.target.value)} placeholder={tipoBusqueda === 'iniciales' ? 'Iniciales del alumno' : 'Nombre del alumno'} />
            <button className="btn-secondary" type="button" onClick={buscarAlumno}>Buscar alumno</button>
          </div>

          {alumnosEncontrados.length > 0 && !alumnoSeleccionado && (
            <div className="space-y-2 rounded-xl border border-[#eadfce] bg-white p-3">
              <p className="text-sm font-bold text-cetis-ink">Selecciona al alumno:</p>
              {alumnosEncontrados.map((alumno) => {
                const grupo = grupos.find((item) => String(item.idGrupo) === String(alumno.idGrupo))
                return (
                  <button key={alumno.idAlumno} type="button" onClick={() => setAlumnoSeleccionado(alumno)} className="flex w-full flex-col items-start rounded-lg border border-slate-200 px-3 py-2 text-left hover:border-cetis-gold hover:bg-cetis-cream sm:flex-row sm:items-center sm:justify-between">
                    <span className="font-bold text-cetis-ink">{alumno.nombreCompleto}</span>
                    <span className="text-sm text-cetis-muted">{alumno.iniciales} · {grupo?.nombre || `Grupo ${alumno.idGrupo}`}</span>
                  </button>
                )
              })}
            </div>
          )}

          {alumnoSeleccionado && (
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3">
              <span className="text-sm font-bold text-emerald-900">{alumnoSeleccionado.nombreCompleto} · {alumnoSeleccionado.iniciales}</span>
              <button type="button" className="text-sm font-bold text-emerald-800 underline" onClick={() => setAlumnoSeleccionado(null)}>Cambiar alumno</button>
            </div>
          )}

          <div className="grid gap-4 sm:grid-cols-2">
            <label className="form-label">Fecha de inicio
              <input type="date" required value={fechaInicio} onChange={(event) => setFechaInicio(event.target.value)} className="form-input mt-2 block" />
            </label>
            <label className="form-label">Fecha de fin
              <input type="date" required min={fechaInicio} value={fechaFin} onChange={(event) => setFechaFin(event.target.value)} className="form-input mt-2 block" />
            </label>
          </div>

          <fieldset>
            <legend className="form-label">Severidad</legend>
            <div className="mt-2 grid gap-2 sm:grid-cols-3">
              {SEVERIDADES.map((item) => (
                <label key={item.value} className={`flex cursor-pointer items-center gap-3 rounded-xl border bg-white px-4 py-3 ${severidad === item.value ? 'border-cetis-wine ring-2 ring-cetis-wine/10' : 'border-slate-200'}`}>
                  <input type="radio" name="severidad" value={item.value} checked={severidad === item.value} onChange={() => setSeveridad(item.value)} />
                  <span className={`h-4 w-4 shrink-0 rounded-full ${item.color}`} aria-label={`Semáforo ${item.label}`} />
                  <span className="font-semibold text-cetis-ink">{item.label}</span>
                </label>
              ))}
            </div>
          </fieldset>

          <label className="form-label block">Motivo de suspensión
            <textarea required rows="3" value={motivo} onChange={(event) => setMotivo(event.target.value)} className="form-input mt-2 block resize-y" placeholder="Describe el motivo de la suspensión" />
          </label>

          <button type="submit" className="btn-primary" disabled={guardando || !alumnoSeleccionado}>
            {guardando ? 'Guardando…' : 'Guardar suspensión'}
          </button>
        </form>
      )}

      <form onSubmit={(event) => { event.preventDefault(); cargarSuspensiones(filtros) }} className="grid gap-3 border-b border-[#eadfce] p-5 sm:grid-cols-2 lg:grid-cols-[1fr_1.2fr_0.8fr_0.9fr_auto] sm:p-6">
        <select className="form-input" value={filtros.idGrupo} onChange={(event) => cambiarFiltro('idGrupo', event.target.value)} aria-label="Filtrar por grupo">
          <option value="">Todos los grupos</option>
          {grupos.map((grupo) => <option key={grupo.idGrupo} value={grupo.idGrupo}>{grupo.nombre}</option>)}
        </select>
        <input className="form-input" placeholder="Nombre del alumno" value={filtros.nombre} onChange={(event) => cambiarFiltro('nombre', event.target.value)} />
        <input className="form-input uppercase" placeholder="Iniciales" value={filtros.iniciales} onChange={(event) => cambiarFiltro('iniciales', event.target.value.toUpperCase())} />
        <select className="form-input" value={filtros.estado} onChange={(event) => cambiarFiltro('estado', event.target.value)} aria-label="Filtrar por estado de suspensión">
          <option value="">Todos los estados</option>
          <option value="ACTIVA">Activa</option>
          <option value="PROGRAMADA">Programada</option>
          <option value="FINALIZADA">Finalizada</option>
          <option value="CANCELADA">Cancelada</option>
        </select>
        <button type="submit" className="btn-secondary">Filtrar</button>
      </form>

      {cargando ? (
        <p className="px-5 py-10 text-center text-sm text-cetis-muted">Cargando suspensiones…</p>
      ) : suspensiones.length === 0 ? (
        <p className="px-5 py-10 text-center text-sm text-cetis-muted">No hay suspensiones que coincidan con los filtros.</p>
      ) : (
        <>
          <div className="hidden overflow-x-auto xl:block">
            <table className="w-full min-w-[1500px] text-left text-sm">
              <thead className="bg-cetis-cream text-cetis-wine">
                <tr>{['Inicio', 'Grupo', 'Alumno', 'Iniciales', 'Estado', 'Severidad', 'Motivo de suspensión', 'Suspendió', 'Tutor', 'Teléfono del tutor', 'Acción'].map((titulo) => <th key={titulo} className="px-4 py-3 font-extrabold">{titulo}</th>)}</tr>
              </thead>
              <tbody className="divide-y divide-[#eee3d5]">
                {suspensiones.map((item) => {
                  const [etiquetaEstado, claseEstado] = estadoInfo(item.estado)
                  const severidadItem = severidadInfo(item.severidad)
                  return (
                    <tr key={item.idSuspension} className="align-top">
                      <td className="whitespace-nowrap px-4 py-4 font-semibold">{fechaVisible(item.fechaInicioSuspencion)}{item.fechaFinSuspencion && <span className="block text-xs text-cetis-muted">Fin: {fechaVisible(item.fechaFinSuspencion)}</span>}</td>
                      <td className="px-4 py-4">{item.nombreGrupo || '—'}</td>
                      <td className="px-4 py-4 font-bold">{item.nombreAlumno}</td>
                      <td className="px-4 py-4 font-bold text-cetis-wine">{item.iniciales || '—'}</td>
                      <td className="px-4 py-4"><span className={`pill ${claseEstado}`}>{etiquetaEstado}</span></td>
                      <td className="px-4 py-4"><SeverityLabel item={severidadItem} /></td>
                      <td className="max-w-xs whitespace-pre-wrap px-4 py-4">{item.motivoSuspencion || '—'}</td>
                      <td className="px-4 py-4">{item.nombreSuspendio || item.suspendidoPor || '—'}</td>
                      <td className="px-4 py-4">{item.nombreTutor || '—'}</td>
                      <td className="px-4 py-4">{item.telefonoTutor || '—'}</td>
                      <td className="px-4 py-4">{['ACTIVA', 'PROGRAMADA'].includes(item.estado) && <button type="button" onClick={() => cancelar(item)} className="btn-secondary px-3 py-2 text-rose-700">Cancelar</button>}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <div className="space-y-3 p-4 xl:hidden">
            {suspensiones.map((item) => {
              const [etiquetaEstado, claseEstado] = estadoInfo(item.estado)
              const severidadItem = severidadInfo(item.severidad)
              return (
                <article key={item.idSuspension} className="rounded-2xl border border-[#eadfce] bg-white p-4">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div><p className="font-black text-cetis-ink">{item.nombreAlumno}</p><p className="text-sm text-cetis-muted">{item.nombreGrupo} · {item.iniciales}</p></div>
                    <span className={`pill ${claseEstado}`}>{etiquetaEstado}</span>
                  </div>
                  <div className="mt-3 grid grid-cols-2 gap-3 text-sm">
                    <Info label="Inicio" value={fechaVisible(item.fechaInicioSuspencion)} />
                    <Info label="Severidad" value={<SeverityLabel item={severidadItem} />} />
                    <Info label="Motivo" value={item.motivoSuspencion} />
                    <Info label="Suspendió" value={item.nombreSuspendio || item.suspendidoPor} />
                    <Info label="Tutor" value={item.nombreTutor} />
                    <Info label="Teléfono del tutor" value={item.telefonoTutor} />
                    {item.fechaFinSuspencion && <Info label="Fin" value={fechaVisible(item.fechaFinSuspencion)} />}
                  </div>
                  {['ACTIVA', 'PROGRAMADA'].includes(item.estado) && <button type="button" onClick={() => cancelar(item)} className="btn-secondary mt-4 w-full text-rose-700">Cancelar suspensión</button>}
                </article>
              )
            })}
          </div>
        </>
      )}
    </section>
  )
}

function SeverityLabel({ item }) {
  return <span className="inline-flex items-center gap-2 whitespace-nowrap font-semibold"><span className={`h-3.5 w-3.5 rounded-full ${item.color}`} />{item.label}</span>
}

function Info({ label, value }) {
  return <div className="min-w-0 rounded-xl bg-cetis-cream p-3"><p className="text-xs font-bold uppercase tracking-wide text-cetis-muted">{label}</p><div className="mt-1 break-words font-semibold text-cetis-ink">{value || '—'}</div></div>
}
