import { useEffect, useMemo, useState } from 'react'
import {
  consultarAlumnos,
  crearAutorizacion,
  obtenerGrupos,
} from '../api'
import AdminStudents from './AdminStudents'
import AuthorizationModule from './AuthorizationModule'
import GroupStatusModule from './GroupStatusModule'
import TutorDashboard from './TutorDashboard'
import GeneralExitModal from './GeneralExitModal'
import CatalogRegistration from './CatalogRegistration'
import SystemUsersModule from './SystemUsersModule'
import SuspensionsModule from './SuspensionsModule'
import MonitoringModule from './MonitoringModule'
import { nombreVisibleUsuarioSistema } from '../utils/usuarioSistema'

export default function AdminDashboard({
  codigo,
  usuario,
}) {
  const [grupos, setGrupos] = useState([])
  const [alumnos, setAlumnos] = useState([])
  const [loading, setLoading] = useState(true)
  const [generalLoading, setGeneralLoading] = useState(false)
  const [error, setError] = useState('')
  const [generalMessage, setGeneralMessage] = useState('')
  const [generalModalOpen, setGeneralModalOpen] = useState(false)
  const [alumnoSeleccionado, setAlumnoSeleccionado] = useState(null)
  const [seccionActiva, setSeccionActiva] = useState('consulta')

  const [filtros, setFiltros] = useState({
    idGrupo: '',
    nombre: '',
    iniciales: '',
  })

  const generalActiva = useMemo(
    () => grupos.some(
      (grupo) => grupo.estadoSalida === 'SALIDA_GENERAL',
    ),
    [grupos],
  )

  useEffect(() => {
    cargarInicial()
  }, [])

  async function cargarInicial() {
    setLoading(true)
    setError('')

    try {
      const [gruposData, alumnosData] = await Promise.all([
        obtenerGrupos(codigo),
        consultarAlumnos(codigo),
      ])

      setGrupos(gruposData || [])
      setAlumnos(alumnosData || [])
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  async function refrescarDespuesDeAutorizacion() {
    const [gruposData, alumnosData] = await Promise.all([
      obtenerGrupos(codigo),
      consultarAlumnos(codigo, filtros),
    ])

    setGrupos(gruposData || [])
    setAlumnos(alumnosData || [])
  }

  async function buscar() {
    setLoading(true)
    setError('')

    try {
      const data = await consultarAlumnos(
        codigo,
        filtros,
      )

      setAlumnos(data || [])
    } catch (err) {
      setError(err.message)
    } finally {
      setLoading(false)
    }
  }

  async function buscarAlumnoPorIniciales(iniciales) {
    const data = await consultarAlumnos(codigo, {
      iniciales,
    })

    return data?.[0] || null
  }

  async function crearSalidaGeneral(payload) {
    setGeneralLoading(true)
    setGeneralMessage('')
    setError('')

    try {
      const response = await crearAutorizacion(payload)

      setGeneralMessage(
        response?.mensaje ||
          'Salida general autorizada correctamente',
      )

      setGeneralModalOpen(false)

      await refrescarDespuesDeAutorizacion()

    } catch (err) {
      setError(err.message)
    } finally {
      setGeneralLoading(false)
    }
  }

  if (alumnoSeleccionado) {
    return (
      <div>
        <div className="mx-auto max-w-7xl px-4 pt-6 sm:px-6 lg:px-8">
          <button
            type="button"
            className="btn-secondary"
            onClick={() => setAlumnoSeleccionado(null)}
          >
            ← Volver a administración
          </button>
        </div>

        <TutorDashboard alumno={alumnoSeleccionado} mostrarCodigoTutor />
      </div>
    )
  }

  return (
    <>
      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        <section className="app-card mb-5 border-l-4 border-l-cetis-gold p-5 sm:p-6">
          <div className="flex flex-col gap-5 md:flex-row md:items-center md:justify-between">
            <div>
              <p className="text-sm font-bold uppercase tracking-[0.18em] text-[#b58b43]">
                Módulo administrativo
              </p>

              <h1 className="mt-1 text-2xl font-black text-cetis-wine sm:text-3xl">CAE - Control de Asistencia Escolar</h1>

              <p className="mt-2 text-sm text-cetis-muted">
                {nombreVisibleUsuarioSistema(usuario)} · {usuario.rol || 'Usuario de sistema'}
              </p>
            </div>

            <button
              type="button"
              onClick={() => setGeneralModalOpen(true)}
              disabled={generalActiva}
              className={`min-h-24 min-w-[220px] rounded-2xl border px-6 py-4 text-left shadow-sm transition ${
                generalActiva
                  ? 'cursor-not-allowed border-cetis-wine bg-cetis-wine text-white opacity-50'
                  : 'border-cetis-wine bg-cetis-wine text-white hover:bg-cetis-wineDark'
              }`}
            >
              <span className="block text-xs font-black uppercase tracking-[0.16em] opacity-80">
                Toda la escuela
              </span>

              <span className="mt-1 block text-xl font-black">
                {generalActiva
                  ? 'Salida general activa'
                  : 'Salida general'}
              </span>

              <span className="mt-1 block text-xs opacity-80">
                {generalActiva
                  ? 'Ya fue autorizada hoy'
                  : 'Autorizar salida para todos'}
              </span>
            </button>
          </div>
        </section>

        {generalMessage && (
          <div className="mb-5 rounded-2xl border border-emerald-200 bg-emerald-50 px-5 py-4 text-sm font-semibold text-emerald-700">
            {generalMessage}
          </div>
        )}

        {error && (
          <div className="mb-5 rounded-2xl border border-red-200 bg-red-50 px-5 py-4 text-sm font-semibold text-red-700">
            {error}
          </div>
        )}

        <nav
          role="tablist"
          aria-label="Secciones administrativas"
          className="mb-5 grid grid-cols-2 gap-2 rounded-2xl border border-[#eadfce] bg-white p-2 shadow-sm sm:grid-cols-3 lg:grid-cols-7"
        >
          <MenuButton
            active={seccionActiva === 'consulta'}
            onClick={() => setSeccionActiva('consulta')}
          >
            Consulta de alumnos
          </MenuButton>
          <MenuButton
            active={seccionActiva === 'registro'}
            onClick={() => setSeccionActiva('registro')}
          >
            Registro Alumnos/Grupos
          </MenuButton>
          <MenuButton
            active={seccionActiva === 'autorizaciones'}
            onClick={() => setSeccionActiva('autorizaciones')}
          >
            Autorizaciones
          </MenuButton>
          <MenuButton
            active={seccionActiva === 'suspensiones'}
            onClick={() => setSeccionActiva('suspensiones')}
          >
            Suspensiones
          </MenuButton>
          <MenuButton
            active={seccionActiva === 'monitoreo'}
            onClick={() => setSeccionActiva('monitoreo')}
          >
            Monitoreo
          </MenuButton>
          <MenuButton
            active={seccionActiva === 'usuarios'}
            onClick={() => setSeccionActiva('usuarios')}
          >
            Usuarios de Sistema
          </MenuButton>
          <a
            href="/documentacion/Manual_Operacion_CAE_Version_2_0.html"
            target="_blank"
            rel="noreferrer"
            role="tab"
            aria-selected="false"
            aria-label="Abrir Documentación CAE versión 2.0 en una pestaña nueva"
            className="flex min-h-11 items-center justify-center rounded-xl px-3 py-2.5 text-center text-sm font-extrabold text-cetis-wine transition hover:bg-cetis-cream focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-cetis-wine focus-visible:ring-offset-2 sm:px-4"
          >
            Documentación CAE v2.0
          </a>
        </nav>

        {seccionActiva === 'consulta' && (
          <section aria-label="Consulta de alumnos" className="space-y-5">
            <AdminStudents
              alumnos={alumnos}
              grupos={grupos}
              filtros={filtros}
              setFiltros={setFiltros}
              onSearch={buscar}
              loading={loading}
              onViewStudent={setAlumnoSeleccionado}
            />
            <GroupStatusModule grupos={grupos} />
          </section>
        )}

        {seccionActiva === 'registro' && (
          <section aria-label="Registro Alumnos/Grupos">
            <CatalogRegistration
              codigo={codigo}
              grupos={grupos}
              onSaved={refrescarDespuesDeAutorizacion}
            />
          </section>
        )}

        {seccionActiva === 'autorizaciones' && (
          <AuthorizationModule
            codigo={codigo}
            usuario={usuario}
            grupos={grupos}
            searchStudent={buscarAlumnoPorIniciales}
            createAuthorization={crearAutorizacion}
            generalActiva={generalActiva}
          />
        )}

        {seccionActiva === 'suspensiones' && (
          <SuspensionsModule codigo={codigo} grupos={grupos} />
        )}

        {seccionActiva === 'monitoreo' && (
          <MonitoringModule codigo={codigo} grupos={grupos} />
        )}

        {seccionActiva === 'usuarios' && (
          <SystemUsersModule codigo={codigo} usuarioActual={usuario} />
        )}
      </main>

      <GeneralExitModal
        open={generalModalOpen}
        onClose={() => setGeneralModalOpen(false)}
        onConfirm={crearSalidaGeneral}
        loading={generalLoading}
        usuario={usuario}
      />
    </>
  )
}

function MenuButton({ active, onClick, children }) {
  return (
    <button
      type="button"
      role="tab"
      aria-selected={active}
      onClick={onClick}
      className={`min-h-11 rounded-xl px-3 py-2.5 text-sm font-extrabold transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-cetis-wine focus-visible:ring-offset-2 sm:px-4 ${
        active
          ? 'bg-cetis-wine text-white shadow-sm'
          : 'bg-white text-cetis-wine hover:bg-cetis-cream'
      }`}
    >
      {children}
    </button>
  )
}

function AdminPlaceholderSection({ title, description }) {
  return (
    <section
      aria-label={title}
      className="app-card flex min-h-64 flex-col items-center justify-center px-6 py-12 text-center"
    >
      <span className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-cetis-cream text-2xl font-black text-cetis-wine" aria-hidden="true">
        +
      </span>
      <h2 className="text-xl font-black text-cetis-wine">{title}</h2>
      <p className="mt-2 max-w-md text-sm text-cetis-muted">{description}</p>
      <p className="mt-4 text-xs font-bold uppercase tracking-wide text-cetis-muted">Sección en preparación</p>
    </section>
  )
}
