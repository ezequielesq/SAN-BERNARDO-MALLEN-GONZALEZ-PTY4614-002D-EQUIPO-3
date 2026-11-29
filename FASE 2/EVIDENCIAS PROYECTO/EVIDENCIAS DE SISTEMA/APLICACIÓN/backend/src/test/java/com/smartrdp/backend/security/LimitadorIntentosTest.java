package com.smartrdp.backend.security;

import com.smartrdp.backend.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LimitadorIntentosTest {

    private static final int MAX_FALLOS = 3;

    private LimitadorIntentos<String> limitadorConCapacidad(int capacidad) {
        return new LimitadorIntentos<>(MAX_FALLOS, Duration.ofMinutes(5), Duration.ofMinutes(15), capacidad);
    }

    @Test
    @DisplayName("Bloquea una clave después de los fallos permitidos y no afecta a las demás")
    void bloqueaUnaClaveSinAfectarAOtras() {
        var limitador = limitadorConCapacidad(100);
        for (int i = 0; i < MAX_FALLOS; i++) limitador.reservar("ana");

        assertThatThrownBy(() -> limitador.reservar("ana")).isInstanceOf(BusinessException.class);
        assertThatCode(() -> limitador.reservar("luis")).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Con el mapa lleno, las claves nuevas siguen limitadas en conjunto en vez de pasar sin contarse")
    void conElMapaLlenoLasClavesNuevasSiguenLimitadas() {
        var limitador = limitadorConCapacidad(2);
        limitador.reservar("a");
        limitador.reservar("b");

        // Un atacante que prueba claves siempre nuevas no puede intentar sin tope.
        int permitidos = 0;
        try {
            for (int i = 0; i < 1_000; i++) {
                limitador.reservar("nueva-" + i);
                permitidos++;
            }
        } catch (BusinessException esperado) {
            // el tope compartido entró en acción
        }

        assertThat(permitidos).isLessThan(1_000);
        // Las claves que ya estaban registradas conservan su propio límite.
        assertThatCode(() -> limitador.reservar("a")).doesNotThrowAnyException();
    }
}
