@echo off
rem Harminoff's Mod Loader: double-click this in Delver's Workshop folder. README.txt says what it does.
rem It finds Delver from its own place (steamapps\workshop\content\249630\<this item>), or is given Delver's folder.
setlocal DisableDelayedExpansion
title Harminoff's Mod Loader
set "HERE=%~dp0"
set "GAME=%~1"
if defined GAME goto look
set "GAME=%HERE%..\..\..\..\common\Delver"
if exist "%GAME%\delver.exe" goto look
rem A copy of this folder in Delver's own mods folder.
if exist "%HERE%..\..\delver.exe" set "GAME=%HERE%..\.."
:look
echo.
echo   Harminoff's Mod Loader
echo.
if not exist "%GAME%\delver.exe" goto missing
if not exist "%GAME%\jre-x64-windows\bin\java.exe" goto nojava
if not exist "%HERE%HarminoffModLoader.jar" goto nojar
"%GAME%\jre-x64-windows\bin\java.exe" -jar "%HERE%HarminoffModLoader.jar" install "%GAME%\."
set "CODE=%ERRORLEVEL%"
goto end

:missing
echo NOT INSTALLED. Delver was not found from here.
echo.
echo Start this file from its own folder in Steam's Workshop folder, without copying it elsewhere:
echo In Steam, right-click Delver, then Manage, then Browse local files. Click "steamapps" in the address bar,
echo then open workshop, content, 249630 and this mod's folder.
echo.
echo Or drag Delver's folder onto this file.
set "CODE=1"
goto end

:nojava
echo NOT INSTALLED. Delver's own Java is missing from its folder.
echo In Steam, right-click Delver, then Properties, Installed Files, Verify integrity of game files. Then try again.
set "CODE=1"
goto end

:nojar
echo NOT INSTALLED. HarminoffModLoader.jar is not beside this file. Steam may still be downloading the mod: try again in a while.
set "CODE=1"

:end
echo.
echo Press any key to close this window.
pause >nul
exit /b %CODE%
