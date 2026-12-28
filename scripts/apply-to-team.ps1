param([Parameter(Mandatory=$true)][string]$RepositoryPath,[switch]$InstallSharedSupport)
$ErrorActionPreference='Stop'
$package=Split-Path -Parent $PSScriptRoot
$manifest=Get-Content -LiteralPath (Join-Path $package 'PACKAGE.json') -Raw | ConvertFrom-Json
$repo=(Resolve-Path -LiteralPath $RepositoryPath).Path
if(!(Test-Path -LiteralPath (Join-Path $repo '.git'))){throw 'Select the cloned team Git repository.'}
function Copy-SourceTree([string]$Source,[string]$Destination){
 New-Item -ItemType Directory -Path $Destination -Force | Out-Null
 foreach($item in Get-ChildItem -LiteralPath $Source -Force){
  if($item.Name -in @('target','.git','.idea','.run','.env','node_modules') -or $item.Name -like '*.iml' -or $item.Name -like '*.log'){continue}
  if($item.PSIsContainer){Copy-SourceTree $item.FullName (Join-Path $Destination $item.Name)}
  else{Copy-Item -LiteralPath $item.FullName -Destination (Join-Path $Destination $item.Name) -Force}
 }
}
$service=$manifest.service
$parent=Join-Path $repo 'pom.xml'
if(!(Test-Path -LiteralPath $parent)){throw 'Team root pom.xml is missing.'}
[xml]$pom=Get-Content -LiteralPath $parent -Raw
if($pom.project.artifactId -ne 'meteosentinel-validation1'){throw 'Unexpected Maven parent; review the repository first.'}
$ns=New-Object System.Xml.XmlNamespaceManager($pom.NameTable);$ns.AddNamespace('m','http://maven.apache.org/POM/4.0.0')
$hasModule=$null -ne $pom.SelectSingleNode("/m:project/m:modules/m:module[text()='Backend/service-integration']",$ns)
$shared=Join-Path $repo 'Backend/service-integration'
$sharedMatches=$true
foreach($entry in $manifest.sharedFiles.PSObject.Properties){
 $file=Join-Path $shared $entry.Name
 if(!(Test-Path -LiteralPath $file) -or (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash.ToLower() -ne $entry.Value){$sharedMatches=$false;break}
}
if((!$sharedMatches -or !$hasModule) -and !$InstallSharedSupport){throw 'The shared integration library differs or is absent. Coordinate its merge once, then rerun with -InstallSharedSupport. This script has not copied any files.'}
$dirty=(& git -C $repo status --porcelain -- "Backend/$service" 'Backend/service-integration' 'pom.xml')
if($LASTEXITCODE -ne 0 -or $dirty){throw 'Commit or stash existing edits to the target service, shared library and pom.xml first.'}
if(!$pom.SelectSingleNode("/m:project/m:modules/m:module[text()='Backend/$service']",$ns)){throw 'Target service is not listed in the team reactor; merge its module entry first.'}
$backup=Join-Path $repo ('.run/member-import-'+$service+'-'+(Get-Date -Format 'yyyyMMdd-HHmmss'))
New-Item -ItemType Directory -Path $backup -Force | Out-Null
if(Test-Path -LiteralPath (Join-Path $repo "Backend/$service")){Copy-SourceTree (Join-Path $repo "Backend/$service") (Join-Path $backup $service)}
Copy-Item -LiteralPath $parent -Destination $backup
if($InstallSharedSupport){
 if(Test-Path -LiteralPath $shared){Copy-SourceTree $shared (Join-Path $backup 'service-integration')}
 New-Item -ItemType Directory -Path $shared -Force | Out-Null
 Copy-SourceTree (Join-Path $package 'Backend/service-integration') $shared
 if(!$hasModule){$modules=$pom.SelectSingleNode('/m:project/m:modules',$ns);$node=$pom.CreateElement('module','http://maven.apache.org/POM/4.0.0');$node.InnerText='Backend/service-integration';$null=$modules.PrependChild($node);$pom.Save($parent)}
}
$destination=Join-Path $repo "Backend/$service"
New-Item -ItemType Directory -Path $destination -Force | Out-Null
Copy-SourceTree (Join-Path $package "Backend/$service") $destination
$docs=Join-Path $repo 'Documentation/Member-Packages';New-Item -ItemType Directory -Path $docs -Force | Out-Null
Copy-Item -LiteralPath (Join-Path $package 'README.md') -Destination (Join-Path $docs ($service+'.md')) -Force
Write-Host "Applied $service. Backup: $backup"
Write-Host "Review git diff; build with: mvn -pl Backend/$service -am verify"
Write-Host "Stage only Backend/$service and Documentation/Member-Packages/$service.md. Stage shared files/pom.xml separately only when intentionally installing shared support."
Write-Host 'No commit and no push were performed.'
