# Calculadora PVPC por horas (HTML/JS + servidor local)

Aplicación web local para calcular el coste de energía PVPC a partir de un CSV con consumos reales por hora.

## Qué hace

- Lee un CSV con consumo por **día y hora** (el formato es flexible).
- Consulta automáticamente los precios horarios PVPC en ESIOS para cada fecha encontrada en el CSV.
- Calcula:
  - coste PVPC por hora (`consumo_kWh * precio_€/kWh`)
  - total por día
  - total del periodo (suma de las horas incluidas en el CSV)
- Solo calcula **coste de energía PVPC** (no incluye potencia, impuesto eléctrico, alquiler de contador, IVA, etc.).

## Importante sobre el CSV

- **No hace falta que empiece el día 1** ni a las `00:00`.
- Puede empezar cualquier día (por ejemplo, el día 10) y a cualquier hora.
- La app calcula únicamente las filas/horas que estén en el CSV.
- Si falta una hora, no se inventa: simplemente no se incluye en el cálculo.

### Formato exacto (ejemplo del profesor)

```csv
fecha_hora,consumo_kwh
2026-01-01T00:00:00+01:00,0.21
2026-01-01T01:00:00+01:00,0.16
2026-01-01T02:00:00+01:00,0.15
```

También admite variantes comunes:
- separador `;`, `,` o tabulador
- decimal con coma o punto
- fecha `YYYY-MM-DD` o `DD/MM/YYYY`
- hora `0-23`, `00:00` o rangos tipo `00-01`
- fecha y hora en una sola columna (`fecha_hora` / `datetime`), incluyendo ISO con zona horaria (`+01:00`)

## Configuración (token ESIOS)

El token se configura en el archivo del proyecto:

`CalculadoraPVPC-JS/configuracion.json`

```json
{
  "esiosToken": "PEGA_AQUI_TU_TOKEN",
  "puerto": 3000
}
```

- Si el endpoint funciona sin token, puedes dejarlo vacío.
- Si ESIOS pide token, el servidor local lo enviará en la petición.

## Cómo ejecutar

### Opción A (sin Node, con PowerShell) — recomendada en tu caso

1. Abre una terminal en esta carpeta (`CalculadoraPVPC-JS`).
2. Ejecuta:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\server.ps1
   ```

3. Abre en el navegador: `http://localhost:3000`
4. Carga/pega el CSV y pulsa **Calcular con ESIOS**.

### Opción B (con Node.js)

1. Ejecuta:
   ```bash
   node server.js
   ```
2. Abre `http://localhost:3000`

## Por qué hay un servidor local

La interfaz es HTML/JS en navegador, pero el navegador puede bloquear la petición directa a ESIOS por CORS.
El servidor local (`server.ps1` o `server.js`) hace de proxy en `/api/precios?date=YYYY-MM-DD`, añade el token si está configurado y devuelve el JSON de ESIOS a la página.

## Prueba rápida de CORS (opcional)

Si quieres comprobar si el navegador te deja llamar a ESIOS directamente (sin servidor local), abre:
`CalculadoraPVPC-JS/prueba-cors-esios.html`

## Nota sobre cambios de hora

En días de 23/25 horas, ESIOS puede devolver un número distinto de intervalos.
Si el CSV contiene una hora repetida de forma ambigua (caso especial de cambio de hora), la app avisará y usará la media de los precios disponibles para esa hora.
