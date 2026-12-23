# Inspecciona las coordenadas Maven incluidas por AGP en el informe de la variante release.
# Ejecutar después de :composeApp:bundleRelease con PowerShell 7.
param([switch]$ResolvePublic)
$ErrorActionPreference = 'Stop'
$file = Join-Path $PSScriptRoot '../composeApp/build/intermediates/metadata_library_dependencies_report/release/collectReleaseDependencies/dependencies.pb'
$cache = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { Join-Path $HOME '.gradle' }
$repo = Join-Path $cache 'caches/modules-2/files-2.1'
$bytes = [IO.File]::ReadAllBytes($file)

function Read-GradleVarint([byte[]]$data, [ref]$offset) {
    $number = 0
    for ($shift = 0; $shift -lt 32; $shift += 7) {
        if ($offset.Value -ge $data.Length) { throw 'Informe truncado' }
        $byte = [int]$data[$offset.Value]
        $offset.Value++
        $number = $number -bor (($byte -band 127) -shl $shift)
        if ($byte -lt 128) { return $number }
    }
    throw 'Longitud de campo inesperada'
}

function Get-GradleFields([byte[]]$data) {
    $i = 0
    while ($i -lt $data.Length) {
        $key = Read-GradleVarint $data ([ref]$i)
        switch ($key -band 7) {
            0 { $null = Read-GradleVarint $data ([ref]$i) }
            1 { $i += 8 }
            2 {
                $size = Read-GradleVarint $data ([ref]$i)
                if ($size -lt 0 -or $i + $size -gt $data.Length) { throw 'Longitud inválida' }
                if ($size -gt 0) {
                    [pscustomobject]@{ Tag = $key -shr 3; Value = [byte[]]$data[$i..($i + $size - 1)] }
                }
                $i += $size
            }
            5 { $i += 4 }
            default { throw 'Versión de informe no reconocida' }
        }
    }
}

$records = foreach ($library in Get-GradleFields $bytes) {
    if ($library.Tag -ne 1) { continue }
    $coordinate = Get-GradleFields $library.Value | Where-Object Tag -eq 1 | Select-Object -First 1
    if (!$coordinate) { throw 'Falta la coordenada Maven' }
    $parts = @{}
    foreach ($part in Get-GradleFields $coordinate.Value) {
        $parts[$part.Tag] = [Text.Encoding]::UTF8.GetString($part.Value)
    }
    $group, $artifact, $version = $parts[1], $parts[2], $parts[5]
    foreach ($part in $group, $artifact, $version) {
        if (!$part -or $part -notmatch '^[a-zA-Z0-9_+.-]+$' -or $part -eq '..') { throw 'Coordenada Maven inválida' }
    }
    $base = if ($group.StartsWith('androidx.')) { 'https://dl.google.com/dl/android/maven2' }
        elseif ($group -match '^(org\.jetbrains(\.|$)|org\.slf4j$|org\.jspecify$|io\.ktor$|com\.squareup\.|com\.google\.guava$)') { 'https://repo.maven.apache.org/maven2' }
    $url = if ($base) { "$base/$($group.Replace('.', '/'))/$artifact/$version/$artifact-$version.pom" }
    [pscustomobject]@{
        Grupo = $group
        Componente = $artifact
        Version = $version
        POM = $url
    }
}
if (!$records) { throw 'No se encontraron componentes' }
$records | ForEach-Object -ThrottleLimit 5 -Parallel {
    $record = $_
    $directory = "$using:repo/$($record.Grupo)/$($record.Componente)/$($record.Version)"
    $pom = if (Test-Path -LiteralPath $directory) { Get-ChildItem -LiteralPath $directory -File -Recurse -Filter "*.pom" | Select-Object -First 1 }
    $xml = $null
    if ($pom) {
        $xml = [xml](Get-Content -Raw -LiteralPath $pom.FullName)
    } elseif ($using:ResolvePublic -and $record.POM) {
        try {
            $response = Invoke-WebRequest -Uri $record.POM -TimeoutSec 8 -MaximumRedirection 0 -ErrorAction Stop
            $xml = [xml]::new()
            $xml.XmlResolver = $null
            $xml.Load($response.RawContentStream)
        } catch { Write-Verbose "Sin metadatos para $($record.Componente)" }
    }
    $licenses = $xml.project.licenses.license | Where-Object { $_.name }
    # Las dos coordenadas siguientes no especifican la licencia en su POM directo.
    if (!$licenses -and $record.Grupo -eq 'org.slf4j' -and $record.Componente -eq 'slf4j-api' -and $record.Version -eq '2.0.18') {
        $licenses = [pscustomobject]@{ name='MIT'; url='https://www.slf4j.org/license.html' }
    }
    if (!$licenses -and $record.Grupo -eq 'com.google.guava' -and $record.Componente -eq 'listenablefuture' -and $record.Version -eq '1.0') {
        $licenses = [pscustomobject]@{ name='Apache-2.0'; url='https://repo.maven.apache.org/maven2/com/google/guava/guava-parent/26.0-android/guava-parent-26.0-android.pom' }
    }
    $record | Select-Object Grupo, Componente, Version,
        @{Name='LicenciaDeclarada'; Expression={ if ($licenses) { $licenses.name -join ' / ' } else { 'Revisar manualmente' } }},
        @{Name='EnlaceLicencia'; Expression={ $licenses.url -join ' / ' }}, POM
} | Sort-Object Grupo, Componente
