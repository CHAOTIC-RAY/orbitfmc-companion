#!/usr/bin/env bash
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
cd "${1:?Supply the SDK checkout after the 06 build}"
echo '563db225d3e93d5a71c2cebe7bea45e46ed3b8b27bcd156d071a031886e24544  target/fw-wp2.bin' | sha256sum -c -
git apply --check "$here/power07.patch"
git apply "$here/power07.patch"
export PYTHONPATH="$PWD/src:$PWD:${PYTHONPATH:-}"
(cd fw; cargo build --release -p wp2-loader)
elf=fw/target/thumbv7em-none-eabi/release/wp2-loader
llvm-objcopy -O binary --set-section-flags .data=alloc,load,contents "$elf" target/loader.bin
python -c 'from wp2apps.cli import main;main()' pack target/loader.bin --elf "$elf" --kind loader --name loader --version 10 --output target/orbit-loader07.wp2app
cp target/orbit-loader07.wp2app firmwares/orbit/Loader.wp2app
ORBIT06_PAGES=1 python -c 'from wp2apps.cli import main;main()' build firmwares/orbit --ota
echo '7d699483d51197ff12c7c9a4a8ed562bef28ea8d0cce49f8172637d00766eaea  target/fw-wp2.bin' | sha256sum -c -
