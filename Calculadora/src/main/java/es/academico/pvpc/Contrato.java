package es.academico.pvpc;

import java.math.BigDecimal;
import java.util.Objects;

public record Contrato(BigDecimal potenciaPuntaKw, BigDecimal potenciaValleKw) {
    public Contrato {
        Objects.requireNonNull(potenciaPuntaKw, "La potencia punta es obligatoria");
        Objects.requireNonNull(potenciaValleKw, "La potencia valle es obligatoria");
        if (potenciaPuntaKw.signum() < 0 || potenciaValleKw.signum() < 0) {
            throw new IllegalArgumentException("Las potencias contratadas no pueden ser negativas");
        }
    }
}
