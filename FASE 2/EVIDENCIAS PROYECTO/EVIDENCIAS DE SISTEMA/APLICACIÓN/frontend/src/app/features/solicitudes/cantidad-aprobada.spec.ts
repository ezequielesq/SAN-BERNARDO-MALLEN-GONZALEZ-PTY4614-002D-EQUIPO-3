import { describe, expect, it } from 'vitest';
import { claveCantidad, leerCantidad, tieneCantidadInvalida } from './cantidad-aprobada';

describe('leerCantidad', () => {
  it('acepta enteros desde 0, incluso con espacios alrededor', () => {
    expect(leerCantidad('3')).toEqual({ valor: 3 });
    expect(leerCantidad(' 5 ')).toEqual({ valor: 5 });
    expect(leerCantidad('0')).toEqual({ valor: 0 });
    expect(leerCantidad('1000000')).toEqual({ valor: 1_000_000 });
  });

  it('rechaza una celda vacía en vez de convertirla en cero', () => {
    expect(leerCantidad('')).toHaveProperty('error');
    expect(leerCantidad('   ')).toHaveProperty('error');
  });

  it('rechaza decimales, negativos, texto y lo que supera el máximo del servidor', () => {
    for (const malo of ['2.5', '2,5', '-1', 'abc', '1e3', '1000001']) {
      expect(leerCantidad(malo), malo).toHaveProperty('error');
    }
  });
});

describe('tieneCantidadInvalida', () => {
  it('detecta errores solo de la solicitud indicada', () => {
    const errores = new Map([[claveCantidad(7, 31), 'Ingresa un número entero.']]);

    expect(tieneCantidadInvalida(errores, 7)).toBe(true);
    expect(tieneCantidadInvalida(errores, 70)).toBe(false);
    expect(tieneCantidadInvalida(new Map(), 7)).toBe(false);
  });
});
