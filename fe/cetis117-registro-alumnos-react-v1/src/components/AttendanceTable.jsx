import { formatDateMask } from '../utils/dateFormat'

function statusClasses(estado) {
  if (estado === 'SalidaGeneral') {
    return 'bg-fuchsia-100 text-fuchsia-800'
  }

  if (estado === 'Completado') {
    return 'bg-emerald-100 text-emerald-700'
  }

  if (estado === 'EntradaRegistrada') {
    return 'bg-amber-100 text-amber-800'
  }

  if (estado === 'AutorizacionEntrada') {
    return 'bg-sky-100 text-sky-800'
  }

  if (estado === 'AutorizacionSalida') {
    return 'bg-rose-100 text-rose-800'
  }

  if (estado === 'AutorizacionesEntradaSalida') {
    return 'bg-violet-100 text-violet-800'
  }

  return 'bg-slate-100 text-slate-700'
}

function statusLabel(estado) {
  if (estado === 'SalidaGeneral') {
    return 'Salida General'
  }

  if (estado === 'AutorizacionEntrada') {
    return 'Autorización de entrada'
  }

  if (estado === 'AutorizacionSalida') {
    return 'Autorización de salida'
  }

  if (estado === 'AutorizacionesEntradaSalida') {
    return 'Autorizaciones de entrada y salida'
  }

  return estado || '—'
}

function statusItems(registro) {
  if (registro.estado === 'Suspendido') {
    return [
      { label: 'Suspendido', className: 'bg-rose-700 text-white' },
      { label: registro.severidad || 'Sin severidad', className: 'bg-rose-100 text-rose-900' },
    ]
  }

  const tipos = (registro.tipoHorarioAutorizacion || '')
    .split(',')
    .map((tipo) => tipo.trim())
    .filter(Boolean)

  if (tipos.length) {
    const items = tipos.map((tipo) => ({
      label: tipo === 'ENTRADA'
        ? 'Entrada autorizada' + (registro.horaEntradaLimite ? ' · hasta ' + registro.horaEntradaLimite : '')
        : 'Salida autorizada',
      className: tipo === 'ENTRADA'
        ? 'bg-sky-100 text-sky-800'
        : 'bg-rose-100 text-rose-800',
    }))

    if (tipos.includes('ENTRADA') && registro.retardo === true) {
      items.push({ label: 'RETARDO', className: 'bg-rose-700 text-white' })
    }

    return items
  }

  return [{
    label: statusLabel(registro.estado),
    className: statusClasses(registro.estado),
  }]
}

function celdaSuspension(isSuspension, lado = '') {
  if (!isSuspension) return ''
  return `border-y-2 border-rose-600 bg-rose-50 ${lado === 'inicio' ? 'border-l-2' : ''} ${lado === 'fin' ? 'border-r-2' : ''}`
}

function textoAutorizacion(texto) {
  return (texto || '').replace(/^(Entrada|Salida):\s*/gm, '')
}

export default function AttendanceTable({
  registros = [],
}) {
  return (
    <section className="app-card overflow-hidden">
      <div className="border-b border-[#eadfce] px-5 py-5 sm:px-6">
        <h3 className="section-title">Bitácora de asistencia</h3>
        <p className="mt-1 text-sm text-cetis-muted">
          Entradas, salidas y autorizaciones registradas.
        </p>
      </div>

      {registros.length === 0 ? (
        <div className="px-5 py-10 text-center text-sm text-cetis-muted">
          No hay registros de asistencia disponibles.
        </div>
      ) : (
        <>
          <div className="hidden overflow-x-auto md:block">
            <table className="w-full min-w-[840px] text-left text-sm">
              <thead className="bg-cetis-cream text-cetis-wine">
                <tr>
                  {['Fecha', 'Entrada', 'Salida', 'Estado', 'Autorizó', 'Motivo'].map((item) => (
                    <th key={item} className="px-5 py-3 font-extrabold">
                      {item}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-[#eee3d5]">
                {registros.map((registro, index) => {
                  const esSuspension = registro.estado === 'Suspendido'
                  return (
                  <tr key={`${registro.fecha}-${index}`} className={esSuspension ? 'bg-rose-50' : 'bg-white'}>
                    <td className={`px-5 py-4 font-semibold ${celdaSuspension(esSuspension, 'inicio')}`}>
                      {esSuspension ? (
                        <div className="space-y-1 whitespace-nowrap">
                          <p>Inicio: {formatDateMask(registro.fechaInicioSuspencion || registro.fecha)}</p>
                          <p className="font-bold text-rose-800">Fin: {formatDateMask(registro.fechaFinSuspencion)}</p>
                        </div>
                      ) : formatDateMask(registro.fecha)}
                    </td>
                    <td className={`px-5 py-4 ${celdaSuspension(esSuspension)}`}>
                      <div className="inline-flex min-w-24 flex-col rounded-2xl border border-[#ead6b1] bg-[#fff8e8] px-4 py-2 shadow-sm">
                        <span className="text-[10px] font-black uppercase tracking-wide text-[#aa7722]">
                          Entrada
                        </span>
                        <span className="mt-0.5 text-lg font-black text-cetis-ink">
                          {registro.horaEntrada || '—'}
                        </span>
                      </div>
                    </td>
                    <td className={`px-5 py-4 ${celdaSuspension(esSuspension)}`}>
                      <div className="inline-flex min-w-24 flex-col rounded-2xl border border-[#e8c5cc] bg-[#fff1f4] px-4 py-2 shadow-sm">
                        <span className="text-[10px] font-black uppercase tracking-wide text-cetis-wine">
                          Salida
                        </span>
                        <span className="mt-0.5 text-lg font-black text-cetis-wine">
                          {registro.horaSalida || '—'}
                        </span>
                      </div>
                    </td>
                    <td className={`px-5 py-4 ${celdaSuspension(esSuspension)}`}>
                      <div className="flex flex-col items-start gap-1">
                        {statusItems(registro).map((item, itemIndex) => (
                          <span key={itemIndex} className={`pill ${item.className}`}>
                            {item.label}
                          </span>
                        ))}
                      </div>
                    </td>
                    <td className={`whitespace-pre-line px-5 py-4 ${celdaSuspension(esSuspension)}`}>{textoAutorizacion(registro.nombreAutoriza) || '—'}</td>
                    <td className={`whitespace-pre-line px-5 py-4 ${celdaSuspension(esSuspension, 'fin')}`}>
                      {textoAutorizacion(registro.motivo) || '—'}
                      {registro.retardo === true && (registro.tipoHorarioAutorizacion || '').split(',').map((tipo) => tipo.trim()).includes('ENTRADA') && (
                        <span className="mt-1 block font-semibold text-rose-700">
                          Llegó en tiempo posterior a la hora autorizada.
                        </span>
                      )}
                    </td>
                  </tr>
                  )
                })}
              </tbody>
            </table>
          </div>

          <div className="space-y-3 p-4 md:hidden">
            {registros.map((registro, index) => {
              const esSuspension = registro.estado === 'Suspendido'
              return (
              <article
                key={`${registro.fecha}-${index}`}
                className={`rounded-2xl border p-4 ${esSuspension ? 'border-2 border-rose-600 bg-rose-50' : 'border-[#eadfce] bg-cetis-creamLight'}`}
              >
                <div className="flex items-start justify-between gap-3">
                  <div>
                    {esSuspension ? (
                      <div className="font-bold text-rose-800">
                        <p>Inicio: {formatDateMask(registro.fechaInicioSuspencion || registro.fecha)}</p>
                        <p>Fin: {formatDateMask(registro.fechaFinSuspencion)}</p>
                      </div>
                    ) : <p className="font-black text-cetis-ink">{formatDateMask(registro.fecha)}</p>}
                    <div className="mt-2 grid grid-cols-2 gap-2">
                      <div className="rounded-xl border border-[#ead6b1] bg-[#fff8e8] px-3 py-2">
                        <span className="block text-[10px] font-black uppercase tracking-wide text-[#aa7722]">
                          Entrada
                        </span>
                        <span className="mt-0.5 block text-base font-black text-cetis-ink">
                          {registro.horaEntrada || '—'}
                        </span>
                      </div>

                      <div className="rounded-xl border border-[#e8c5cc] bg-[#fff1f4] px-3 py-2">
                        <span className="block text-[10px] font-black uppercase tracking-wide text-cetis-wine">
                          Salida
                        </span>
                        <span className="mt-0.5 block text-base font-black text-cetis-wine">
                          {registro.horaSalida || '—'}
                        </span>
                      </div>
                    </div>
                  </div>
                  <span className="flex shrink-0 flex-col items-end gap-1">
                    {statusItems(registro).map((item, itemIndex) => (
                      <span key={itemIndex} className={`pill ${item.className}`}>
                        {item.label}
                      </span>
                    ))}
                  </span>
                </div>

                {(registro.nombreAutoriza || registro.motivo) && (
                  <div className="mt-3 rounded-xl bg-white p-3 text-sm">
                    <p>
                      <b>Autorizó:</b>
                      <span className="mt-1 block whitespace-pre-line">{textoAutorizacion(registro.nombreAutoriza) || '—'}</span>
                    </p>
                    <p className="mt-1">
                      <b>Motivo:</b>
                      <span className="mt-1 block whitespace-pre-line">{textoAutorizacion(registro.motivo) || '—'}</span>
                      {registro.retardo === true && (registro.tipoHorarioAutorizacion || '').split(',').map((tipo) => tipo.trim()).includes('ENTRADA') && (
                        <span className="mt-1 block font-semibold text-rose-700">
                          Llegó en tiempo posterior a la hora autorizada.
                        </span>
                      )}
                    </p>
                  </div>
                )}
              </article>
              )
            })}
          </div>
        </>
      )}
    </section>
  )
}
