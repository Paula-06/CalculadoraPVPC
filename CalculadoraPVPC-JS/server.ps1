# Servidor local para la Calculadora PVPC (sin Node.js)
# - Sirve la web desde /public
# - Hace de proxy a ESIOS en /api/precios?date=YYYY-MM-DD para evitar CORS
#
# Uso:
#   powershell -ExecutionPolicy Bypass -File .\server.ps1
# Luego abre http://localhost:3000

$ErrorActionPreference = 'Stop'

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$publicDir = Join-Path $scriptDir 'public'
$configPath = Join-Path $scriptDir 'configuracion.json'

# Cargar configuración
$port = 3000
$esiosToken = ''
if (Test-Path $configPath) {
    try {
        $cfg = Get-Content -Raw -Path $configPath -Encoding UTF8 | ConvertFrom-Json
        if ($null -ne $cfg.puerto -and [int]$cfg.puerto -gt 0) { $port = [int]$cfg.puerto }
        if ($null -ne $cfg.esiosToken) { $esiosToken = [string]$cfg.esiosToken }
    } catch {
        Write-Warning "No se pudo leer configuracion.json: $($_.Exception.Message)"
    }
}

# Prioridad: variable de entorno ESIOS_TOKEN > configuracion.json
if (-not [string]::IsNullOrWhiteSpace($env:ESIOS_TOKEN)) {
    $esiosToken = $env:ESIOS_TOKEN.Trim()
}
if (-not [string]::IsNullOrWhiteSpace($env:PORT)) {
    $portParsed = 0
    if ([int]::TryParse($env:PORT, [ref]$portParsed) -and $portParsed -gt 0) { $port = $portParsed }
}

$prefix = "http://localhost:$port/"
$listener = [System.Net.HttpListener]::new()
$listener.Prefixes.Add($prefix)

try {
    $listener.Start()
} catch {
    Write-Host "No se pudo iniciar el servidor en $prefix" -ForegroundColor Red
    Write-Host $_.Exception.Message -ForegroundColor Red
    Write-Host ""
    Write-Host "Prueba a cambiar el puerto en configuracion.json o ejecutar la terminal como administrador." -ForegroundColor Yellow
    exit 1
}

Write-Host "Calculadora PVPC (ESIOS) disponible en http://localhost:$port" -ForegroundColor Green
Write-Host "Abre esa URL en el navegador. Pulsa Ctrl+C para detener." -ForegroundColor DarkGray
if ([string]::IsNullOrWhiteSpace($esiosToken)) {
    Write-Host "Token ESIOS: no configurado (se intentará sin token)." -ForegroundColor DarkGray
} else {
    Write-Host "Token ESIOS: configurado desde configuracion.json." -ForegroundColor DarkGray
}

function Get-ContentType([string]$path) {
    switch ([System.IO.Path]::GetExtension($path).ToLowerInvariant()) {
        '.html' { 'text/html; charset=utf-8' }
        '.js'   { 'text/javascript; charset=utf-8' }
        '.css'  { 'text/css; charset=utf-8' }
        '.json' { 'application/json; charset=utf-8' }
        '.csv'  { 'text/csv; charset=utf-8' }
        '.ico'  { 'image/x-icon' }
        '.png'  { 'image/png' }
        '.jpg'  { 'image/jpeg' }
        '.jpeg' { 'image/jpeg' }
        '.svg'  { 'image/svg+xml' }
        default { 'application/octet-stream' }
    }
}

function Send-Json($response, [int]$statusCode, $obj) {
    $json = $obj | ConvertTo-Json -Depth 20 -Compress
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($json)
    $response.StatusCode = $statusCode
    $response.ContentType = 'application/json; charset=utf-8'
    $response.Headers['Cache-Control'] = 'no-store'
    $response.OutputStream.Write($bytes, 0, $bytes.Length)
    $response.OutputStream.Close()
}

function Send-Text($response, [int]$statusCode, [string]$text, [string]$contentType = 'text/plain; charset=utf-8') {
    $bytes = [System.Text.Encoding]::UTF8.GetBytes($text)
    $response.StatusCode = $statusCode
    $response.ContentType = $contentType
    $response.OutputStream.Write($bytes, 0, $bytes.Length)
    $response.OutputStream.Close()
}

function Send-Bytes($response, [int]$statusCode, [byte[]]$bytes, [string]$contentType) {
    $response.StatusCode = $statusCode
    $response.ContentType = $contentType
    $response.OutputStream.Write($bytes, 0, $bytes.Length)
    $response.OutputStream.Close()
}

function Get-EsiosPrices([string]$date) {
    $esiosUrl = "https://api.esios.ree.es/archives/70/download_json?locale=es&date=$([uri]::EscapeDataString($date))"
    $headers = @{
        'Accept'     = 'application/json'
        'User-Agent' = 'CalculadoraPVPC-JS/1.0'
    }
    if (-not [string]::IsNullOrWhiteSpace($esiosToken)) {
        $headers['x-api-key'] = $esiosToken
        $headers['Authorization'] = "Token token=`"$esiosToken`""
    }

    try {
        # Use Invoke-WebRequest for better compatibility with PS 5.1
        $resp = Invoke-WebRequest -Uri $esiosUrl -Headers $headers -Method Get -UseBasicParsing -TimeoutSec 30
        $content = $resp.Content
        try {
            $jsonObj = $content | ConvertFrom-Json
        } catch {
            return @{ ok = $false; status = 502; error = 'ESIOS no devolvió JSON válido.'; detalle = $content.Substring(0, [Math]::Min(300, $content.Length)) }
        }
        if ($null -eq $jsonObj.PVPC) {
            return @{ ok = $false; status = 502; error = 'La respuesta de ESIOS no contiene el campo PVPC esperado.'; detalle = $jsonObj }
        }
        return @{ ok = $true; status = 200; data = $jsonObj }
    } catch [System.Net.WebException] {
        $webResp = $_.Exception.Response
        if ($null -ne $webResp) {
            try {
                $status = [int]$webResp.StatusCode
                $reader = New-Object System.IO.StreamReader($webResp.GetResponseStream())
                $body = $reader.ReadToEnd()
                $reader.Close()
                $detailObj = $null
                try { $detailObj = $body | ConvertFrom-Json } catch { $detailObj = $body.Substring(0, [Math]::Min(500, $body.Length)) }
                return @{ ok = $false; status = 502; error = "Error al consultar ESIOS (HTTP $status)."; detalle = $detailObj }
            } catch {
                return @{ ok = $false; status = 502; error = 'Error al consultar ESIOS.'; detalle = $_.Exception.Message }
            }
        }
        return @{ ok = $false; status = 502; error = 'No se pudo conectar con ESIOS. Comprueba tu conexión a internet.'; detalle = $_.Exception.Message }
    } catch {
        return @{ ok = $false; status = 502; error = 'No se pudo conectar con ESIOS. Comprueba tu conexión a internet.'; detalle = $_.Exception.Message }
    }
}

try {
    while ($listener.IsListening) {
        $context = $listener.GetContext()
        try {
            $request = $context.Request
            $response = $context.Response
            $localPath = $request.Url.LocalPath

            # API proxy
            if ($request.HttpMethod -eq 'GET' -and $localPath -eq '/api/precios') {
                $date = $request.QueryString['date']
                if ([string]::IsNullOrWhiteSpace($date) -or $date -notmatch '^\d{4}-\d{2}-\d{2}$') {
                    Send-Json $response 400 @{ error = 'Parámetro "date" inválido. Usa formato YYYY-MM-DD.' }
                    continue
                }
                $result = Get-EsiosPrices -date $date
                if ($result.ok) {
                    Send-Json $response 200 $result.data
                } else {
                    $status = 502
                    if ($result.status) { $status = [int]$result.status }
                    Send-Json $response $status @{ error = $result.error; detalle = $result.detalle }
                }
                continue
            }

            if ($request.HttpMethod -ne 'GET' -and $request.HttpMethod -ne 'HEAD') {
                Send-Json $response 405 @{ error = 'Método no permitido.' }
                continue
            }

            # Static files
            $relPath = $localPath.TrimStart('/')
            if ([string]::IsNullOrWhiteSpace($relPath)) { $relPath = 'index.html' }
            $relPath = $relPath -replace '/', '\'
            $candidate = Join-Path $publicDir $relPath
            $fullPath = [System.IO.Path]::GetFullPath($candidate)
            $publicFull = [System.IO.Path]::GetFullPath($publicDir)

            if (-not $fullPath.StartsWith($publicFull, [System.StringComparison]::OrdinalIgnoreCase)) {
                Send-Json $response 403 @{ error = 'Ruta no permitida.' }
                continue
            }

            if (-not (Test-Path -LiteralPath $fullPath -PathType Leaf)) {
                Send-Text $response 404 'No encontrado' 'text/plain; charset=utf-8'
                continue
            }

            $bytes = [System.IO.File]::ReadAllBytes($fullPath)
            $contentType = Get-ContentType $fullPath
            $response.StatusCode = 200
            $response.ContentType = $contentType
            if ($request.HttpMethod -ne 'HEAD') {
                $response.OutputStream.Write($bytes, 0, $bytes.Length)
            }
            $response.OutputStream.Close()
        } catch {
            try {
                if ($context.Response -and $context.Response.OutputStream.CanWrite) {
                    Send-Json $context.Response 500 @{ error = 'Error interno del servidor.'; detalle = $_.Exception.Message }
                }
            } catch { }
        }
    }
} finally {
    if ($listener.IsListening) { $listener.Stop() }
    $listener.Close()
}
