$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$srcRoot = Join-Path $projectRoot "java_version\src\main\java"
$resourceRoot = Join-Path $projectRoot "java_version\src\main\resources"
$jdkJava = "D:\jdks\jdk-26\bin\java.exe"
$jdkJavac = "D:\jdks\jdk-26\bin\javac.exe"
$javafxLib = "D:\openjfx-26.0.1_windows-x64_bin-sdk\javafx-sdk-26.0.1\lib"

if (-not (Test-Path $jdkJava) -or -not (Test-Path $jdkJavac)) {
    throw "JDK 26 not found at D:\jdks\jdk-26\bin"
}

if (-not (Test-Path $javafxLib)) {
    throw "JavaFX lib folder not found at $javafxLib"
}

$javaFiles = Get-ChildItem $srcRoot -Recurse -Filter *.java | ForEach-Object FullName
& $jdkJavac --module-path $javafxLib --add-modules javafx.controls,javafx.graphics $javaFiles

& $jdkJava --enable-native-access=javafx.graphics --module-path $javafxLib --add-modules javafx.controls,javafx.graphics -cp "$srcRoot;$resourceRoot" smartcity.core.SmartCityFxApp $projectRoot
