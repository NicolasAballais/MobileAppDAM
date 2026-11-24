# Funciones locales compartidas por la configuración y el arranque.
function Obtener-DirectorioMobileAppDAM {
    Join-Path ([Environment]::GetFolderPath('LocalApplicationData')) 'MobileAppDAM'
}

function Usar-UriSegura([Security.SecureString] $Secreto, [scriptblock] $Accion) {
    $puntero = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Secreto)
    try {
        & $Accion ([Runtime.InteropServices.Marshal]::PtrToStringBSTR($puntero))
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($puntero)
    }
}

function Guardar-CredencialAtlas([Security.SecureString] $Secreto, [string] $Directorio) {
    Usar-UriSegura $Secreto {
        param($uri)
        $formato = [regex]::Match($uri, '\Amongodb(?:\+srv)?://[^/?#\s]+(?<base>/[^?#\s]*)?(?:\?[^#\s]*)?\z')
        if (-not $formato.Success -or $formato.Groups['base'].Value -cnotin @('', '/', '/mobileappdam_009d')) {
            throw 'Ingresa una URI de MongoDB sin otra base de datos. La base del caso es mobileappdam_009d.'
        }
    }
    $null = [IO.Directory]::CreateDirectory($Directorio)
    $destino = Join-Path $Directorio 'atlas.dpapi'
    $tmp = Join-Path $Directorio ("atlas-{0}.tmp" -f [guid]::NewGuid())
    try {
        [IO.File]::WriteAllText($tmp, (ConvertFrom-SecureString -SecureString $Secreto))
        if ([IO.File]::Exists($destino)) {
            [IO.File]::Replace($tmp, $destino, [NullString]::Value)
        } else {
            [IO.File]::Move($tmp, $destino)
        }
    } finally {
        if ([IO.File]::Exists($tmp)) { [IO.File]::Delete($tmp) }
    }
}

function Leer-CredencialAtlas([string] $Directorio) {
    $ruta = Join-Path $Directorio 'atlas.dpapi'
    if (-not [IO.File]::Exists($ruta)) {
        throw 'Falta la credencial de Atlas. Desde la raíz ejecuta: powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Configurar-Atlas.ps1'
    }
    try {
        ConvertTo-SecureString -String ([IO.File]::ReadAllText($ruta)) -ErrorAction Stop
    } catch {
        throw 'No se pudo descifrar la credencial con este usuario de Windows. Ejecuta scripts\Configurar-Atlas.ps1 nuevamente.'
    }
}
