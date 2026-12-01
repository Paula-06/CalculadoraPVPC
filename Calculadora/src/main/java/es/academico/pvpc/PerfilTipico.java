package es.academico.pvpc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class PerfilTipico implements PerfilConsumo {
    // Curva ilustrativa, configurable; se normaliza para cada dia y cambio horario.
    private static final List<BigDecimal> PESOS_PREDETERMINADOS = List.of(
            bd("1.5"), bd("1.2"), bd("1.0"), bd("1.0"), bd("1.2"), bd("2.0"),
            bd("3.0"), bd("3.5"), bd("3.5"), bd("3.0"), bd("3.0"), bd("3.0"),
            bd("3.0"), bd("3.0"), bd("3.0"), bd("3.5"), bd("4.0"), bd("5.0"),
            bd("6.0"), bd("7.0"), bd("7.0"), bd("6.0"), bd("5.0"), bd("3.6"));
    private final List<BigDecimal> pesos;

    public PerfilTipico(List<BigDecimal> pesos) {
        this.pesos = List.copyOf(Objects.requireNonNull(pesos));
        if (this.pesos.size() != 24 || this.pesos.stream().anyMatch(peso -> peso.signum() <= 0)) {
            throw new IllegalArgumentException("El perfil tipico requiere 24 pesos positivos");
        }
    }

    public PerfilTipico() {
        this(PESOS_PREDETERMINADOS);
    }

    @Override
    public String nombre() {
        return "Tipico (estimado)";
    }

    @Override
    public BigDecimal pesoHora(int hora) {
        if (hora < 0 || hora > 23) {
            throw new IllegalArgumentException("Hora fuera de rango: " + hora);
        }
        return pesos.get(hora);
    }

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }
}
