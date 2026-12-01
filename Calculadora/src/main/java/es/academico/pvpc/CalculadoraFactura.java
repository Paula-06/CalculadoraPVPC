package es.academico.pvpc;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

public final class CalculadoraFactura {
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final ZoneId ZONA_FACTURACION = ZoneId.of("Europe/Madrid");

    /** Calcula los conceptos diarios y los consolida con redondeo monetario a centimos. */
    public Factura calcular(
            PeriodoFacturacion periodo,
            Contrato contrato,
            List<ConfiguracionTarifaria> tarifas,
            FuentePrecios fuentePrecios,
            PerfilConsumo perfil,
            LocalDate hoy) throws IOException {
        if (!periodo.fechaFin().isBefore(hoy)) {
            throw new IllegalArgumentException("El periodo no ha terminado: " + periodo.fechaInicio()
                    + " - " + periodo.fechaFin() + ". Solo se facturan periodos ya terminados.");
        }

        BigDecimal energiaTotal = BigDecimal.ZERO;
        BigDecimal potenciaTotal = BigDecimal.ZERO;
        BigDecimal impuestoTotal = BigDecimal.ZERO;
        BigDecimal alquilerTotal = BigDecimal.ZERO;
        BigDecimal ivaTotal = BigDecimal.ZERO;
        BigDecimal consumoDiarioBase = periodo.kwhTotal().divide(BigDecimal.valueOf(periodo.dias()), MC);
        long dias = periodo.dias();

        for (long indiceDia = 0; indiceDia < dias; indiceDia++) {
            LocalDate dia = periodo.fechaInicio().plusDays(indiceDia);
            BigDecimal consumoDiario = indiceDia == dias - 1
                    ? periodo.kwhTotal().subtract(consumoDiarioBase.multiply(BigDecimal.valueOf(dias - 1), MC), MC)
                    : consumoDiarioBase;
            ConfiguracionTarifaria tarifa = ConfiguracionTarifaria.paraFecha(tarifas, dia);
            List<PrecioHorario> precios = fuentePrecios.preciosDe(dia);
            validarNumeroDeHoras(dia, precios);

            // Se normaliza sobre los intervalos reales para soportar dias de 23 o 25 horas.
            BigDecimal sumaPesos = precios.stream()
                    .map(p -> perfil.pesoHora(p.horaInicio()))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (sumaPesos.signum() <= 0) {
                throw new IllegalArgumentException("El perfil no asigna peso a las horas de " + dia);
            }

            BigDecimal energiaDiaria = BigDecimal.ZERO;
            for (PrecioHorario precio : precios) {
                BigDecimal peso = perfil.pesoHora(precio.horaInicio());
                BigDecimal kwhHora = consumoDiario.multiply(peso).divide(sumaPesos, MC);
                energiaDiaria = energiaDiaria.add(kwhHora.multiply(precio.eurosKwh(), MC));
            }

            BigDecimal divisorAnual = BigDecimal.valueOf(dia.lengthOfYear());
            BigDecimal precioPuntaDiario = tarifa.precioPotenciaPuntaEurKwAnio()
                    .add(tarifa.margenComercializacionEurKwAnio())
                    .divide(divisorAnual, MC);
            BigDecimal precioValleDiario = tarifa.precioPotenciaValleEurKwAnio()
                    .add(tarifa.margenComercializacionEurKwAnio())
                    .divide(divisorAnual, MC);
            BigDecimal potenciaDiaria = contrato.potenciaPuntaKw().multiply(precioPuntaDiario, MC)
                    .add(contrato.potenciaValleKw().multiply(precioValleDiario, MC));
            BigDecimal alquilerDiario = tarifa.alquilerContadorEurDia();
            BigDecimal impuestoDiario = potenciaDiaria.add(energiaDiaria, MC)
                    .multiply(tarifa.impuestoElectricidad(), MC);
            BigDecimal importeIvaDia = potenciaDiaria.add(energiaDiaria, MC)
                    .add(impuestoDiario, MC)
                    .add(alquilerDiario, MC)
                    .multiply(tarifa.iva(), MC);

            energiaTotal = energiaTotal.add(energiaDiaria, MC);
            potenciaTotal = potenciaTotal.add(potenciaDiaria, MC);
            impuestoTotal = impuestoTotal.add(impuestoDiario, MC);
            alquilerTotal = alquilerTotal.add(alquilerDiario, MC);
            ivaTotal = ivaTotal.add(importeIvaDia, MC);
        }

        BigDecimal potencia = moneda(potenciaTotal);
        BigDecimal energia = moneda(energiaTotal);
        BigDecimal impuesto = moneda(impuestoTotal);
        BigDecimal alquiler = moneda(alquilerTotal);
        BigDecimal iva = moneda(ivaTotal);
        BigDecimal total = potencia.add(energia).add(impuesto).add(alquiler).add(iva);
        return new Factura(perfil.nombre(), potencia, energia, impuesto, alquiler, iva, moneda(total));
    }

    private static void validarNumeroDeHoras(LocalDate dia, List<PrecioHorario> precios) {
        ZonedDateTime inicio = dia.atStartOfDay(ZONA_FACTURACION);
        ZonedDateTime fin = dia.plusDays(1).atStartOfDay(ZONA_FACTURACION);
        long horasEsperadas = (fin.toEpochSecond() - inicio.toEpochSecond()) / (60 * 60);
        if (precios.size() != horasEsperadas) {
            throw new IllegalArgumentException("ESIOS devolvio " + precios.size() + " precios para " + dia
                    + "; se esperaban " + horasEsperadas + " (dia sin precios completos).");
        }
        if (precios.stream().anyMatch(precio -> !precio.fecha().equals(dia))) {
            throw new IllegalArgumentException("La fuente devolvio precios de una fecha distinta a " + dia);
        }
        long[] porHora = new long[24];
        precios.forEach(precio -> porHora[precio.horaInicio()]++);
        for (int hora = 0; hora < porHora.length; hora++) {
            long esperado = horasEsperadas == 23 && hora == 2 ? 0
                    : horasEsperadas == 25 && hora == 2 ? 2 : 1;
            if (porHora[hora] != esperado) {
                throw new IllegalArgumentException("Los intervalos horarios de " + dia
                        + " estan incompletos o duplicados de forma inesperada.");
            }
        }
    }

    private static BigDecimal moneda(BigDecimal importe) {
        return importe.setScale(2, RoundingMode.HALF_UP);
    }
}
