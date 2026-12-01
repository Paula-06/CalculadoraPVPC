package es.academico.pvpc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class FuenteConsumoJsonUrl implements FuenteConsumo {
    private final URI url;
    private final HttpClient cliente;
    private final ObjectMapper mapper = new ObjectMapper();

    public FuenteConsumoJsonUrl(String url) {
        try {
            this.url = URI.create(url);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La URL de consumo no es valida: " + url, e);
        }
        this.cliente = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public List<PeriodoFacturacion> cargar() throws IOException {
        HttpRequest solicitud = HttpRequest.newBuilder(url)
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> respuesta;
        try {
            respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpio la descarga del consumo", e);
        } catch (IOException e) {
            throw new IOException("No se pudo acceder a la URL de consumo " + url + ": " + detalle(e), e);
        } catch (IllegalArgumentException e) {
            throw new IOException("No se pudo acceder a la URL de consumo: " + url, e);
        }
        if (respuesta.statusCode() < 200 || respuesta.statusCode() >= 300) {
            throw new IOException("La URL de consumo respondio HTTP " + respuesta.statusCode() + ": " + url);
        }

        try {
            JsonNode raiz = mapper.readTree(respuesta.body());
            if (raiz == null || !raiz.isArray()) {
                throw new IOException("El JSON de consumo debe ser una lista de periodos");
            }
            List<PeriodoFacturacion> periodos = new ArrayList<>();
            for (JsonNode fila : raiz) {
                periodos.add(new PeriodoFacturacion(
                        LocalDate.parse(textoObligatorio(fila, "fecha_inicio")),
                        LocalDate.parse(textoObligatorio(fila, "fecha_fin")),
                        decimalObligatorio(fila, "kwh_total")));
            }
            if (periodos.isEmpty()) {
                throw new IOException("El JSON de consumo no contiene periodos");
            }
            return List.copyOf(periodos);
        } catch (IOException e) {
            throw new IOException("JSON de consumo mal formado: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IOException("JSON de consumo mal formado: " + e.getMessage(), e);
        }
    }

    private static String textoObligatorio(JsonNode nodo, String campo) throws IOException {
        JsonNode valor = nodo == null ? null : nodo.get(campo);
        if (valor == null || !valor.isTextual() || valor.asText().isBlank()) {
            throw new IOException("Falta el campo de texto '" + campo + "'");
        }
        return valor.asText();
    }

    private static java.math.BigDecimal decimalObligatorio(JsonNode nodo, String campo) throws IOException {
        JsonNode valor = nodo == null ? null : nodo.get(campo);
        if (valor == null || !valor.isNumber()) {
            throw new IOException("Falta el campo numerico '" + campo + "'");
        }
        return valor.decimalValue();
    }

    private static String detalle(IOException error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
