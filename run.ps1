$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if (!(Test-Path sqlite-jdbc.jar)) {
        Invoke-WebRequest https://repo.maven.apache.org/maven2/org/xerial/sqlite-jdbc/3.50.3.0/sqlite-jdbc-3.50.3.0.jar -OutFile sqlite-jdbc.jar
    }
    if ((Get-FileHash sqlite-jdbc.jar).Hash -ne 'A3F53A2AA15AE9425A9E793BBE9C8E5288FEBEB4B65EF5C1A4E80D4C2045CF08') {
        throw 'Unexpected SQLite JDBC driver checksum'
    }
    $jdk = Get-ChildItem "$env:ProgramFiles\Java\latest\jdk-*" -Directory -ErrorAction SilentlyContinue | Select-Object -First 1
    $bin = if ($jdk) { "$($jdk.FullName)\bin\" } else { '' }
    $src = "server/src/main/java/scheduler"
    & "${bin}javac.exe" -d target/classes "$src/Scheduler.java" "$src/model/*.java" "$src/db/*.java" "$src/service/*.java" "$src/util/*.java"
    if ($LASTEXITCODE) { throw 'Compilation failed' }
    $options = @('--enable-native-access=ALL-UNNAMED', '-cp', 'target/classes;server/src/main/resources;sqlite-jdbc.jar', 'scheduler.Scheduler')
    if ($MyInvocation.ExpectingInput) {
        $input | & "${bin}java.exe" @options
    } else {
        & "${bin}java.exe" @options
    }
} finally {
    Pop-Location
}
