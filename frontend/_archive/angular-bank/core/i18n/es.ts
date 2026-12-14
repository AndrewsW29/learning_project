/** Spanish UI strings (default). Add other locales as sibling files with the same keys. */
export const ES = {
  nav: { home: 'Inicio', clients: 'Clientes', accounts: 'Cuentas', movements: 'Movimientos', report: 'Reporte' },
  common: {
    retry: 'Reintentar', cancel: 'Cancelar', delete: 'Eliminar', save: 'Guardar', edit: 'Editar',
    search: 'Buscar', loading: 'Cargando…', saved: 'Guardado correctamente.', active: 'Activo', inactive: 'Inactivo',
    back: 'Volver',
  },
  state: {
    emptyTitle: 'Sin resultados',
    errorTitle: 'Algo salió mal',
    offlineTitle: 'Sin conexión',
    offlineMessage: 'Revisa tu conexión a internet e inténtalo de nuevo.',
    unavailableTitle: 'Servicio no disponible',
    unavailableMessage: 'El servicio no responde por ahora. Inténtalo de nuevo en unos minutos.',
  },
  home: { title: 'Inicio', subtitle: 'Gestiona clientes, cuentas y movimientos.' },
  clients: {
    title: 'Clientes', new: 'Nuevo cliente', edit: 'Editar cliente', search: 'Buscar por identificación',
    deleteTitle: 'Eliminar cliente', deleteMessage: (name: string) => `¿Eliminar a ${name}? Esta acción no se puede deshacer.`,
  },
  accounts: {
    title: 'Cuentas', new: 'Nueva cuenta', edit: 'Editar cuenta', details: 'Detalle de cuenta', balance: 'Saldo',
    recent: 'Movimientos recientes',
    deleteTitle: 'Eliminar cuenta', deleteMessage: (n: string) => `¿Eliminar la cuenta ${n}? Esta acción no se puede deshacer.`,
  },
  movements: {
    title: 'Movimientos', new: 'Nuevo movimiento', edit: 'Editar movimiento',
    deleteTitle: 'Eliminar movimiento',
    deleteMessage: (n: string) => `¿Eliminar el movimiento hacia ${n}? Esta acción no se puede deshacer.`,
  },
  report: {
    title: 'Reporte', from: 'Desde', to: 'Hasta', run: 'Generar reporte',
    empty: 'No hay movimientos en el rango seleccionado.', invertedRange: 'La fecha inicial no puede ser posterior a la final.',
  },
  fields: {
    name: 'Nombre', gender: 'Género', age: 'Edad', nationalId: 'Identificación', address: 'Dirección',
    telephone: 'Teléfono', password: 'Contraseña', active: 'Activo',
    accountNumber: 'Número de cuenta', accountType: 'Tipo de cuenta', initialBalance: 'Saldo inicial',
    clientId: 'Identificación del cliente', movementType: 'Tipo de movimiento',
    receiverAccount: 'Cuenta receptora', receiverType: 'Tipo de cuenta receptora', amount: 'Valor', date: 'Fecha',
    sourceAccount: 'Cuenta de origen',
  },
} as const;
