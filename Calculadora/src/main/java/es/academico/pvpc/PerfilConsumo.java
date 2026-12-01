package es.academico.pvpc;

import java.math.BigDecimal;

/** Define el peso relativo de cada hora para repartir el consumo diario. */
public interface PerfilConsumo {
    String nombre();

    BigDecimal pesoHora(int hora);
}
