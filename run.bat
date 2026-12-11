@echo off
cd /d "%~dp0"
if not exist out mkdir out
javac -encoding UTF-8 -d out src\com\meditrack\model\SensorData.java src\com\meditrack\serial\Esp32DataSource.java src\com\meditrack\ui\FontHelper.java src\com\meditrack\ui\IntroSplashPanel.java src\com\meditrack\ui\DashboardPanel.java src\com\meditrack\MediTrackApp.java
if errorlevel 1 (
    echo Compilation failed.
    pause
    exit /b 1
)
start "" javaw -cp out com.meditrack.MediTrackApp
