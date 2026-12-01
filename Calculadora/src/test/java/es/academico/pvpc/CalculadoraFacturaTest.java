package es.academico.pvpc;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CalculadoraFacturaTest {
    private static final LocalDate HOY = LocalDate.of(2026, 12, 1);
    private static final Contrato SIN_POTENCIA = new Contrato(bd("0"), bd("0"));
    private static final ConfiguracionTarifaria SIN_CARGOS = new ConfiguracionTarifaria(
            LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
            bd("0"), bd("0"), bd("0"), bd("0"), bd("0"), bd("0"));

    @Test
    void perfilUniformeCoincideConKwhPorPrecioMedioDelPeriodo() throws Exception {
        LocalDate inicio = LocalDate.of(2026, 2, 1);
        FuentePrecios precios = fecha -> preciosDelDia(fecha, 24, false);
        PeriodoFacturacion periodo = new PeriodoFacturacion(inicio, inicio.plusDays(1), bd("48"));

        Factura factura = new CalculadoraFactura().calcular(periodo, SIN_POTENCIA,
                List.of(SIN_CARGOS), precios, new PerfilUniforme(), HOY);
        BigDecimal sumaPreciosEuroKwh = BigDecimal.ZERO;
        for (int dia = 0; dia < 2; dia++) {
            for (int hora = 0; hora < 24; hora++) {
                sumaPreciosEuroKwh = sumaPreciosEuroKwh.add(bd(String.valueOf(hora + 1))
                        .movePointLeft(3));
            }
        }
        assertEquals(sumaPreciosEuroKwh.setScale(2), factura.energia());
    }

    @Test
    void conservaLasHorasRealesEnDiasDeCambioHorario() throws Exception {
        CalculadoraFactura calculadora = new CalculadoraFactura();
        for (var caso : List.of(
                new DiaConHoras(LocalDate.of(2026, 3, 29), 23, false),
                new DiaConHoras(LocalDate.of(2026, 10, 25), 25, true))) {
            PeriodoFacturacion periodo = new PeriodoFacturacion(caso.fecha(), caso.fecha(), bd("2"));
            Factura factura = calculadora.calcular(periodo, SIN_POTENCIA, List.of(SIN_CARGOS),
                    fecha -> preciosDelDia(fecha, caso.horas(), caso.repetirHoraDos()),
                    new PerfilUniforme(), HOY);
            assertEquals(bd("2.00"), factura.energia());
        }
    }

    @Test
    void calculaPotenciaImpuestosAlquilerEImporteTotal() throws Exception {
        LocalDate dia = LocalDate.of(2026, 2, 1);
        ConfiguracionTarifaria tarifa = new ConfiguracionTarifaria(
                dia, dia, bd("365"), bd("365"), bd("0"), bd("1"), bd("0.1"), bd("0.21"));
        PeriodoFacturacion periodo = new PeriodoFacturacion(dia, dia, bd("24"));

        Factura factura = new CalculadoraFactura().calcular(periodo,
                new Contrato(bd("1"), bd("1")), List.of(tarifa),
                fecha -> preciosConstantes(fecha, bd("1000")), new PerfilUniforme(), HOY);

        assertEquals(bd("2.00"), factura.potencia());
        assertEquals(bd("24.00"), factura.energia());
        assertEquals(bd("2.60"), factura.impuestoElectricidad());
        assertEquals(bd("1.00"), factura.alquilerContador());
        assertEquals(bd("6.22"), factura.iva());
        assertEquals(bd("35.82"), factura.total());
    }

    @Test
    void cargaConfiguracionExternaConVigenciasFechasYPesos(@TempDir Path tempDir) throws Exception {
        String pesos = String.join(",", java.util.Collections.nCopies(24, "1"));
        String json = """
                {
                  "urlConsumo": "https://example.org/consumos.json",
                  "contrato": {"potenciaPuntaKw": 4.6, "potenciaValleKw": 4.6},
                  "pesosPerfilTipico": [%s],
                  "tarifas": [{
                    "vigenciaDesde": "2026-01-01",
                    "vigenciaHasta": "2026-12-31",
                    "precioPotenciaPuntaEurKwAnio": 27.7,
                    "precioPotenciaValleEurKwAnio": 0.73,
                    "margenComercializacionEurKwAnio": 0,
                    "alquilerContadorEurDia": 0.02667,
                    "impuestoElectricidad": 0.0511269632,
                    "iva": 0.21
                  }]
                }
                """.formatted(pesos);
        Path ruta = Files.writeString(tempDir.resolve("config.json"), json);

        ConfiguracionAplicacion configuracion = ConfiguracionAplicacion.cargar(ruta);

        assertEquals(24, configuracion.pesosPerfilTipico().size());
        assertEquals(LocalDate.of(2026, 1, 1), configuracion.tarifas().getFirst().vigenciaDesde());
    }

    @Test
    void exigeQueElPeriodoEsteTerminado() {
        PeriodoFacturacion periodo = new PeriodoFacturacion(HOY, HOY, bd("1"));
        assertThrows(IllegalArgumentException.class, () -> new CalculadoraFactura().calcular(
                periodo, SIN_POTENCIA, List.of(SIN_CARGOS), fecha -> List.of(),
                new PerfilUniforme(), HOY));
    }

    private static List<PrecioHorario> preciosDelDia(LocalDate fecha, int cantidad, boolean repetirHoraDos) {
        List<PrecioHorario> precios = new ArrayList<>();
        for (int hora = 0; hora < 24; hora++) {
            if (cantidad == 23 && hora == 2) {
                continue;
            }
            BigDecimal precio = cantidad == 24 ? bd(String.valueOf(hora + 1)) : bd("1000");
            precios.add(new PrecioHorario(fecha, hora, precio));
            if (repetirHoraDos && hora == 2) {
                precios.add(new PrecioHorario(fecha, hora, precio));
            }
        }
        return precios;
    }

    private static List<PrecioHorario> preciosConstantes(LocalDate fecha, BigDecimal precio) {
        List<PrecioHorario> precios = new ArrayList<>();
        for (int hora = 0; hora < 24; hora++) {
            precios.add(new PrecioHorario(fecha, hora, precio));
        }
        return precios;
    }

    private static BigDecimal bd(String valor) {
        return new BigDecimal(valor);
    }

    private record DiaConHoras(LocalDate fecha, int horas, boolean repetirHoraDos) {
    }
}
