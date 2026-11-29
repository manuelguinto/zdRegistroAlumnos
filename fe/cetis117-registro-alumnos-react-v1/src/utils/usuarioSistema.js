export function nombreVisibleUsuarioSistema(usuario) {
  const nombre = usuario?.nombreUsuario || usuario?.nombre || usuario?.idUsuario || 'Usuario de sistema'
  const titulo = usuario?.tituloPuesto?.trim().replace(/\.+$/, '')
  return titulo ? `${titulo}. ${nombre}` : nombre
}
