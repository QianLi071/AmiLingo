# Local demo only. No password or verification code is stored in source control.
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..\..')).Path
$env:ACADEMIC_DEMO_ENABLED = 'true'
$env:ACADEMIC_DEMO_EMAIL = Read-Host 'Existing or local demo account email'
try {
    Push-Location $repoRoot
    & .\mvnw.cmd spring-boot:run '-Dspring-boot.run.profiles=dev'
} finally {
    Pop-Location
    Remove-Item Env:ACADEMIC_DEMO_EMAIL,Env:ACADEMIC_DEMO_ENABLED -ErrorAction SilentlyContinue
}
