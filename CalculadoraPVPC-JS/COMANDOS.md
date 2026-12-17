# Comandos para abrir la calculadora web (PVPC)

## 1) Abrir la carpeta del proyecto

En PowerShell:

```powershell
cd "D:\Users\Alumno Mañana\Documents\Sostenibilidad Aplicada al Entorno Productivo\CalculadoraPVPC-JS"
```

## 2) (Opcional) Poner el token de ESIOS en esta terminal

Si no quieres guardarlo en `configuracion.json`, puedes ponerlo solo para esta sesión:

```powershell
$env:ESIOS_TOKEN="PEGA_AQUI_TU_TOKEN"
```

> Nota: el token también se puede configurar en `configuracion.json` (`esiosToken`).

## 3) Iniciar el servidor local (sin Node)

```powershell
powershell -ExecutionPolicy Bypass -File .\server.ps1
```

Si todo va bien, verás algo como:

- `Calculadora PVPC (ESIOS) disponible en http://localhost:3000`

Deja esa ventana abierta mientras uses la web.

## 4) Abrir la página web

Abre el navegador y entra en:

```text
http://localhost:3000
```

(Opcional, abrir desde PowerShell):

```powershell
Start-Process "http://localhost:3000"
```

## 5) Usar la calculadora

1. Pulsa **Archivo CSV** y selecciona tu CSV (o pégalo en el cuadro).
2. Pulsa **Calcular con ESIOS**.
3. Revisa el resumen y el detalle.

## 6) Cerrar el servidor

En la ventana donde está corriendo `server.ps1`:

- Pulsa `Ctrl + C`
- Si pide confirmación, pulsa `S` (o `Y`) y `Enter`

Si `Ctrl+C` no funciona, cierra la ventana de PowerShell o ejecuta en otra terminal:

```powershell
Get-NetTCPConnection -LocalPort 3000 -State Listen | ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
```

## Alternativa (si tuvieras Node.js instalado)

```powershell
cd "D:\Users\Alumno Mañana\Documents\Sostenibilidad Aplicada al Entorno Productivo\CalculadoraPVPC-JS"
node server.js
```
