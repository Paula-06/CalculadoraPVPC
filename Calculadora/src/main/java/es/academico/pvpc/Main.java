package es.academico.pvpc;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Locale;

public final class Main {
    private static final ZoneId ZONA_ESPANA = ZoneId.of("Europe/Madrid");

    private Main() {
    }

    public static void main(String[] args) {
        Path rutaConfiguracion = Path.of(args.length == 0 ? "configuracion.json" : args[0]);
        try {
            ejecutar(rutaConfiguracion);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void ejecutar(Path rutaConfiguracion) throws IOException {
        ConfiguracionAplicacion configuracion = ConfiguracionAplicacion.cargar(rutaConfiguracion);
        FuenteConsumo fuenteConsumo = new FuenteConsumoJsonUrl(configuracion.urlConsumo());
        FuentePrecios fuentePrecios = new FuentePreciosEsios();
        CalculadoraFactura calculadora = new CalculadoraFactura();
        PerfilConsumo uniforme = new PerfilUniforme();
        PerfilConsumo tipico = new PerfilTipico(configuracion.pesosPerfilTipico());
        LocalDate hoy = LocalDate.now(ZONA_ESPANA);

        for (PeriodoFacturacion periodo : fuenteConsumo.cargar()) {
            if (!periodo.fechaFin().isBefore(hoy)) {
                throw new IllegalArgumentException("El periodo " + periodo.fechaInicio() + " - "
                        + periodo.fechaFin() + " no ha terminado. Solo se facturan periodos ya terminados.");
            }

            Factura facturaUniforme = calculadora.calcular(periodo, configuracion.contrato(),
                    configuracion.tarifas(), fuentePrecios, uniforme, hoy);
            Factura facturaTipica = calculadora.calcular(periodo, configuracion.contrato(),
                    configuracion.tarifas(), fuentePrecios, tipico, hoy);

            System.out.printf("%nPeriodo: %s a %s (%d dias, %s kWh)%n",
                    periodo.fechaInicio(), periodo.fechaFin(), periodo.dias(), periodo.kwhTotal());
            imprimirFactura(facturaUniforme);
            imprimirFactura(facturaTipica);
            BigDecimal diferencia = facturaTipica.total().subtract(facturaUniforme.total());
            System.out.println("Diferencia (tipico - uniforme): " + euros(diferencia));
        }
    }

    private static void imprimirFactura(Factura factura) {
        System.out.println("\nPerfil: " + factura.nombrePerfil());
        System.out.println("  Potencia:                 " + euros(factura.potencia()));
        System.out.println("  Energia:                  " + euros(factura.energia()));
        System.out.println("  Impuesto electricidad:    " + euros(factura.impuestoElectricidad()));
        System.out.println("  Alquiler contador:        " + euros(factura.alquilerContador()));
        System.out.println("  IVA:                      " + euros(factura.iva()));
        System.out.println("  TOTAL:                    " + euros(factura.total()));
    }

    private static String euros(BigDecimal importe) {
        return String.format(Locale.forLanguageTag("es-ES"), "%,.2f EUR", importe);
    }
}
