# Run the existing backend against one persistent local database shared by
# login (users) and the paper, patent, and research modules.
$ErrorActionPreference = 'Stop'
$repoRoot = (Get-Item $PSScriptRoot).FullName
while (-not (Test-Path -LiteralPath (Join-Path $repoRoot 'pom.xml'))) {
    $parent = Split-Path -Parent $repoRoot
    if ($parent -eq $repoRoot) { throw 'Cannot find the AmiLingo project root.' }
    $repoRoot = $parent
}
$databaseDirectory = Join-Path $repoRoot 'tmp\academic-local-db'
New-Item -ItemType Directory -Path $databaseDirectory -Force | Out-Null
$databasePath = (Join-Path $databaseDirectory 'amilingo').Replace('\', '/')
$jdbcUrl = "jdbc:h2:file:$databasePath;MODE=MySQL;NON_KEYWORDS=VALUE;DB_CLOSE_ON_EXIT=FALSE"

Push-Location $repoRoot
try {
    & (Join-Path $repoRoot 'mvnw.cmd') -q '-DskipTests' package
    if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
    $jar = Join-Path $repoRoot 'target\platform-0.0.1-SNAPSHOT.jar'
    if (-not (Test-Path -LiteralPath $jar)) { throw "Application JAR not found: $jar" }
    & java -jar $jar '--spring.profiles.active=dev' "--spring.datasource.url=$jdbcUrl" '--spring.datasource.driver-class-name=org.h2.Driver' '--spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect' '--spring.jpa.show-sql=false'
    if ($LASTEXITCODE -ne 0) { throw 'Backend exited with an error.' }
} finally {
    Pop-Location
}
