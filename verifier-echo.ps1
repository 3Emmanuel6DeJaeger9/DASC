param(
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Configuration = "config/echo.properties"
)

$ErrorActionPreference = 'Stop'
if (-not $Jdk) {
    throw 'Indiquez le dossier du JDK 21 avec -Jdk ou JAVA_HOME.'
}

function Invoke-OutilJdk([string]$Nom, [string[]]$Arguments) {
    & (Join-Path $Jdk "bin/$Nom.exe") @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$Nom a termine avec le code $LASTEXITCODE."
    }
}

Push-Location -LiteralPath $PSScriptRoot
try {
    $sources = Get-ChildItem 'src/main/java/ServeurGeneriqueTCP/*.java' -File |
        Select-Object -ExpandProperty FullName
    $jar = 'target/ServeurGeneriqueTCP.jar'
    # Chaque preuve repart de dossiers vides, sans anciennes classes sur le classpath.
    $dossier = 'target/verification-' + [Guid]::NewGuid().ToString('N')
    $classes = "$dossier/tcp"
    $echo = "$dossier/echo"
    [void][IO.Directory]::CreateDirectory((Join-Path $PSScriptRoot $classes))

    # Limiter la compilation aux sources du package et au JDK.
    Invoke-OutilJdk 'javac' (@('--release', '21', '-encoding', 'UTF-8', '-cp', $classes, '-d', $classes) + $sources)
    Invoke-OutilJdk 'jar' @('--create', '--file', $jar, '-C', $classes, 'ServeurGeneriqueTCP')
    $modules = Invoke-OutilJdk 'jdeps' @('--print-module-deps', $jar)
    Write-Output $modules
    if ($modules -ne 'java.base') {
        throw 'Le serveur generique doit dependre uniquement de java.base.'
    }

    # La demonstration ignore target/classes et toutes les dependances Maven.
    Invoke-OutilJdk 'javac' @('--release', '21', '-encoding', 'UTF-8', '-cp', $jar, '-d', $echo,
        'src/test/java/echo/VerificationEcho.java')
    Invoke-OutilJdk 'java' @('-Dstdout.encoding=UTF-8', '-cp', "$jar;$echo", 'echo.VerificationEcho', $Configuration)
} finally {
    Pop-Location
}
