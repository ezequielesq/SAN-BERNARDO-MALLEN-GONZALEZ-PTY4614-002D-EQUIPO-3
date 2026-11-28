package com.smartrdp.backend.solicitud.dto;

import jakarta.validation.constraints.*;

import java.util.List;

/** Los máximos (200 líneas, 1.000.000 por producto) son los mismos con que la bandeja aprueba un pedido. */
public record SolicitudRequest(@NotEmpty @Size(max = 200) List<Item> items) {
    public record Item(@NotNull Long productoId, @NotNull @Min(1) @Max(1_000_000) Integer cantidad) {}
}
