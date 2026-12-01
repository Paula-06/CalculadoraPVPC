package es.academico.pvpc;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public record ConfiguracionAplicacion(
        String urlConsumo,
        Contrato contrato,
        List<BigDecimal> pesosPerfilTipico,
        List<ConfiguracionTarifaria> tarifas) {

    public ConfiguracionAplicacion {
        Objects.requireNonNull(urlConsumo, "urlConsumo es obligatoria");
        Objects.requireNonNull(contrato, "contrato es obligatorio");
        Objects.requireNonNull(pesosPerfilTipico, "pesosPerfilTipico es obligatorio");
        Objects.requireNonNull(tarifas, "tarifas es obligatorio");
        if (urlConsumo.isBlank()) {
            throw new IllegalArgumentException("urlConsumo no puede estar vacia");
        }
        if (tarifas.isEmpty()) {
            throw new IllegalArgumentException("Debe configurarse al menos una vigencia tarifaria");
        }
        tarifas = tarifas.stream()
                .sorted(Comparator.comparing(ConfiguracionTarifaria::vigenciaDesde))
                .toList();
        for (int i = 1; i < tarifas.size(); i++) {
            LocalDate diaAnterior = tarifas.get(i - 1).vigenciaHasta();
            if (!tarifas.get(i).vigenciaDesde().isAfter(diaAnterior)) {
                throw new IllegalArgumentException("Las vigencias tarifarias no pueden solaparse");
            }
        }
        pesosPerfilTipico = List.copyOf(pesosPerfilTipico);
        if (pesosPerfilTipico.size() != 24
                || pesosPerfilTipico.stream().anyMatch(peso -> peso.signum() <= 0)) {
            throw new IllegalArgumentException("pesosPerfilTipico debe contener 24 pesos positivos");
        }
    }

    public static ConfiguracionAplicacion cargar(Path ruta) throws IOException {
        ObjectMapper mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        try {
            return mapper.readValue(ruta.toFile(), ConfiguracionAplicacion.class);
        } catch (IOException e) {
            throw new IOException("No se pudo leer la configuracion " + ruta + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IOException("Configuracion no valida en " + ruta + ": " + e.getMessage(), e);
        }
    }
}
