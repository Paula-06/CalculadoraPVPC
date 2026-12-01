package es.academico.pvpc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record PrecioHorario(LocalDate fecha, int horaInicio, BigDecimal eurosMwh) {
    public PrecioHorario {
        Objects.requireNonNull(fecha, "La fecha del precio es obligatoria");
        Objects.requireNonNull(eurosMwh, "El precio es obligatorio");
        if (horaInicio < 0 || horaInicio > 23) {
            throw new IllegalArgumentException("La hora de inicio debe estar entre 0 y 23");
        }
    }

    public BigDecimal eurosKwh() {
        return eurosMwh.movePointLeft(3);
    }
}
