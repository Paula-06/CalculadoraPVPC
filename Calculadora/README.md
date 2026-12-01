# Calculadora de factura PVPC (2.0TD)

Aplicacion de consola Java 21 que calcula una estimacion academica de una factura
domestica con precios horarios publicados por ESIOS. No sustituye una factura de
la comercializadora: solo se conoce el consumo total del periodo y se estima su
distribucion intradiaria mediante perfiles.

## Plan de clases

- `FuenteConsumo` y `FuentePrecios` desacoplan el calculo de las fuentes de datos.
- `FuenteConsumoJsonUrl` descarga el JSON de periodos de consumo.
- `FuentePreciosEsios` descarga y cachea los archivos diarios de ESIOS.
- `PerfilConsumo` tiene implementaciones uniforme y tipica, ambas configurables.
- `Contrato`, `PeriodoFacturacion`, `PrecioHorario`, `ConfiguracionTarifaria` y
  `Factura` representan los datos del dominio.
- `CalculadoraFactura` reparte el consumo por dias/horas y calcula los conceptos.
- `Main` carga configuracion, calcula ambos perfiles y presenta las facturas.

## Supuestos y limites

- Se consideran fechas inclusivas. Solo se aceptan periodos cuyo ultimo dia sea
  anterior a hoy, en la zona `Europe/Madrid`.
- El archivo ESIOS responde correctamente sin token en
  `https://api.esios.ree.es/archives/70/download_json?locale=es&date=AAAA-MM-DD`.
  La respuesta observada contiene `PVPC`, con `Dia`, `Hora` y `PCB`; `PCB` se
  interpreta en EUR/MWh y se divide entre 1.000. El adaptador valida que el dia
  tenga 23, 24 o 25 intervalos. La hora repetida del cambio de otoño se conserva.
- El consumo se divide primero entre los dias y despues entre las horas que
  realmente existan ese dia. El perfil uniforme usa el mismo peso por intervalo;
  el perfil tipico aplica una curva horaria ilustrativa (mas consumo por la tarde
  y noche), no datos medidos de una vivienda. Sus 24 pesos se pueden modificar
  en el campo `pesosPerfilTipico` de `configuracion.json`.
- La curva horaria para un dia de 23 o 25 horas se renormaliza sobre los
  intervalos presentes; la hora duplicada de otoño recibe dos asignaciones.
- Los importes de potencia del ejemplo (27,704413 y 0,725423 EUR/kW/ano) son
  la suma indicada de peajes y cargos, no una confirmacion oficial de todos los
  conceptos aplicables en 2026. El articulo 17 de la Ley 24/2013 incluye los
  costes de comercializacion en el PVPC; por tanto, si estos valores solo son
  peajes y cargos, hay que incorporar el termino de comercializacion que
  corresponda. `margenComercializacionEurKwAnio` queda separado y a cero como
  supuesto de ejemplo: su importe y aplicacion concreta deben comprobarse para
  cada vigencia antes de usar el resultado como estimacion real.
- El alquiler de contador del ejemplo (0,02667 EUR/dia) tambien es orientativo.
- Los porcentajes se guardan como fraccion decimal: `0.0511269632` equivale a
  5,11269632 % y `0.21` a 21 %. A fecha de consulta, el articulo 99 de la Ley
  38/1992 indica el 5,11269632 %; el 0,5 citado en algunas fuentes es un minimo
  en EUR/MWh para usos industriales, no un tipo del 0,5 %. Para otros usos el
  minimo legal es 1 EUR/MWh. Esta calculadora sigue la formula simplificada
  solicitada y no aplica ese minimo. El articulo 90 de la Ley 37/1992 fija el
  tipo general del IVA en 21 %, salvo los tipos reducidos del articulo 91 y las
  medidas temporales que puedan estar vigentes. Comprueba el tipo aplicable a
  cada fecha y actualiza `configuracion.json`.
- Se aplica el impuesto especial a energia y potencia, y el IVA a esos conceptos,
  al impuesto especial y al alquiler, tal como se solicita. No se incluyen
  servicios adicionales, bonos, compensaciones ni ajustes de redondeo de una
  comercializadora.
- El calculo uniforme coincide con kWh totales por el precio medio ponderado de
  las horas a las que se reparte el consumo (dias con el mismo peso), no
  necesariamente con la media aritmetica simple de todas las horas si el periodo
  contiene dias de distinta duracion.

Fuentes oficiales para actualizar la configuracion:

- [Archivo diario PVPC de ESIOS](https://api.esios.ree.es/archives/70/download_json?locale=es&date=2026-08-01)
- [Ley 38/1992, articulo 99, Impuesto sobre la Electricidad (BOE)](https://www.boe.es/buscar/act.php?id=BOE-A-1992-28741#a99)
- [Ley 37/1992, articulos 90 y 91, tipos de IVA (BOE)](https://www.boe.es/buscar/act.php?id=BOE-A-1992-28740#a90)
- [Ley 24/2013, articulo 17, componentes del PVPC (BOE)](https://www.boe.es/buscar/act.php?id=BOE-A-2013-13645#a17)
- [Real Decreto 216/2014, metodologia del PVPC (BOE)](https://www.boe.es/buscar/act.php?id=BOE-A-2014-3376)
- [CNMC: peajes de transporte y distribucion](https://www.cnmc.es/ambitos-de-actuacion/energia/peajes-electricidad)

## Ejecutar

1. Copia `configuracion.example.json` como `configuracion.json`.
2. Cambia la URL del JSON de consumo y comprueba potencias, vigencias y precios.
   El JSON remoto debe tener este formato:

   ```json
   [
     { "fecha_inicio": "2026-08-01", "fecha_fin": "2026-08-31", "kwh_total": 280 }
   ]
   ```

3. Ejecuta `mvn test` y `mvn package`.
4. Ejecuta `java -jar target/calculadora-pvpc-1.0.0.jar configuracion.json`
   (o inicia `es.academico.pvpc.Main` desde el IDE).

En IntelliJ, importa o recarga el proyecto Maven desde `pom.xml` para resolver
Jackson y JUnit en el classpath del IDE.

La URL de consumo es obligatoria y configurable; un valor de ejemplo no apunta a
un consumo real.
