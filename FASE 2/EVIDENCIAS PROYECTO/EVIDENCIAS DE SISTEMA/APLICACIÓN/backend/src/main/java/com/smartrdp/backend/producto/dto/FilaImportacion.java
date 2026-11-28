package com.smartrdp.backend.producto.dto;

/**
 * Una fila de la importación masiva. Categoría y unidad van por id; los textos son lo que decía el Excel
 * y solo sirven para mostrarlo cuando el nombre no se pudo resolver. {@code esPerecible} nulo significa que la
 * celda era ilegible: la fila no se puede importar hasta que se elija Sí o No.
 */
public record FilaImportacion(
        Integer fila,
        String codigoPtv,
        String codigo,
        String nombre,
        Long categoriaId,
        Long unidadMedidaId,
        String categoriaTexto,
        String unidadTexto,
        Boolean esPerecible,
        Integer stockMinimo,
        Integer stockCritico,
        Integer costoUnitario
) {}
