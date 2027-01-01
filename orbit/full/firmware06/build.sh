#!/usr/bin/env bash
set -euo pipefail
src="$(cd "$(dirname "$0")" && pwd)"
cd "${1:?Supply a clean cmf-watch-sdk checkout}"
test "$(git rev-parse HEAD)" = 993f4cd8e26f2e9d7567f2757618b8261425c74c
test -z "$(git status --porcelain)"
test ! -e firmwares/orbit
test ! -e target/orbit-loader.wp2app
git apply --check "$src/launcher.patch"
git apply "$src/launcher.patch"
mkdir -p firmwares/orbit target
cp "$src/firmware.toml" firmwares/orbit/
cp "$src/orbit.rs" fw/wp2-stub/src/
cp "$src/../../apps/Orbit-Music-7.wp2app" firmwares/orbit/Player.wp2app
export PYTHONPATH="$PWD/src:$PWD:${PYTHONPATH:-}"
(cd fw; cargo build --release -p wp2-loader)
elf=fw/target/thumbv7em-none-eabi/release/wp2-loader
llvm-objcopy -O binary --set-section-flags .data=alloc,load,contents "$elf" target/loader.bin
python -c 'from wp2apps.cli import main;main()' pack target/loader.bin --elf "$elf" --kind loader --name loader --version 10 --output target/orbit-loader.wp2app
cp target/orbit-loader.wp2app firmwares/orbit/Loader.wp2app
ORBIT06_PAGES=1 python -c 'from wp2apps.cli import main;main()' build firmwares/orbit --ota
echo '563db225d3e93d5a71c2cebe7bea45e46ed3b8b27bcd156d071a031886e24544  target/fw-wp2.bin' | sha256sum -c -
