#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
./gradlew --no-daemon :app:assembleRelease :wear:assembleRelease :app:lintRelease :wear:lintRelease :shared:testDebugUnitTest
mkdir -p artifacts
cp app/build/outputs/apk/release/app-release.apk artifacts/orbita-android-1.1.1.apk
cp wear/build/outputs/apk/release/wear-release.apk artifacts/orbita-wear-1.1.1.apk
python3 - <<'PY'
from pathlib import Path
import hashlib
folder=Path('artifacts')
(folder/'SHA256SUMS').write_text(''.join(hashlib.sha256(path.read_bytes()).hexdigest()+'  '+path.name+'\n' for path in sorted(folder.glob('*-1.1.1.apk'))))
PY
