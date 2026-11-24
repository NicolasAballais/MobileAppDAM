$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Atlas-Local.ps1')

$secretoAtlas = Read-Host 'URI privada de MongoDB Atlas para mobileappdam_009d' -AsSecureString
try {
    Guardar-CredencialAtlas $secretoAtlas (Obtener-DirectorioMobileAppDAM)
    Write-Host 'Credencial guardada con DPAPI para este usuario de Windows.'
} finally {
    $secretoAtlas.Dispose()
}
