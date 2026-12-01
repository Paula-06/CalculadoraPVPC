package es.academico.pvpc;

import java.io.IOException;
import java.util.List;

/** Abstraccion para poder sustituir la entrada JSON por CSV, Excel o una base de datos. */
public interface FuenteConsumo {
    List<PeriodoFacturacion> cargar() throws IOException;
}
