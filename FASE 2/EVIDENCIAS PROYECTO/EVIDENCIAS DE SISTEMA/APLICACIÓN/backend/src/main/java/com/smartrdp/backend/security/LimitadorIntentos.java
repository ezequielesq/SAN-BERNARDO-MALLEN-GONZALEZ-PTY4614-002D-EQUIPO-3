package com.smartrdp.backend.security;

import com.smartrdp.backend.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Limita los intentos de autenticación por clave (en memoria).
 *
 * <p>El intento se reserva de forma atómica ANTES de comparar la contraseña: las peticiones concurrentes
 * no pueden adivinar más de {@code maxFallos} veces por ráfaga. Un éxito llama a {@link #liberar}. Los
 * intentos viejos (fuera de la ventana) se olvidan, y el mapa tiene un tope para que claves arbitrarias
 * enviadas por un atacante no agoten la memoria: superado el tope, las claves nuevas comparten un único
 * contador (más holgado) hasta que expiren las anteriores.
 */
public final class LimitadorIntentos<K> {

    private record Estado(int fallos, Instant ultimo, Instant bloqueadoHasta) {}

    private static final Logger LOG = LoggerFactory.getLogger(LimitadorIntentos.class);
    private static final int CAPACIDAD_POR_DEFECTO = 10_000;
    /** Cuántos intentos de claves nuevas se toleran en conjunto con el mapa lleno, en múltiplos de {@code maxFallos}. */
    private static final int FACTOR_DESBORDE = 10;

    private final int maxEntradas;
    private final int maxFallos;
    private final Duration bloqueo;
    private final Duration ventana;
    private final Map<K, Estado> estados = new ConcurrentHashMap<>();
    private final AtomicReference<Estado> desborde = new AtomicReference<>();

    public LimitadorIntentos(int maxFallos, Duration bloqueo, Duration ventana) {
        this(maxFallos, bloqueo, ventana, CAPACIDAD_POR_DEFECTO);
    }

    public LimitadorIntentos(int maxFallos, Duration bloqueo, Duration ventana, int maxEntradas) {
        this.maxEntradas = maxEntradas;
        this.maxFallos = maxFallos;
        this.bloqueo = bloqueo;
        this.ventana = ventana;
    }

    /** Cuenta un intento para la clave; lanza {@link BusinessException} si está bloqueada. */
    public void reservar(K clave) {
        Instant ahora = Instant.now();
        AtomicReference<Estado> rechazado = new AtomicReference<>();

        if (estados.size() >= maxEntradas) {
            purgar(ahora);
        }
        boolean hayCupo = estados.size() < maxEntradas;
        boolean sinCupo = false;

        if (hayCupo || estados.containsKey(clave)) {
            estados.compute(clave, (k, previo) -> contar(previo, ahora, maxFallos, rechazado));
        } else {
            sinCupo = true;
        }
        if (sinCupo) {
            // Mapa lleno: las claves nuevas comparten un único contador más holgado, de modo que probar claves
            // siempre distintas no evada el límite. Quien tenga credenciales válidas puede reintentar al expirar.
            desborde.updateAndGet(previo -> contar(previo, ahora, maxFallos * FACTOR_DESBORDE, rechazado));
        }

        Estado bloqueado = rechazado.get();
        if (bloqueado != null) {
            if (sinCupo) {
                LOG.warn("Límite de intentos: el mapa está lleno y el tope compartido de claves nuevas bloquea el login.");
            }
            long segundos = Duration.between(ahora, bloqueado.bloqueadoHasta()).toSeconds();
            long minutos = Math.max(1, (long) Math.ceil(segundos / 60.0));
            throw new BusinessException("Demasiados intentos. Intenta de nuevo en " + minutos
                    + (minutos == 1 ? " minuto." : " minutos."));
        }
    }

    /** Siguiente estado de un contador tras un intento; anota en {@code rechazado} si seguía bloqueado. */
    private Estado contar(Estado previo, Instant ahora, int tope, AtomicReference<Estado> rechazado) {
        if (previo != null && previo.bloqueadoHasta() != null) {
            if (ahora.isBefore(previo.bloqueadoHasta())) {
                rechazado.set(previo);
                return previo;
            }
            previo = null; // el bloqueo expiró: se reinicia el contador
        } else if (previo != null && ahora.isAfter(previo.ultimo().plus(ventana))) {
            previo = null; // los intentos viejos no cuentan
        }
        int fallos = (previo == null ? 0 : previo.fallos()) + 1;
        return new Estado(fallos, ahora, fallos >= tope ? ahora.plus(bloqueo) : null);
    }

    /** Autenticación correcta: se olvidan los intentos de la clave. */
    public void liberar(K clave) {
        estados.remove(clave);
    }

    private void purgar(Instant ahora) {
        estados.entrySet().removeIf(e -> {
            Estado s = e.getValue();
            return s.bloqueadoHasta() != null
                    ? ahora.isAfter(s.bloqueadoHasta())
                    : ahora.isAfter(s.ultimo().plus(ventana));
        });
    }
}
