import { useEffect, useState } from 'react'
import { guardarCatalogo, importarCatalogo, exportarAlumnos, exportarGrupos, guardarHorarioGrupo, obtenerHorariosGrupo } from '../api'

const grupoInicial = { nombre: '', horaEntrada: '07:00', horaSalida: '14:00' }
const diasSemana = [['lunes', 'Lunes'], ['martes', 'Martes'], ['miercoles', 'Miércoles'], ['jueves', 'Jueves'], ['viernes', 'Viernes']]
const semanaInicial = tipoHorario => Object.fromEntries(
  diasSemana.map(([dia]) => [dia, tipoHorario === 'ENTRADA' ? '07:00' : '14:00']),
)
const horariosIniciales = () => ({ ENTRADA: semanaInicial('ENTRADA'), SALIDA: semanaInicial('SALIDA') })
const alumnoInicial = {
  nombre: '', apellidoPaterno: '', apellidoMaterno: '', idGrupo: '',
  tutorNombre: '', tutorParentesco: '', tutorTelefono: '', tutorTelefonoAlternativo: '', tutorCorreo: '',
}

function HorarioSemanal({ tipo, valores, onChange }) {
  return <section className="mt-5 rounded-xl border border-slate-200 bg-white p-4" aria-label={`Horario ${tipo}`}>
    <div className="mb-3 flex items-center gap-3">
      <h4 className="font-bold text-cetis-wine">Horario de {tipo === 'ENTRADA' ? 'entrada' : 'salida'}</h4>
      <span className="rounded-full bg-cetis-cream px-3 py-1 text-xs font-black tracking-wide text-cetis-wine" aria-readonly="true">{tipo}</span>
    </div>
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
      {diasSemana.map(([dia, label]) => <Campo key={`${tipo}-${dia}`} label={label} name={`${tipo}-${dia}`} type="time" required={false}
        value={valores[dia]} onChange={e => onChange(dia, e.target.value)} />)}
    </div>
  </section>
}

function Campo({ label, name, value, onChange, type = 'text', required = true, ...props }) {
  return <label className="block text-sm font-semibold text-cetis-text">
    {label}{required ? ' *' : ' (opcional)'}
    <input className="mt-2 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5 font-normal focus:border-cetis-wine focus:outline-none focus:ring-2 focus:ring-cetis-wine/20"
      name={name} type={type} value={value} onChange={onChange} required={required} {...props} />
  </label>
}

export default function CatalogRegistration({ codigo, grupos, onSaved }) {
  const [vista, setVista] = useState(null)
  const [grupo, setGrupo] = useState(grupoInicial)
  const [mostrarHorarios, setMostrarHorarios] = useState(false)
  const [horarios, setHorarios] = useState(horariosIniciales)
  const [grupoHorario, setGrupoHorario] = useState('')
  const [horariosEditor, setHorariosEditor] = useState(horariosIniciales)
  const [alumno, setAlumno] = useState(alumnoInicial)
  const [tipo, setTipo] = useState('grupos')
  const [archivo, setArchivo] = useState(null)
  const [ocupado, setOcupado] = useState(false)
  const [error, setError] = useState('')
  const [detalles, setDetalles] = useState([])
  const [resultado, setResultado] = useState(null)
  const [aviso, setAviso] = useState('')
  const [descargando, setDescargando] = useState('')
  const [errorExportacion, setErrorExportacion] = useState('')
  const [mensajeExportacion, setMensajeExportacion] = useState('')

  useEffect(() => {
    if (vista !== 'horarios') return
    const predeterminados = horariosIniciales()
    setHorariosEditor(predeterminados)
    if (!grupoHorario) return
    let vigente = true
    Promise.all(['ENTRADA', 'SALIDA'].map(tipo => obtenerHorariosGrupo(grupoHorario, codigo, tipo)))
      .then(([entrada, salida]) => {
        if (!vigente) return
        setHorariosEditor({
          ENTRADA: Object.fromEntries(diasSemana.map(([dia]) => [dia, entrada.configurado ? (entrada[dia] || '') : predeterminados.ENTRADA[dia]])),
          SALIDA: Object.fromEntries(diasSemana.map(([dia]) => [dia, salida.configurado ? (salida[dia] || '') : predeterminados.SALIDA[dia]])),
        })
      }).catch(err => {
      if (vigente) {
        setHorariosEditor(predeterminados)
        setError(err.message || 'No se pudo consultar el horario existente.')
      }
    })
    return () => { vigente = false }
  }, [vista, grupoHorario, codigo])

  async function descargarCsv(tipo) {
    setDescargando(tipo); setErrorExportacion(''); setMensajeExportacion('')
    try {
      const archivo = await (tipo === 'grupos' ? exportarGrupos(codigo) : exportarAlumnos(codigo))
      const nombre = tipo === 'grupos' ? 'grupos_horarios_CETis117.csv' : 'alumnos_CETis117.csv'
      const url = URL.createObjectURL(archivo)
      const enlace = document.createElement('a')
      enlace.href = url
      enlace.download = nombre
      document.body.appendChild(enlace)
      try {
        enlace.click()
        setMensajeExportacion(`Descarga iniciada: ${nombre}. ${tipo === 'grupos' ? 'Incluye grupos y sus horarios semanales.' : 'Incluye todos los alumnos, activos e inactivos.'}`)
      } finally {
        enlace.remove()
        // Dar tiempo al navegador para comenzar la descarga antes de liberar el blob.
        window.setTimeout(() => URL.revokeObjectURL(url), 60000)
      }
    } catch (err) {
      setErrorExportacion(err.message || 'No se pudo descargar el CSV. Intenta nuevamente.')
    } finally { setDescargando('') }
  }

  function cambiarVista(valor) {
    if (valor === 'horarios' && vista !== 'horarios') {
      setHorariosEditor(horariosIniciales())
    }
    if (valor === 'grupos' && vista !== 'grupos') {
      setHorarios(horariosIniciales())
    }
    setVista(valor); setError(''); setDetalles([]); setResultado(null); setAviso('')
  }
  const cambiarGrupo = e => setGrupo(actual => ({ ...actual, [e.target.name]: e.target.value }))
  const cambiarAlumno = e => setAlumno(actual => ({ ...actual, [e.target.name]: e.target.value }))

  async function guardar(event) {
    event.preventDefault()
    setOcupado(true); setError(''); setDetalles([]); setResultado(null); setAviso('')
    try {
      let response
      if (vista === 'masiva') {
        if (!archivo) throw new Error('Selecciona un archivo CSV.')
        if (archivo.size > 10 * 1024 * 1024) throw new Error('El archivo no debe superar 10 MB.')
        response = await importarCatalogo(tipo, archivo, codigo)
      } else if (vista === 'horarios') {
        if (!grupoHorario) throw new Error('Selecciona un grupo.')
        response = await guardarHorarioGrupo(grupoHorario, {
          horarios: ['ENTRADA', 'SALIDA'].map(tipo => ({ tipoHorario: tipo, ...horariosEditor[tipo], activo: true })),
        }, codigo)
      } else {
        const datos = vista === 'grupos' ? {
          ...grupo,
          ...(mostrarHorarios ? { horarios: ['ENTRADA', 'SALIDA'].map(tipo => ({ tipoHorario: tipo, ...horarios[tipo], activo: true })) } : {}),
        } : {
          nombre: alumno.nombre.trim(),
          apellidoPaterno: alumno.apellidoPaterno.trim(), apellidoMaterno: alumno.apellidoMaterno.trim(),
          idGrupo: alumno.idGrupo,
          tutor: { nombre: alumno.tutorNombre.trim(), parentesco: alumno.tutorParentesco.trim(),
            telefono: alumno.tutorTelefono.trim(), telefonoAlternativo: alumno.tutorTelefonoAlternativo.trim(),
            correo: alumno.tutorCorreo.trim() },
        }
        response = await guardarCatalogo(vista, datos, codigo)
      }
      setResultado(response)
      if (vista === 'grupos') { setGrupo(grupoInicial); setMostrarHorarios(false); setHorarios(horariosIniciales()) }
      if (vista === 'alumnos') setAlumno(alumnoInicial)
      try { await onSaved() }
      catch { setAviso('Los datos se guardaron. Actualiza la consulta para ver los cambios.') }
    } catch (err) {
      setError(err.message); setDetalles(err.detalles || [])
    } finally { setOcupado(false) }
  }

  return <section className="app-card mb-5 p-5 sm:p-6" aria-labelledby="altas-titulo">
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div><h2 id="altas-titulo" className="text-xl font-black text-cetis-wine">Altas de grupos y alumnos</h2>
        <p className="mt-1 text-sm text-cetis-muted">Registra un grupo, un alumno o carga un archivo CSV.</p></div>
      <div className="flex flex-wrap gap-2">
        {[['grupos', 'Alta de grupo'], ['alumnos', 'Alta de alumno'], ['masiva', 'Alta masiva'], ['horarios', 'Horarios de grupo']].map(([valor, titulo]) =>
          <button key={valor} type="button" disabled={ocupado} aria-pressed={vista === valor}
            className={vista === valor ? 'btn-primary' : 'btn-secondary'} onClick={() => cambiarVista(valor)}>{titulo}</button>)}
        {vista && <button type="button" className="btn-secondary" disabled={ocupado} onClick={() => cambiarVista(null)}>Cerrar</button>}
        <button type="button" className="btn-secondary disabled:cursor-not-allowed disabled:opacity-50"
          disabled={Boolean(descargando) || ocupado} onClick={() => descargarCsv('alumnos')} aria-busy={descargando === 'alumnos'}>
          {descargando === 'alumnos' ? 'Descargando…' : 'Exportar alumnos CSV'}
        </button>
        <button type="button" className="btn-secondary disabled:cursor-not-allowed disabled:opacity-50"
          disabled={Boolean(descargando) || ocupado} onClick={() => descargarCsv('grupos')} aria-busy={descargando === 'grupos'}>
          {descargando === 'grupos' ? 'Descargando…' : 'Exportar grupos y horarios CSV'}
        </button>
      </div>
    </div>
    {errorExportacion && <p role="alert" className="mt-4 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">{errorExportacion}</p>}
    {mensajeExportacion && <p role="status" className="mt-4 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900">{mensajeExportacion}</p>}
    {vista && <form onSubmit={guardar} className="mt-6 border-t border-slate-200 pt-5">
      <fieldset disabled={ocupado}>
        {vista === 'grupos' && <>
          <div className="grid gap-4 sm:grid-cols-3">
            <Campo label="Nombre del grupo" name="nombre" placeholder="Ej. 1° A" value={grupo.nombre} onChange={cambiarGrupo} />
            <Campo label="Hora de entrada predeterminada" name="horaEntrada" type="time" required={false} value={grupo.horaEntrada} onChange={cambiarGrupo} />
            <Campo label="Hora de salida" name="horaSalida" type="time" value={grupo.horaSalida} onChange={cambiarGrupo} />
          </div>
          <div className="mt-5 rounded-2xl border border-slate-200 bg-slate-50 p-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div><h3 className="font-bold text-cetis-wine">Horarios de la semana</h3>
                <p className="mt-1 text-sm text-cetis-muted">Opcionales. Los días sin configurar usan la hora predeterminada correspondiente del grupo.</p></div>
              <button type="button" className="btn-secondary" aria-expanded={mostrarHorarios}
                onClick={() => setMostrarHorarios(actual => !actual)}>{mostrarHorarios ? 'No agregar horarios' : 'Agregar horarios'}</button>
            </div>
            {mostrarHorarios && <>
              <HorarioSemanal tipo="ENTRADA" valores={horarios.ENTRADA}
                onChange={(dia, hora) => setHorarios(actual => ({ ...actual, ENTRADA: { ...actual.ENTRADA, [dia]: hora } }))} />
              <HorarioSemanal tipo="SALIDA" valores={horarios.SALIDA}
                onChange={(dia, hora) => setHorarios(actual => ({ ...actual, SALIDA: { ...actual.SALIDA, [dia]: hora } }))} />
            </>}
          </div>
        </>}
        {vista === 'horarios' && <>
          <p className="mb-4 text-sm text-cetis-muted">Se guardarán dos horarios independientes para el grupo: ENTRADA y SALIDA.</p>
          <div className="mb-5 max-w-xl">
            <label className="block text-sm font-semibold">Grupo *<select required value={grupoHorario} onChange={e => setGrupoHorario(e.target.value)} className="mt-2 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5">
              <option value="">Selecciona un grupo</option>{grupos.map(g => <option key={g.idGrupo} value={g.idGrupo}>{g.nombre}</option>)}
            </select></label>
          </div>
          <HorarioSemanal tipo="ENTRADA" valores={horariosEditor.ENTRADA}
            onChange={(dia, hora) => setHorariosEditor(actual => ({ ...actual, ENTRADA: { ...actual.ENTRADA, [dia]: hora } }))} />
          <HorarioSemanal tipo="SALIDA" valores={horariosEditor.SALIDA}
            onChange={(dia, hora) => setHorariosEditor(actual => ({ ...actual, SALIDA: { ...actual.SALIDA, [dia]: hora } }))} />
        </>}
        {vista === 'alumnos' && <>
          <p className="mb-4 text-sm text-cetis-muted">El ID se asigna automáticamente: último ID registrado + 1. La huella usará ese mismo ID; también se generan las iniciales y el código del tutor.</p>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <Campo label="Nombre(s)" name="nombre" value={alumno.nombre} onChange={cambiarAlumno} />
            <Campo label="Apellido paterno" name="apellidoPaterno" value={alumno.apellidoPaterno} onChange={cambiarAlumno} />
            <Campo label="Apellido materno" name="apellidoMaterno" value={alumno.apellidoMaterno} onChange={cambiarAlumno} />
            <label className="block text-sm font-semibold">Grupo *<select name="idGrupo" required value={alumno.idGrupo} onChange={cambiarAlumno}
              className="mt-2 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5">
              <option value="">Selecciona un grupo</option>
              {grupos.map(g => <option key={g.idGrupo} value={g.idGrupo}>{g.nombre}</option>)}
            </select></label>
          </div>
          {!grupos.length && <p className="mt-3 text-sm text-amber-800">Primero registra un grupo para poder asignarlo al alumno.</p>}
          <h3 className="mb-4 mt-6 font-bold text-cetis-wine">Datos del tutor</h3>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <Campo label="Nombre del tutor" name="tutorNombre" value={alumno.tutorNombre} onChange={cambiarAlumno} />
            <Campo label="Parentesco" name="tutorParentesco" placeholder="Ej. Madre, padre o tutor" value={alumno.tutorParentesco} onChange={cambiarAlumno} />
            <Campo label="Teléfono" name="tutorTelefono" type="tel" value={alumno.tutorTelefono} onChange={cambiarAlumno} />
            <Campo label="Teléfono alternativo" name="tutorTelefonoAlternativo" type="tel" required={false} value={alumno.tutorTelefonoAlternativo} onChange={cambiarAlumno} />
            <Campo label="Correo" name="tutorCorreo" type="email" value={alumno.tutorCorreo} onChange={cambiarAlumno} />
          </div>
        </>}
        {vista === 'masiva' && <div className="grid gap-4 sm:grid-cols-2">
          <label className="block text-sm font-semibold">Tipo de carga *<select value={tipo} onChange={e => { setTipo(e.target.value); setResultado(null); setError(''); setDetalles([]) }}
            className="mt-2 w-full rounded-xl border border-slate-300 bg-white px-3 py-2.5">
            <option value="grupos">Registrar grupos</option><option value="alumnos">Registrar alumnos</option>
          </select></label>
          <label className="block text-sm font-semibold">Archivo CSV *<input type="file" required accept=".csv,text/csv" onChange={e => setArchivo(e.target.files?.[0] || null)} className="mt-2 block w-full rounded-xl border border-slate-300 p-2" /></label>
          <p className="text-sm text-cetis-muted sm:col-span-2">Carga primero los grupos. Usa CSV UTF-8 separado por comas, hasta 10 MB. Si hay errores de validación, no se guarda ningún registro. Los IDs existentes se actualizan. El CSV de grupos admite horario.lunes, horario.martes, horario.miercoles, horario.jueves, horario.viernes y horario.activo; los horarios son opcionales.</p>
        </div>}
        <button type="submit" className="btn-primary mt-5" disabled={ocupado || (vista === 'alumnos' && !grupos.length)}>
          {ocupado ? 'Guardando…' : vista === 'masiva' ? 'Validar e importar CSV' : vista === 'grupos' ? 'Guardar grupo' : vista === 'horarios' ? 'Guardar ambos horarios' : 'Guardar alumno'}
        </button>
      </fieldset>
    </form>}
    {error && <div role="alert" className="mt-4 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800">
      <p className="font-bold">{error}</p>
      {detalles.length > 0 && <div className="mt-3 max-h-72 overflow-auto"><table className="w-full text-left"><thead><tr><th className="p-2">Fila</th><th className="p-2">Campo</th><th className="p-2">Error</th></tr></thead>
        <tbody>{detalles.map((e, i) => <tr key={i} className="border-t border-red-200"><td className="p-2">{vista === 'masiva' ? e.fila : '—'}</td><td className="p-2">{e.campo || 'Registro'}</td><td className="p-2">{e.error}</td></tr>)}</tbody></table></div>}
    </div>}
    {resultado && <div role="status" className="mt-4 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900">
      <p className="font-bold">Datos guardados correctamente</p>
      {resultado.idGrupo && <p>ID del grupo asignado: <strong>{resultado.idGrupo}</strong></p>}
      {resultado.idAlumno && <p>ID del alumno y de su huella: <strong>{resultado.idAlumno}</strong></p>}
      <p>Insertados: {resultado.insertados} · Actualizados: {resultado.actualizados} · Rechazados: {resultado.rechazados}</p>
      {resultado.codigoTutorHash && <p className="mt-2">Código de acceso del tutor: <strong className="font-mono text-lg">{resultado.codigoTutorHash}</strong>. Compártelo únicamente con el tutor.</p>}
      {aviso && <p className="mt-2">{aviso}</p>}
    </div>}
  </section>
}
