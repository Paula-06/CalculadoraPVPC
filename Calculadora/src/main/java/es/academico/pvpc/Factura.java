package es.academico.pvpc;

import java.math.BigDecimal;

public record Factura(
        String nombrePerfil,
        BigDecimal potencia,
        BigDecimal energia,
        BigDecimal impuestoElectricidad,
        BigDecimal alquilerContador,
        BigDecimal iva,
        BigDecimal total) {
}
