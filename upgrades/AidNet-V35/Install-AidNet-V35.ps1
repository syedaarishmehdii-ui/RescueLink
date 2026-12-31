[CmdletBinding()]
param(
  [string]$Project="$env:USERPROFILE\AndroidStudioProjects\RescueLink",
  [switch]$EnableLocalAi,
  [switch]$DisableLocalAi,
  [switch]$EnableHealthConnect,
  [switch]$NoBuild,
  [switch]$NoInstall
)
$ErrorActionPreference="Stop"
$root=(Resolve-Path -LiteralPath $Project).Path
$base=Join-Path $root "app\src\main\java\com\rescuelink\app"
$gradle=Join-Path $root "gradlew.bat"
$buildFile=Join-Path $root "app\build.gradle.kts"
$manifest=Join-Path $root "app\src\main\AndroidManifest.xml"
$debugManifest=Join-Path $root "app\src\debug\AndroidManifest.xml"
$assetsDir=Join-Path $root "app\src\main\assets"
$serverDir=Join-Path $root "dashboard"
$resDir=Join-Path $root "app\src\main\res"
$healthTarget=Join-Path $base "RescueHealthSync.kt"
$engineTarget=Join-Path $base "AidLocalVision.kt"
$utf8=New-Object System.Text.UTF8Encoding($false)
if(!(Test-Path -LiteralPath (Join-Path $base "RescueUI.kt")) -or !(Test-Path -LiteralPath $gradle)){throw "Install after working RescueLink V2."}
$names=@("MainActivity.kt","RescueCore.kt","RescueUI.kt","OfflineData.kt","RescuePlus.kt","RescuePersonal.kt","RescueTrackingService.kt","AidLocalVision.kt","RescueWearables.kt","RescueHealthSync.kt","RescueHealthRecord.kt","RescueSetup.kt","RescueMapFirst.kt","RescueMapRouting.kt","RescueTilePack.kt","RescueIdentityVault.kt","RescueOnlineTiles.kt","RescueOnlineServices.kt","AidNetChat.kt","AidNetInsurance.kt")
foreach($name in $names){if(!(Test-Path -LiteralPath (Join-Path $PSScriptRoot "patch\$name"))){throw "Missing $name. Extract the entire ZIP."}}
foreach($f in @("optional\AidLocalVision.kt","optional\RescueHealthSync.kt","res\drawable\rescuelink_logo.xml","res\mipmap-anydpi-v26\rescuelink_launcher.xml","res\mipmap-anydpi\rescuelink_launcher.xml","assets\world_land.json","assets\world_cities.json","ai_server.py","web\index.html")){if(!(Test-Path -LiteralPath (Join-Path $PSScriptRoot $f))){throw "Missing $f. Extract the entire ZIP."}}
if($EnableLocalAi -and $DisableLocalAi){throw "Choose only one engine switch."}
$gradleCode=[IO.File]::ReadAllText($buildFile)
$alreadyLocal=$false
if(Test-Path -LiteralPath $engineTarget){$alreadyLocal=([IO.File]::ReadAllText($engineTarget).Contains("com.google.ai.edge.litertlm"))}
$enable=($EnableLocalAi -or $alreadyLocal) -and !$DisableLocalAi
if($enable -and !$gradleCode.Contains("com.google.ai.edge.litertlm:litertlm-android")){
  $anchor=[regex]"dependencies\s*\{"
  if(!$anchor.IsMatch($gradleCode)){throw "No app Gradle dependencies block; no changes made."}
  $gradleCode=$anchor.Replace($gradleCode,('dependencies {'+[Environment]::NewLine+'    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")'),1)
}
if($DisableLocalAi){$gradleCode=[regex]::Replace($gradleCode,'(?m)^\s*implementation\("com\.google\.ai\.edge\.litertlm:litertlm-android:0\.21\.0"\)\s*\r?\n','')}
$health=$EnableHealthConnect -or $gradleCode.Contains("androidx.health.connect:connect-client")
if($health -and !$gradleCode.Contains("androidx.health.connect:connect-client")){
  $anchor=[regex]"dependencies\s*\{"
  if(!$anchor.IsMatch($gradleCode)){throw "No app Gradle dependencies block; no changes made."}
  $gradleCode=$anchor.Replace($gradleCode,('dependencies {'+[Environment]::NewLine+'    implementation("androidx.health.connect:connect-client:1.1.0")'),1)
}
$backup=Join-Path $root ("rescuelink-v35-backup-"+(Get-Date -Format "yyyyMMdd-HHmmss-fff"))
New-Item -ItemType Directory -Path $backup | Out-Null
foreach($name in $names){$p=Join-Path $base $name;if(Test-Path -LiteralPath $p){Copy-Item -LiteralPath $p -Destination (Join-Path $backup $name)}}
foreach($file in @($buildFile,$manifest,(Join-Path $assetsDir "world_land.json"),(Join-Path $assetsDir "world_cities.json"),(Join-Path $serverDir "ai_server.py"),(Join-Path $serverDir "dashboard.py"),(Join-Path $serverDir "showcase.html"))){if(Test-Path -LiteralPath $file){Copy-Item -LiteralPath $file -Destination (Join-Path $backup (Split-Path $file -Leaf))}}
if(Test-Path -LiteralPath $debugManifest){Copy-Item -LiteralPath $debugManifest -Destination (Join-Path $backup "Debug-AndroidManifest.xml")}
foreach($name in $names){Copy-Item -LiteralPath (Join-Path $PSScriptRoot "patch\$name") -Destination (Join-Path $base $name) -Force}
if($enable){
  Copy-Item -LiteralPath (Join-Path $PSScriptRoot "optional\AidLocalVision.kt") -Destination $engineTarget -Force
}
if($health){Copy-Item -LiteralPath (Join-Path $PSScriptRoot "optional\RescueHealthSync.kt") -Destination $healthTarget -Force}
if($enable -or $DisableLocalAi -or $health){[IO.File]::WriteAllText($buildFile,$gradleCode,$utf8)}
$ns="http://schemas.android.com/apk/res/android"
function Set-AndroidAttribute($doc,$node,[string]$name,[string]$value){
  $a=$doc.CreateAttribute("android",$name,$ns);$a.Value=$value;[void]$node.Attributes.SetNamedItem($a)
}
$doc=New-Object System.Xml.XmlDocument
$doc.PreserveWhitespace=$true
$doc.Load($manifest)
$manifestRoot=$doc.DocumentElement
$app=$manifestRoot.SelectSingleNode("application")
if($null -eq $app){throw "No application node in AndroidManifest.xml"}
foreach($perm in @("INTERNET","ACCESS_NETWORK_STATE","ACCESS_COARSE_LOCATION","ACCESS_FINE_LOCATION","SEND_SMS","CAMERA","POST_NOTIFICATIONS","FOREGROUND_SERVICE","FOREGROUND_SERVICE_LOCATION","BLUETOOTH_SCAN","BLUETOOTH_CONNECT","BLUETOOTH","BLUETOOTH_ADMIN")){
  $full="android.permission.$perm"
  if(@($manifestRoot.SelectNodes("uses-permission")|Where-Object{$_.GetAttribute("name",$ns) -eq $full}).Count -eq 0){
    $el=$doc.CreateElement("uses-permission");Set-AndroidAttribute $doc $el "name" $full;[void]$manifestRoot.PrependChild($el)
  }
}
foreach($perm in @("BLUETOOTH","BLUETOOTH_ADMIN")){
  $entry=$manifestRoot.SelectNodes("uses-permission")|Where-Object{$_.GetAttribute("name",$ns) -eq "android.permission.$perm"}|Select-Object -First 1
  Set-AndroidAttribute $doc $entry "maxSdkVersion" "30"
}
$scan=$manifestRoot.SelectNodes("uses-permission")|Where-Object{$_.GetAttribute("name",$ns) -eq "android.permission.BLUETOOTH_SCAN"}|Select-Object -First 1
Set-AndroidAttribute $doc $scan "usesPermissionFlags" "neverForLocation"
Set-AndroidAttribute $doc $app "allowBackup" "false"
Set-AndroidAttribute $doc $app "label" "AidNet"
foreach($entry in $app.SelectNodes("activity")){if($entry.GetAttribute("name",$ns) -in @(".MainActivity","com.rescuelink.app.MainActivity")){Set-AndroidAttribute $doc $entry "label" "AidNet"}}
Set-AndroidAttribute $doc $app "icon" "@mipmap/rescuelink_launcher"
Set-AndroidAttribute $doc $app "roundIcon" "@mipmap/rescuelink_launcher"
if($health){
  foreach($perm in @("READ_HEART_RATE","READ_OXYGEN_SATURATION","READ_STEPS")){
    $full="android.permission.health.$perm"
    if(@($manifestRoot.SelectNodes("uses-permission")|Where-Object{$_.GetAttribute("name",$ns) -eq $full}).Count -eq 0){
      $el=$doc.CreateElement("uses-permission");Set-AndroidAttribute $doc $el "name" $full;[void]$manifestRoot.PrependChild($el)
    }
  }
  $queries=$manifestRoot.SelectSingleNode("queries")
  if($null -eq $queries){$queries=$doc.CreateElement("queries");[void]$manifestRoot.PrependChild($queries)}
  if(@($queries.SelectNodes("package")|Where-Object{$_.GetAttribute("name",$ns) -eq "com.google.android.apps.healthdata"}).Count -eq 0){
    $el=$doc.CreateElement("package");Set-AndroidAttribute $doc $el "name" "com.google.android.apps.healthdata";[void]$queries.AppendChild($el)
  }
  $privacy=$app.SelectNodes("activity")|Where-Object{$_.GetAttribute("name",$ns) -eq ".RescueHealthPrivacyActivity"}|Select-Object -First 1
  if($null -eq $privacy){
    $privacy=$doc.CreateElement("activity");[void]$app.AppendChild($privacy)
    Set-AndroidAttribute $doc $privacy "name" ".RescueHealthPrivacyActivity"
    Set-AndroidAttribute $doc $privacy "exported" "true"
    $filter=$doc.CreateElement("intent-filter");[void]$privacy.AppendChild($filter)
    $action=$doc.CreateElement("action");Set-AndroidAttribute $doc $action "name" "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE";[void]$filter.AppendChild($action)
  }
  $alias=$app.SelectNodes("activity-alias")|Where-Object{$_.GetAttribute("name",$ns) -eq ".HealthPermissionUsageActivity"}|Select-Object -First 1
  if($null -eq $alias){
    $alias=$doc.CreateElement("activity-alias");[void]$app.AppendChild($alias)
    Set-AndroidAttribute $doc $alias "name" ".HealthPermissionUsageActivity"
    Set-AndroidAttribute $doc $alias "targetActivity" ".RescueHealthPrivacyActivity"
    Set-AndroidAttribute $doc $alias "exported" "true"
    Set-AndroidAttribute $doc $alias "permission" "android.permission.START_VIEW_PERMISSION_USAGE"
    $filter=$doc.CreateElement("intent-filter");[void]$alias.AppendChild($filter)
    $action=$doc.CreateElement("action");Set-AndroidAttribute $doc $action "name" "android.intent.action.VIEW_PERMISSION_USAGE";[void]$filter.AppendChild($action)
    $category=$doc.CreateElement("category");Set-AndroidAttribute $doc $category "name" "android.intent.category.HEALTH_PERMISSIONS";[void]$filter.AppendChild($category)
  }
}
$service=$app.SelectNodes("service")|Where-Object{$_.GetAttribute("name",$ns) -in @(".RescueTrackingService","com.rescuelink.app.RescueTrackingService")}|Select-Object -First 1
if($null -eq $service){$service=$doc.CreateElement("service");[void]$app.AppendChild($service)}
Set-AndroidAttribute $doc $service "name" ".RescueTrackingService"
Set-AndroidAttribute $doc $service "exported" "false"
Set-AndroidAttribute $doc $service "foregroundServiceType" "location"
if($enable){
  foreach($native in @("libvndksupport.so","libOpenCL.so")){
    if(@($app.SelectNodes("uses-native-library")|Where-Object{$_.GetAttribute("name",$ns) -eq $native}).Count -eq 0){
      $el=$doc.CreateElement("uses-native-library");Set-AndroidAttribute $doc $el "name" $native;Set-AndroidAttribute $doc $el "required" "false";[void]$app.AppendChild($el)
    }
  }
}
$doc.Save($manifest)
New-Item -ItemType Directory -Path (Split-Path $debugManifest -Parent) -Force | Out-Null
$debugDoc=New-Object System.Xml.XmlDocument
$debugDoc.PreserveWhitespace=$true
if(Test-Path -LiteralPath $debugManifest){$debugDoc.Load($debugManifest)}else{$debugDoc.LoadXml('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application /></manifest>')}
$debugApp=$debugDoc.DocumentElement.SelectSingleNode("application")
if($null -eq $debugApp){$debugApp=$debugDoc.CreateElement("application");[void]$debugDoc.DocumentElement.AppendChild($debugApp)}
Set-AndroidAttribute $debugDoc $debugApp "usesCleartextTraffic" "true"
$debugDoc.Save($debugManifest)
New-Item -ItemType Directory -Path $assetsDir,$serverDir -Force | Out-Null
foreach($dir in @("drawable","mipmap-anydpi","mipmap-anydpi-v26")){
  $target=Join-Path $resDir $dir
  New-Item -ItemType Directory -Path $target -Force | Out-Null
  Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot "res\$dir") -File | ForEach-Object{
    $dest=Join-Path $target $_.Name
    if(Test-Path -LiteralPath $dest){Copy-Item -LiteralPath $dest -Destination (Join-Path $backup ("$dir-"+$_.Name))}
    Copy-Item -LiteralPath $_.FullName -Destination $dest -Force
  }
}
foreach($name in @("world_land.json","world_cities.json")){Copy-Item -LiteralPath (Join-Path $PSScriptRoot "assets\$name") -Destination (Join-Path $assetsDir $name) -Force}
Copy-Item -LiteralPath (Join-Path $PSScriptRoot "ai_server.py") -Destination (Join-Path $serverDir "ai_server.py") -Force
Copy-Item -LiteralPath (Join-Path $PSScriptRoot "web\index.html") -Destination (Join-Path $serverDir "showcase.html") -Force
# Protect local working files if the project is shared to a Git repository.
$ignore=Join-Path $root ".gitignore"
$ignoreText=if(Test-Path -LiteralPath $ignore){[IO.File]::ReadAllText($ignore)}else{""}
$extra=@("rescuelink-backup-*/","rescuelink-v3-backup-*/","rescuelink-v31-backup-*/","rescuelink-v32-backup-*/","rescuelink-v33-backup-*/","rescuelink-v34-backup-*/","rescuelink-v35-backup-*/","build-error.txt","local.properties",".env","*.litertlm","*.jks","*.keystore","__pycache__/")
foreach($line in $extra){if(($ignoreText -split "\r?\n") -notcontains $line){$ignoreText+=[Environment]::NewLine+$line}}
[IO.File]::WriteAllText($ignore,$ignoreText+[Environment]::NewLine,$utf8)
Write-Host "AidNet V3.5 source installed; original files backed up to $backup" -ForegroundColor Green
if(!$enable){Write-Host "Offline first-aid guide included. Optional local AI: run installer again with -EnableLocalAi when ready."}
if(!$health){Write-Host "Steps and synced watch health data: run with -EnableHealthConnect (compileSdk 36 or newer)."}
if($NoBuild){return}
Push-Location $root
try{
  & $gradle ":app:assembleDebug"
  if($LASTEXITCODE -ne 0){throw "Android compile failed. Send exact Kotlin errors; backup: $backup"}
  Write-Host "APK: $root\app\build\outputs\apk\debug\app-debug.apk" -ForegroundColor Green
  if(!$NoInstall){
    $sdk=$env:ANDROID_HOME
    if(!$sdk){$sdk=Join-Path $env:LOCALAPPDATA "Android\Sdk"}
    $adb=Join-Path $sdk "platform-tools\adb.exe"
    if(Test-Path -LiteralPath $adb){
      $devices=@(& $adb devices|Where-Object{$_ -match '^\S+\s+device$'})
      if($devices.Count -eq 1){
        & $gradle ":app:installDebug"
        if($LASTEXITCODE -eq 0){& $adb shell am start -n com.rescuelink.app/.MainActivity}else{Write-Warning "APK built; install failed. Use Android Studio Run."}
      }else{Write-Host "APK built. Connect one device then use Android Studio Run."}
    }
  }
}finally{Pop-Location}
Write-Host "Optional online photo server: py -3 dashboard\ai_server.py" -ForegroundColor Cyan
