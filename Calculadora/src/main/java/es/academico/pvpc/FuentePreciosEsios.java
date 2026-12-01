package es.academico.pvpc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class FuentePreciosEsios implements FuentePrecios {
    private static final String URL_BASE =
            "https://api.esios.ree.es/archives/70/download_json?locale=es&date=";
    private static final DateTimeFormatter FECHA_ESIOS = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final ConcurrentMap<LocalDate, List<PrecioHorario>> cache = new ConcurrentHashMap<>();

    @Override
    public List<PrecioHorario> preciosDe(LocalDate fecha) throws IOException {
        List<PrecioHorario> cacheados = cache.get(fecha);
        if (cacheados != null) {
            return cacheados;
        }
        List<PrecioHorario> descargados = descargar(fecha);
        List<PrecioHorario> carrera = cache.putIfAbsent(fecha, descargados);
        return carrera == null ? descargados : carrera;
    }

    private List<PrecioHorario> descargar(LocalDate fecha) throws IOException {
        URI uri = URI.create(URL_BASE + fecha);
        HttpRequest solicitud = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> respuesta;
        try {
            respuesta = cliente.send(solicitud, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpio la descarga de precios ESIOS para " + fecha, e);
        } catch (IOException e) {
            throw new IOException("No se pudieron descargar precios ESIOS para " + fecha
                    + ": " + detalle(e), e);
        }
        if (respuesta.statusCode() < 200 || respuesta.statusCode() >= 300) {
            throw new IOException("No hay precios ESIOS disponibles para " + fecha
                    + " (HTTP " + respuesta.statusCode() + ")");
        }

        try {
            JsonNode filas = mapper.readTree(respuesta.body()).path("PVPC");
            if (!filas.isArray() || filas.isEmpty()) {
                throw new IOException("ESIOS no publico precios para " + fecha);
            }
            List<PrecioHorario> precios = new ArrayList<>();
            for (JsonNode fila : filas) {
                LocalDate dia = LocalDate.parse(campoTexto(fila, "Dia"), FECHA_ESIOS);
                if (!dia.equals(fecha)) {
                    continue;
                }
                String intervalo = campoTexto(fila, "Hora");
                int horaInicio = Integer.parseInt(intervalo.substring(0, 2));
                String precio = campoTexto(fila, "PCB").trim().replace(',', '.');
                precios.add(new PrecioHorario(dia, horaInicio, new BigDecimal(precio)));
            }
            if (precios.isEmpty()) {
                throw new IOException("ESIOS no devolvio precios horarios para " + fecha);
            }
            return List.copyOf(precios);
        } catch (IOException e) {
            throw new IOException("Respuesta ESIOS no valida para " + fecha + ": " + e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new IOException("Respuesta ESIOS mal formada para " + fecha + ": " + e.getMessage(), e);
        }
    }

    private static String campoTexto(JsonNode fila, String nombre) throws IOException {
        JsonNode campo = fila.get(nombre);
        if (campo == null || campo.isNull()) {
            throw new IOException("Falta el campo '" + nombre + "'");
        }
        return campo.asText();
    }

    private static String detalle(IOException error) {
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
