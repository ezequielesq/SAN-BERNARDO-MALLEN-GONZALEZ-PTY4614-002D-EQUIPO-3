/** Mensaje con que el servidor exige la fecha de vencimiento cuando el producto de la fila es perecible. */
const PREFIJO_FECHA_EXIGIDA = 'El producto es perecible';

/**
 * Errores que la vista previa de entradas conserva como «de lectura»: los que el servidor no vuelve a calcular
 * al revalidar (una fecha ilegible, una cantidad fuera de rango) y siguen marcados hasta editar esa celda.
 * La fecha exigida por un producto perecible no es de la celda sino del producto: se queda fuera para que
 * desaparezca cuando el usuario corrige el código y el servidor ya no la pide.
 */
export function erroresDeLectura(errores: Record<string, string>): Record<string, string> {
  return Object.fromEntries(
    Object.entries(errores).filter(
      ([campo, mensaje]) =>
        !(campo === 'fechaVencimiento' && mensaje.startsWith(PREFIJO_FECHA_EXIGIDA)),
    ),
  );
}
