package es.academico.pvpc;

import java.math.BigDecimal;

public final class PerfilUniforme implements PerfilConsumo {
    @Override
    public String nombre() {
        return "Uniforme";
    }

    @Override
    public BigDecimal pesoHora(int hora) {
        return BigDecimal.ONE;
    }
}
