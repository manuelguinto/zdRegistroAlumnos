import { useEffect, useState } from 'react'
import {
  actualizarUsuarioSistema,
  crearUsuarioSistema,
  eliminarUsuarioSistema,
  listarUsuariosSistema,
} from '../api'
import { nombreVisibleUsuarioSistema } from '../utils/usuarioSistema'

const formularioInicial = {
  idUsuario: '',
  nombre: '',
  rol: '',
  tituloPuesto: '',
  codigoSeguridad: '',
  activo: true,
}

export default function SystemUsersModule({ codigo, usuarioActual }) {
  const [usuarios, setUsuarios] = useState([])
  const [formulario, setFormulario] = useState(formularioInicial)
  const [idEditando, setIdEditando] = useState('')
  const [formularioAbierto, setFormularioAbierto] = useState(false)
  const [cargando, setCargando] = useState(true)
  const [guardando, setGuardando] = useState(false)
  const [error, setError] = useState('')
  const [mensaje, setMensaje] = useState('')

  useEffect(() => {
    cargarUsuarios()
  }, [codigo])

  async function cargarUsuarios() {
    setCargando(true)
    setError('')
    try {
      setUsuarios(await listarUsuariosSistema(codigo) || [])
    } catch (err) {
      setError(err.message || 'No se pudo consultar a los usuarios del sistema.')
    } finally {
      setCargando(false)
    }
  }

  function abrirNuevo() {
    setFormulario(formularioInicial)
    setIdEditando('')
    setFormularioAbierto(true)
    setError('')
    setMensaje('')
  }

  function abrirEdicion(usuario) {
    setFormulario({
      idUsuario: usuario.idUsuario,
      nombre: usuario.nombre || '',
      rol: usuario.rol || '',
      tituloPuesto: usuario.tituloPuesto || '',
      codigoSeguridad: '',
      activo: usuario.activo,
    })
    setIdEditando(usuario.idUsuario)
    setFormularioAbierto(true)
    setError('')
    setMensaje('')
  }

  function cambiarCampo(event) {
    const { name, value, type, checked } = event.target
    setFormulario(actual => ({
      ...actual,
      [name]: type === 'checkbox' ? checked : value,
    }))
  }

  async function guardar(event) {
    event.preventDefault()
    setGuardando(true)
    setError('')
    setMensaje('')
    try {
      const datos = {
        nombre: formulario.nombre.trim(),
        rol: formulario.rol.trim(),
        tituloPuesto: formulario.tituloPuesto.trim(),
        codigoSeguridad: formulario.codigoSeguridad.trim(),
      }
      if (idEditando) {
        datos.activo = formulario.activo
        await actualizarUsuarioSistema(idEditando, datos, codigo)
        setMensaje('Usuario actualizado correctamente.')
      } else {
        await crearUsuarioSistema({
          ...datos,
          idUsuario: formulario.idUsuario.trim(),
        }, codigo)
        setMensaje('Usuario registrado correctamente.')
      }
      setFormularioAbierto(false)
      setFormulario(formularioInicial)
      setIdEditando('')
      await cargarUsuarios()
    } catch (err) {
      setError(err.message || 'No se pudo guardar el usuario.')
    } finally {
      setGuardando(false)
    }
  }

  async function eliminar(usuario) {
    setError('')
    setMensaje('')
    try {
      await eliminarUsuarioSistema(usuario.idUsuario, codigo)
      setMensaje(`Se eliminó el usuario ${usuario.idUsuario}.`)
      await cargarUsuarios()
    } catch (err) {
      setError(err.message || 'No se pudo eliminar el usuario.')
    }
  }

  return (
    <section className="app-card overflow-hidden" aria-labelledby="usuarios-sistema-titulo">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-[#eadfce] p-5 sm:p-6">
        <div>
          <h2 id="usuarios-sistema-titulo" className="section-title">Usuarios de Sistema</h2>
          <p className="mt-1 text-sm text-cetis-muted">Consulta, registra y administra el acceso del personal.</p>
        </div>
        <button type="button" className="btn-primary" onClick={abrirNuevo}>
          Registrar usuario
        </button>
      </div>

      <div className="space-y-4 p-5 sm:p-6">
        {mensaje && <p role="status" className="rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-sm font-semibold text-emerald-800">{mensaje}</p>}
        {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm font-semibold text-red-700">{error}</p>}

        {formularioAbierto && (
          <form onSubmit={guardar} className="rounded-2xl border border-slate-200 bg-slate-50 p-4 sm:p-5">
            <div className="mb-4 flex items-center justify-between gap-3">
              <h3 className="font-bold text-cetis-wine">
                {idEditando ? `Editar usuario ${idEditando}` : 'Nuevo usuario de sistema'}
              </h3>
              <button type="button" className="btn-secondary" onClick={() => setFormularioAbierto(false)} disabled={guardando}>
                Cancelar
              </button>
            </div>

            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {!idEditando && <Campo label="ID de usuario" name="idUsuario" value={formulario.idUsuario} onChange={cambiarCampo} placeholder="Ej. IMR" required />}
              <Campo label="Nombre completo" name="nombre" value={formulario.nombre} onChange={cambiarCampo} required />
              <Campo label="Rol" name="rol" value={formulario.rol} onChange={cambiarCampo} placeholder="Ej. Administrativo" required />
              <Campo label="Título del puesto" name="tituloPuesto" value={formulario.tituloPuesto} onChange={cambiarCampo} placeholder="Ej. Lic" />
              <Campo
                label={idEditando ? 'Nuevo código de seguridad' : 'Código de seguridad'}
                name="codigoSeguridad"
                value={formulario.codigoSeguridad}
                onChange={cambiarCampo}
                placeholder={idEditando ? 'Vacío para conservar el actual' : ''}
                required={!idEditando}
                type="password"
                autoComplete="new-password"
              />
              {idEditando && (
                <label className="flex items-center gap-3 self-end rounded-xl border border-slate-200 bg-white px-4 py-3 text-sm font-semibold">
                  <input type="checkbox" name="activo" checked={formulario.activo} onChange={cambiarCampo} />
                  Usuario activo
                </label>
              )}
            </div>
            <p className="mt-3 text-xs text-cetis-muted">El código no aparece en la consulta. Al editar, déjalo vacío para conservarlo.</p>
            <button type="submit" className="btn-primary mt-4" disabled={guardando}>
              {guardando ? 'Guardando…' : idEditando ? 'Guardar cambios' : 'Registrar usuario'}
            </button>
          </form>
        )}

        {cargando ? (
          <p className="py-6 text-center text-sm text-cetis-muted">Cargando usuarios…</p>
        ) : usuarios.length === 0 ? (
          <p className="rounded-xl bg-cetis-cream p-4 text-sm text-cetis-muted">No hay usuarios de sistema registrados.</p>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200">
            <table className="w-full min-w-[720px] text-left text-sm">
              <thead className="bg-cetis-cream text-cetis-wine">
                <tr>
                  <th className="p-3">ID</th>
                  <th className="p-3">Nombre</th>
                  <th className="p-3">Rol</th>
                  <th className="p-3">Estado</th>
                  <th className="p-3">Acciones</th>
                </tr>
              </thead>
              <tbody>
                {usuarios.map(item => (
                  <tr key={item.idUsuario} className="border-t border-slate-200">
                    <td className="p-3 font-semibold">{item.idUsuario}</td>
                    <td className="p-3">{nombreVisibleUsuarioSistema(item)}</td>
                    <td className="p-3">{item.rol}</td>
                    <td className="p-3">
                      <span className={`rounded-full px-2.5 py-1 text-xs font-bold ${item.activo ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-700'}`}>
                        {item.activo ? 'Activo' : 'Inactivo'}
                      </span>
                    </td>
                    <td className="p-3">
                      <div className="flex flex-wrap gap-2">
                        <button type="button" className="btn-secondary px-3 py-2" onClick={() => abrirEdicion(item)}>
                          Editar
                        </button>
                        {item.activo && item.idUsuario !== usuarioActual?.idUsuario && (
                          <button type="button" className="btn-secondary px-3 py-2 text-red-700" onClick={() => eliminar(item)}>
                            Eliminar
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </section>
  )
}

function Campo({ label, name, value, onChange, required = false, ...props }) {
  return (
    <label className="block text-sm font-semibold text-cetis-text">
      {label}{required ? ' *' : ' (opcional)'}
      <input
        className="form-input mt-2 font-normal"
        name={name}
        value={value}
        onChange={onChange}
        required={required}
        {...props}
      />
    </label>
  )
}
