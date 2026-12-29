@echo off
REM DAMEX POS - Build 1.6.0
REM Usage: scripts\build.bat
setlocal
set "ROOT=%~dp0.."
set "JAVA_HOME=C:\Program Files\Java\jdk-24"
set "MAVEN=C:\Tools\apache-maven-3.9.9\bin\mvn.cmd"
echo [1/4] Maven package (release 17)...
call "%MAVEN%" -DskipTests package
if errorlevel 1 goto :err
echo [2/4] Inject damex icon...
powershell -NoProfile -Command "Add-Type -AssemblyName System.IO.Compression.FileSystem; $jar='D:\portable-pos\target\portable-pos-erp-1.6.0.jar'; $png='C:\Users\Seatmakers\Downloads\damex_pos.png'; $ico='D:\DAMEX_POS_Portable\damex_pos.ico'; $zip=[System.IO.Compression.ZipFile]::Open($jar,[System.IO.Compression.ZipArchiveMode]::Update); foreach($n in @('damex_pos.png','damex_pos.ico','icon.png')){ $old=$zip.Entries | Where-Object { $_.FullName -eq $n }; if($old){$old.Delete()} }; $map=@{'damex_pos.png'=$png;'damex_pos.ico'=$ico;'icon.png'=$png}; foreach($kv in $map.GetEnumerator()){ $e=$zip.CreateEntry($kv.Key,[System.IO.Compression.CompressionLevel]::Optimal); $s=$e.Open(); $b=[System.IO.File]::ReadAllBytes($kv.Value); $s.Write($b,0,$b.Length); $s.Close() }; $zip.Dispose(); Write-Host 'Icon injected';"
echo [3/4] Sync to DAMEX_POS_Portable...
copy /Y "D:\portable-pos\target\portable-pos-erp-1.6.0.jar" "D:\DAMEX_POS_Portable\DAMEXPOS\app\portable-pos-erp-1.6.0.jar"
copy /Y "D:\portable-pos\target\original-portable-pos-erp-1.6.0.jar" "D:\DAMEX_POS_Portable\DAMEXPOS\app\original-portable-pos-erp-1.6.0.jar"
copy /Y "D:\portable-pos\VERSION.md" "D:\DAMEX_POS_Portable\VERSION.md"
copy /Y "D:\portable-pos\CHANGELOG.md" "D:\DAMEX_POS_Portable\CHANGELOG.md"
echo [4/4] Zip...
powershell -NoProfile -Command "if(Test-Path 'D:\DAMEX_POS_Portable.zip'){Remove-Item 'D:\DAMEX_POS_Portable.zip' -Force}; Compress-Archive -Path 'D:\DAMEX_POS_Portable\*' -DestinationPath 'D:\DAMEX_POS_Portable.zip' -Force; Copy-Item 'D:\DAMEX_POS_Portable.zip' -Destination ('D:\portable-pos\releases\DAMEX_POS_v1.6.0_'+(Get-Date -Format yyyyMMdd_HHmm)+'.zip') -Force; Copy-Item 'D:\DAMEX_POS_Portable.zip' -Destination ('D:\DAMEX_Releases\DAMEX_POS_v1.6.0_'+(Get-Date -Format yyyyMMdd_HHmm)+'.zip') -Force; Write-Host 'Zipped';"
echo Build 1.6.0 done
goto :eof
:err
echo BUILD FAILED
exit /b 1
