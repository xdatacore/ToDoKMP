# Revisión de empaquetado antes de firmar. Ejecutar con PowerShell 7 y Android SDK 36.
param([Parameter(Mandatory)][string]$Package)

$ErrorActionPreference = 'Stop'
$path = (Resolve-Path -LiteralPath $Package).Path
if ($path -notmatch '\.(apk|aab)$') { throw 'Se espera un APK o un Android App Bundle.' }

if ($path.EndsWith('.apk')) {
    $tools = Join-Path $env:ANDROID_HOME 'build-tools/36.0.0'
    & "$tools/zipalign.exe" -c -P 16 4 $path
    if ($LASTEXITCODE -ne 0) { throw 'Alineación ZIP incompatible.' }
    & "$tools/aapt.exe" dump badging $path | Select-String '^package:|^sdkVersion:|^targetSdkVersion:|^uses-permission:|^native-code:'
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo leer el manifiesto.' }
}

# Android requiere alineación de 16 KB en cada segmento ELF de carga de las bibliotecas de 64 bits.
$zip = [IO.Compression.ZipFile]::OpenRead($path)
try {
    foreach ($entry in $zip.Entries) {
        if ($entry.FullName -notmatch '(^|/)lib/(arm64-v8a|x86_64)/.+\.so$') { continue }
        $source = $entry.Open()
        $copy = [IO.MemoryStream]::new()
        try {
            $source.CopyTo($copy)
            $bytes = $copy.ToArray()
            if ([BitConverter]::ToUInt32($bytes, 0) -ne 0x464c457f -or $bytes[4] -ne 2 -or $bytes[5] -ne 1) {
                throw "Formato ELF inesperado en $($entry.FullName)"
            }
            $offset = [BitConverter]::ToUInt64($bytes, 32)
            $stride = [BitConverter]::ToUInt16($bytes, 54)
            $count = [BitConverter]::ToUInt16($bytes, 56)
            $loads = 0
            for ($i = 0; $i -lt $count; $i++) {
                $segment = $offset + $stride * $i
                if ([BitConverter]::ToUInt32($bytes, $segment) -ne 1) { continue }
                $loads++
                $alignment = [BitConverter]::ToUInt64($bytes, $segment + 48)
                if ($alignment -lt 16384) { throw "Alineación insuficiente en $($entry.FullName)" }
            }
            if (!$loads) { throw "Faltan segmentos de carga en $($entry.FullName)" }
            Write-Output "$($entry.FullName) · $loads segmentos compatibles con 16 KB"
        } finally {
            $copy.Dispose()
            $source.Dispose()
        }
    }
} finally {
    $zip.Dispose()
}
