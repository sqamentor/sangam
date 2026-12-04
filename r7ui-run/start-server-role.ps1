param([string]$Jar = "D:\sgw\r7ui-run\baseline-c02359c9.jar", [string]$Log = "D:\sgw\r7ui-run\server-role.log", [string]$Groups = "sangam-user")
# The dev token as a tenant (not platform) identity with only the given groups: a role sweep of the same UI.
$env:JAVA_HOME = "D:\GITHUB  Project\.tools\OpenJDK25U-jdk_x64_windows_hotspot_25.0.5_8\jdk-25.0.5+8"
$env:SANGAM_PORT = "18180"
$env:SANGAM_MANAGEMENT_PORT = "18181"
New-Item -ItemType Directory -Force D:\sgw\r7t | Out-Null
& "$env:JAVA_HOME\bin\java.exe" "-Djava.io.tmpdir=D:\sgw\r7t" "-Djdk.net.unixdomain.tmpdir=D:\sgw\r7t" "-Duser.timezone=UTC" `
  -jar $Jar "--spring.profiles.active=h2" "--sangam.security.production=false" "--sangam.security.platform-issuer=" "--sangam.security.dev-token.groups=$Groups" *> $Log
