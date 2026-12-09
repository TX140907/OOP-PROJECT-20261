@echo off
setlocal EnableDelayedExpansion
pushd "%~dp0"
if errorlevel 1 exit /b 1

if exist "%~dp0oracleJdk-27\bin\javac.exe" (
    set "JAVA_HOME=%~dp0oracleJdk-27"
    set "PATH=%~dp0oracleJdk-27\bin;%PATH%"
)

where javac >nul 2>&1
if errorlevel 1 (
    echo [LOI] Khong tim thay trinh bien dich javac tren he thong hoac thu muc oracleJdk-27.
    echo Vui long cai dat JDK 22 tro len hoac kiem tra thu muc oracleJdk-27.
    goto failed
)

if not exist "build\classes" mkdir "build\classes"
if errorlevel 1 goto failed

if exist "src\main\cpp\SanbakaVideoConverter.cpp" (
    where g++ >nul 2>&1
    if errorlevel 1 (
        echo [CANH BAO] Khong tim thay g++; game se dung bo chuyen doi video Java du phong.
    ) else (
        if not exist "build\native" mkdir "build\native"
        g++ -std=c++17 -O3 -shared -static -static-libgcc -static-libstdc++ -o "build\native\SanbakaVideoConverter.dll" "src\main\cpp\SanbakaVideoConverter.cpp"
        if errorlevel 1 (
            echo [CANH BAO] Build bo chuyen doi C++ that bai; game se dung bo Java du phong.
        )
    )
)

for /r "src\main\java" %%f in (tempCodeRunnerFile*.java) do del /f /q "%%f" >nul 2>&1

(for /r "src\main\java" %%f in (*.java) do (
    set "source=%%f"
    @echo "!source:\=/!"
)) > "build\sources.txt"

javac -encoding UTF-8 -d "build/classes" @"build/sources.txt"
if errorlevel 1 goto failed

if /i "%~1"=="--build-only" goto success

java --enable-native-access=ALL-UNNAMED -Dsun.java2d.d3d=false -Dsun.java2d.opengl=true -Dsanbaka.perfLog=false -Dsun.awt.noerasebackground=true -cp "build/classes;assets;." sanbaka.SanbakaGame
if errorlevel 1 goto failed

:success
popd
exit /b 0

:failed
popd
exit /b 1
