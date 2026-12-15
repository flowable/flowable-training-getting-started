@echo off
rem Sets up the AI features of Flowable Work and Design for the training: asks for your training project
rem (from the training preparation email) and the API key you receive during the training, writes them to
rem %USERPROFILE%\.flowable\ai-training.properties and checks that the key works. Restart Work and Design afterwards.
rem macOS/Linux version: setup-ai.sh
setlocal

set "CONFIG_DIR=%USERPROFILE%\.flowable"
set "CONFIG_FILE=%CONFIG_DIR%\ai-training.properties"

echo Flowable AI setup
echo =================
echo.

set "PROJECT="
set /p "PROJECT=Training project from the email (e.g. tra-0090): "
if defined PROJECT set "PROJECT=%PROJECT: =%"
if not defined PROJECT (
    echo No training project given, nothing changed.
    goto :end
)
rem Lowercase via PowerShell, which every supported Windows has; read from the environment, not quoted into the command
for /f "usebackq delims=" %%p in (`powershell -NoProfile -Command "$env:PROJECT.ToLower()"`) do set "PROJECT=%%p"

set "API_KEY="
set /p "API_KEY=API key (you receive it during the training): "
if defined API_KEY set "API_KEY=%API_KEY: =%"
if not defined API_KEY (
    echo No API key given, nothing changed.
    goto :end
)

set "BASE_URL=https://%PROJECT%-training-resource.services.ai.azure.com/openai"

if not exist "%CONFIG_DIR%" mkdir "%CONFIG_DIR%"
(
    echo # Written by setup-ai.cmd: the Azure OpenAI resource of your training project, read by Flowable Work and Design
    echo spring.ai.openai.base-url=%BASE_URL%
    echo spring.ai.openai.api-key=%API_KEY%
) > "%CONFIG_FILE%"
echo.
echo Saved to %CONFIG_FILE%

where curl.exe >nul 2>&1
if errorlevel 1 (
    echo curl is not available: could not check the key. Restart Flowable Work and Design and try an AI feature.
    goto :end
)
echo Checking the connection...
set "STATUS=000"
for /f "usebackq delims=" %%s in (`curl.exe -s -o nul -w "%%{http_code}" --max-time 15 -H "Authorization: Bearer %API_KEY%" "%BASE_URL%/v1/models"`) do set "STATUS=%%s"
if "%STATUS%"=="200" (
    echo OK: the key works. Restart Flowable Work and Design to use it.
) else if "%STATUS%"=="401" (
    echo The key was rejected ^(HTTP 401^). Check the key and run this script again.
) else if "%STATUS%"=="403" (
    echo The key was rejected ^(HTTP 403^). Check the key and run this script again.
) else if "%STATUS%"=="000" (
    echo Could not reach %BASE_URL%. Check the training project name and your network ^(proxy, VPN^).
) else (
    echo Unexpected answer ^(HTTP %STATUS%^) from %BASE_URL%. Check the training project name, or ask your trainer.
)

:end
echo.
pause
endlocal
