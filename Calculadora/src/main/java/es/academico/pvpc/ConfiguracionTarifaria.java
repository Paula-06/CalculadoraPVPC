package es.academico.pvpc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record ConfiguracionTarifaria(
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta,
        BigDecimal precioPotenciaPuntaEurKwAnio,
        BigDecimal precioPotenciaValleEurKwAnio,
        BigDecimal margenComercializacionEurKwAnio,
        BigDecimal alquilerContadorEurDia,
        BigDecimal impuestoElectricidad,
        BigDecimal iva) {

    public ConfiguracionTarifaria {
        Objects.requireNonNull(vigenciaDesde, "vigenciaDesde es obligatoria");
        Objects.requireNonNull(vigenciaHasta, "vigenciaHasta es obligatoria");
        Objects.requireNonNull(precioPotenciaPuntaEurKwAnio, "Falta el precio punta");
        Objects.requireNonNull(precioPotenciaValleEurKwAnio, "Falta el precio valle");
        Objects.requireNonNull(margenComercializacionEurKwAnio, "Falta el margen comercial");
        Objects.requireNonNull(alquilerContadorEurDia, "Falta el alquiler diario");
        Objects.requireNonNull(impuestoElectricidad, "Falta el impuesto electrico");
        Objects.requireNonNull(iva, "Falta el IVA");
        if (vigenciaHasta.isBefore(vigenciaDesde)) {
            throw new IllegalArgumentException("La vigencia tarifaria tiene fechas invertidas");
        }
        if (precioPotenciaPuntaEurKwAnio.signum() < 0
                || precioPotenciaValleEurKwAnio.signum() < 0
                || margenComercializacionEurKwAnio.signum() < 0
                || alquilerContadorEurDia.signum() < 0
                || impuestoElectricidad.signum() < 0
                || iva.signum() < 0) {
            throw new IllegalArgumentException("Los importes y tipos tarifarios no pueden ser negativos");
        }
    }

    public static ConfiguracionTarifaria paraFecha(List<ConfiguracionTarifaria> tarifas, LocalDate fecha) {
        List<ConfiguracionTarifaria> coincidentes = tarifas.stream()
                .filter(t -> !fecha.isBefore(t.vigenciaDesde()) && !fecha.isAfter(t.vigenciaHasta()))
                .toList();
        if (coincidentes.size() != 1) {
            throw new IllegalArgumentException(
                    "La configuracion tarifaria debe cubrir " + fecha + " exactamente una vez");
        }
        return coincidentes.getFirst();
    }
}
