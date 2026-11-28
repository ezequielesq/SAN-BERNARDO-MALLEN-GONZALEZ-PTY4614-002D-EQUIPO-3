/** Máximo que acepta el servidor por producto al aprobar. */
const MAXIMO = 1_000_000;

export const MENSAJE_CANTIDAD = 'Ingresa un número entero entre 0 y 1.000.000.';

export type CantidadLeida = { valor: number } | { error: string };

/** Interpreta lo que escribió el bodeguero en la cantidad a entregar o aceptar. Vacío no es cero. */
export function leerCantidad(texto: string): CantidadLeida {
  const limpio = texto.trim();
  if (!/^\d+$/.test(limpio)) return { error: MENSAJE_CANTIDAD };
  const valor = Number(limpio);
  return valor <= MAXIMO ? { valor } : { error: MENSAJE_CANTIDAD };
}

/** Clave de una cantidad editada o con error: una por producto de cada solicitud. */
export function claveCantidad(solicitudId: number, productoId: number): string {
  return `${solicitudId}:${productoId}`;
}

/** ¿Alguna cantidad de esta solicitud quedó con un valor inválido? Entonces no se puede aprobar. */
export function tieneCantidadInvalida(errores: ReadonlyMap<string, string>, solicitudId: number): boolean {
  return [...errores.keys()].some((clave) => clave.startsWith(`${solicitudId}:`));
}
