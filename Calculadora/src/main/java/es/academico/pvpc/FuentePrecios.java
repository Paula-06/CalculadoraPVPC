package es.academico.pvpc;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

/** Proporciona los precios de cada intervalo de un dia de facturacion. */
public interface FuentePrecios {
    List<PrecioHorario> preciosDe(LocalDate fecha) throws IOException;
}
