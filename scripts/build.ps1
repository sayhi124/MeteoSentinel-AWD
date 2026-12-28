$ErrorActionPreference='Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try { & mvn -B verify; if($LASTEXITCODE -ne 0){throw 'Maven verification failed'} } finally { Pop-Location }
