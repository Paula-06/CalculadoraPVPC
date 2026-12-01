package es.academico.pvpc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record PeriodoFacturacion(LocalDate fechaInicio, LocalDate fechaFin, BigDecimal kwhTotal) {
    public PeriodoFacturacion {
        Objects.requireNonNull(fechaInicio, "fechaInicio es obligatoria");
        Objects.requireNonNull(fechaFin, "fechaFin es obligatoria");
        Objects.requireNonNull(kwhTotal, "kwhTotal es obligatorio");
        if (fechaFin.isBefore(fechaInicio)) {
            throw new IllegalArgumentException("fecha_fin no puede ser anterior a fecha_inicio");
        }
        if (kwhTotal.signum() < 0) {
            throw new IllegalArgumentException("kwh_total no puede ser negativo");
        }
    }

    public long dias() {
        return ChronoUnit.DAYS.between(fechaInicio, fechaFin) + 1;
    }
}
