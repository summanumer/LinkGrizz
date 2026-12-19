$ErrorActionPreference='Stop'
$root=Split-Path -Parent $PSScriptRoot
$file=Join-Path $root 'local-data/config/meta.json'
if(Test-Path -LiteralPath $file) {
    Write-Output 'Private Meta configuration already exists. Keep it; do not rotate the encryption key accidentally.'
    exit 0
}
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $file) | Out-Null
$bytes=New-Object byte[] 32
$rng=[Security.Cryptography.RandomNumberGenerator]::Create()
try {$rng.GetBytes($bytes)} finally {$rng.Dispose()}
$config=[ordered]@{
    WC_META_APP_ID=''
    WC_META_APP_SECRET=''
    WC_META_GRAPH_VERSION='v27.0'
    WC_META_ENCRYPTION_KEY=([BitConverter]::ToString($bytes).Replace('-','').ToLowerInvariant())
}
[IO.File]::WriteAllText($file,($config | ConvertTo-Json),[Text.UTF8Encoding]::new($false))
Write-Output 'Private local Meta encryption configuration created. Configure App ID and App Secret in Settings -> Workspace -> Channels. Never commit this file or rotate its encryption key without migrating saved credentials.'
