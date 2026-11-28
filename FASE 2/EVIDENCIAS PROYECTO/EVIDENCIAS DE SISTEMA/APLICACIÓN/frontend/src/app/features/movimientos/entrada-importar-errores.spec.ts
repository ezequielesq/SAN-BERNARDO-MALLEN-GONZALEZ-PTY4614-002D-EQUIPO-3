import { describe, expect, it } from 'vitest';
import { erroresDeLectura } from './entrada-importar-errores';

describe('erroresDeLectura', () => {
  it('no guarda la fecha que exige un producto perecible: el servidor la recalcula al cambiar el código', () => {
    const iniciales = {
      fechaVencimiento: 'El producto es perecible: indica su fecha de vencimiento.',
      codigo: 'El producto está inactivo.',
    };

    expect(erroresDeLectura(iniciales)).toEqual({ codigo: 'El producto está inactivo.' });
  });

  it('conserva una fecha ilegible: es un problema de la celda, no del producto', () => {
    const iniciales = {
      fechaVencimiento: 'Fecha inválida. Usa dd-mm-aaaa.',
      cantidad: 'Debe ser un número entero.',
    };

    expect(erroresDeLectura(iniciales)).toEqual(iniciales);
  });

  it('no modifica el objeto original', () => {
    const iniciales = {
      fechaVencimiento: 'El producto es perecible: indica su fecha de vencimiento.',
    };

    erroresDeLectura(iniciales);

    expect(Object.keys(iniciales)).toEqual(['fechaVencimiento']);
  });
});
