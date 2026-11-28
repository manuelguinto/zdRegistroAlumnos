import { useState } from 'react'
import { consultarRetardos } from '../api'

const hoy = () => {
  const fecha = new Date()
  return new Date(fecha.getTime() - fecha.getTimezoneOffset() * 60000).toISOString().slice(0, 10)
}

export default function RetardosModule({ codigo }) {
  const [fecha, setFecha] = useState(hoy)
  const [filas, setFilas] = useState([])
  const [mensaje, setMensaje] = useState('')
  const [error, setError] = useState('')
  const [cargando, setCargando] = useState(false)

  async function consultar(event) {
    event.preventDefault()
    setCargando(true); setError(''); setMensaje('')
    try {
      const resultado = await consultarRetardos(fecha, codigo)
      setFilas(resultado.retardos || [])
      setMensaje(`Consulta informativa del ${resultado.fecha}. No modifica registros de asistencia.`)
    } catch (err) { setError(err.message || 'No se pudo consultar los retardos.') }
    finally { setCargando(false) }
  }

  return <section className="app-card p-5 sm:p-6" aria-label="Retardos">
    <div className="border-b border-[#eadfce] pb-4">
      <h2 className="text-xl font-black text-cetis-wine">Retardos</h2>
      <p className="mt-1 text-sm text-cetis-muted">Consulta informativa de alumnos cuya entrada registrada fue posterior al horario efectivo de su grupo.</p>
    </div>
    <form onSubmit={consultar} className="my-5 flex flex-wrap items-end gap-3">
      <label className="text-sm font-semibold">Fecha
        <input type="date" required value={fecha} onChange={e => setFecha(e.target.value)} className="mt-1 block rounded-xl border border-slate-300 px-3 py-2" />
      </label>
      <button className="btn-primary" disabled={cargando}>{cargando ? 'Consultando…' : 'Consultar'}</button>
    </form>
    {error && <p role="alert" className="mb-4 rounded-xl bg-red-50 p-3 text-sm text-red-800">{error}</p>}
    {mensaje && <p role="status" className="mb-4 rounded-xl bg-emerald-50 p-3 text-sm text-emerald-900">{mensaje}</p>}
    {mensaje && <>
      {!filas.length ? <p className="rounded-xl bg-cetis-cream p-4 text-sm">No hay retardos registrados para esta fecha.</p> :
        <div className="overflow-x-auto"><table className="w-full min-w-[720px] text-left text-sm"><thead><tr className="bg-cetis-cream text-cetis-wine"><th className="p-3">Alumno</th><th className="p-3">Grupo</th><th className="p-3">Hora programada</th><th className="p-3">Entrada registrada</th><th className="p-3">Minutos de retardo</th></tr></thead>
          <tbody>{filas.map(f => <tr key={`${f.idAlumno}-${f.fecha}`} className="border-b border-slate-100"><td className="p-3 font-semibold">{f.nombre}</td><td className="p-3">{f.nombreGrupo || f.idGrupo}</td><td className="p-3">{f.horaProgramada}</td><td className="p-3">{f.horaEntrada}</td><td className="p-3 font-bold text-cetis-wine">{f.minutosRetardo}</td></tr>)}</tbody>
        </table></div>}
    </>}
  </section>
}
