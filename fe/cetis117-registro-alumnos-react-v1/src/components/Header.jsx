import { LogOutIcon } from './Icons'

export default function Header({
  subtitle = 'Consulta de asistencia por código de seguridad',
  userLabel,
  mobileWelcomeLabel,
  onLogout,
}) {
  return (
    <header className="border-b border-[#eadfce] bg-white/95 backdrop-blur">
      <div className="flex w-full items-center justify-between gap-4 px-4 py-3 sm:px-6 lg:px-8">
        <div className="flex min-w-0 items-center justify-start gap-3">
          <img
            src="/logo-cetis117.jpg"
            alt="Logo CETIS 117"
            className="h-14 w-14 shrink-0 rounded-2xl object-contain shadow-sm sm:h-16 sm:w-16"
          />

          <div className="min-w-0">
            <p className="text-base font-black leading-tight tracking-tight text-[#b7832d] sm:text-lg">
              CAE - Control de Asistencia Escolar
            </p>

            <div className="flex min-w-0 flex-wrap items-baseline gap-x-2">
              <p className="truncate text-sm text-cetis-muted sm:text-base">
                {subtitle}
              </p>
              <span className="shrink-0 text-xs font-bold text-cetis-wine sm:text-sm">
                v.1.2
              </span>
            </div>
            {mobileWelcomeLabel && (
              <p className="mt-1 text-xs font-bold text-cetis-wine md:hidden">
                Bienvenido, {mobileWelcomeLabel}
              </p>
            )}
          </div>
        </div>

        {onLogout && (
          <div className="flex shrink-0 items-center gap-2">
            {userLabel && (
              <span className="hidden rounded-full bg-cetis-cream px-3 py-2 text-xs font-bold text-cetis-wine md:inline-flex">
                {userLabel}
              </span>
            )}

            <button
              type="button"
              onClick={onLogout}
              className="btn-secondary gap-2 px-3 sm:px-4"
              title="Cerrar sesión"
            >
              <LogOutIcon />
              <span className="hidden sm:inline">Cerrar sesión</span>
            </button>
          </div>
        )}
      </div>
    </header>
  )
}
