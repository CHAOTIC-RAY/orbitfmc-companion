// Orbit 06. First clock preload seeds private packages once. No app, face, or user page is evicted.
use core::{
    mem::transmute,
    sync::atomic::{AtomicU32, Ordering::*},
};
use wp2_core::{
    fs,
    layout::{LOADER_SLOT, slot_path, stub_ram},

    pkg::*,
    stock,
};

const MUSIC: &[u8] = include_bytes!("../../../firmwares/orbit/Player.wp2app");
const MARK: &[u8] = b"/NAND:/wp2apps/orb6.ok\0";
fn exists(p: &[u8]) -> bool {
    let mut f = [0; 44];
    if fs::open(&mut f, p, fs::READ) < 0 {
        return false;
    }
    fs::close(&mut f);
    true
}
fn install(pkg: &[u8]) -> Option<u8> {
    let h = parse_header(pkg[..64].try_into().ok()?).ok()?;
    if file_size(&h) as usize != pkg.len() || crc32(0, &pkg[64..]) != h.body_crc {
        return None;
    }
    let mut free = None;

    for i in 0..crate::SLOTS {
        let mut f = [0; 44];
        let mut raw = [0; 64];
        let rc = fs::open(&mut f, &slot_path(i, false), fs::READ);
        if rc < 0 {
            if rc == -2 && free.is_none() {
                free = Some(i)
            }
            continue;
        }
        let read = fs::read_exact(&mut f, &mut raw);
        fs::close(&mut f);
        if read
            && let Ok(prev) = parse_header(&raw)
            && prev.name == h.name
        {
            return Some(i);
        }
    }
    let i = free?;
    check_slot(&h, i).ok()?;
    let path = slot_path(i, false);
    let tmp = b"/NAND:/wp2apps/orb6.tmp\0";
    fs::unlink(tmp);
    let mut f = [0; 44];
    if fs::open(&mut f, tmp, fs::WRITE | fs::CREATE) < 0 {
        return None;
    }
    let ok = fs::write(&mut f, pkg) == pkg.len() as i32 && fs::sync(&mut f) == 0;
    if fs::close(&mut f) < 0 || !ok {
        return None;
    }
    if fs::open(&mut f, tmp, fs::READ) < 0 {
        return None;
    }
    let mut b = [0; 512];
    let ok = pkg
        .chunks(512)
        .all(|part| fs::read_exact(&mut f, &mut b[..part.len()]) && part == &b[..part.len()]);
    fs::close(&mut f);
    if !ok || stub_ram().xfer_state != 0 {
        return None;
    }
    if exists(&path) || fs::rename(tmp,&path)<0 {return None;}
    Some(i)
}
pub fn seed() {
    if stub_ram().xfer_state != 0 || exists(MARK) {
        return;
    }
    if !exists(&slot_path(LOADER_SLOT, false)) {
        return;
    }
    if install(MUSIC).is_none(){return;}
    let mut file = [0; 44];
    if fs::open(&mut file, MARK, fs::WRITE | fs::CREATE) >= 0 {
        fs::close(&mut file);
    }
}
// The custom launcher uses the otherwise unused Ember shade handle for one UI-thread timer.
pub fn focus(on: bool) {
    let r = stub_ram();
    if r.shade != 0 {
        let del: extern "C" fn(u32) = unsafe { transmute(stock::LV_TIMER_DEL as usize) };
        del(r.shade);
        r.shade = 0
    }
    if on {
        let create: extern "C" fn(extern "C" fn(u32), u32, u32) -> u32 =
            unsafe { transmute(stock::LV_TIMER_CREATE as usize) };
        r.shade = create(tick, 180, 0);
    }
}
extern "C" fn tick(_: u32) {
    let r = stub_ram();
    if r.loader_focus == 0
        || r.app_block == 0
        || r.app_size < 27688
        || r.running_slot >= crate::SLOTS
    {
        return;
    }
    let link = unsafe { &*((r.app_block + 27672) as *const [AtomicU32; 4]) };
    if link[0].load(Relaxed) != 0x3442524f || link[1].load(Relaxed) != 0x41474957 {
        return;
    }
    let action = link[2].swap(0, AcqRel);
    let target = match action {
        1 => 0x5a,
        2 => 0xce,
        3 => 0x79,
        4 => 0xaf,
        _ => 0,
    };
    if target != 0 {
        let open: extern "C" fn(u32, u32) -> i32 = unsafe { transmute(stock::VIEW_OPEN as usize) };
        open(target, 0);
        return;
    }
    let mut now = [0u32; 3];
    let rtc: extern "C" fn(*mut u32) = unsafe { transmute(stock::RTC_GET_TIME as usize) };
    rtc(now.as_mut_ptr());
    let minute = 1 + ((now[0] >> 8) & 63);
    if (link[3].load(Relaxed) >> 8) & 255 == minute {
        return;
    }
    let mut data = [0u8; wp2_core::wfproc::WEATHER_LEN];
    let get: extern "C" fn(u32, *mut u8) -> u32 = unsafe { transmute(stock::UX2SYS_GET as usize) };
    get(0x14, data.as_mut_ptr());
    let cur = wp2_core::wfproc::hours(&data, (now[0] >> 16) as u8, false)[0];
    let v = match cur {
        Some((c, _)) if (-90..=70).contains(&c) => 0x434d0000 | (c as u8 as u32),
        _ => 0x01000000,
    };
    link[3].store(v | (minute << 8), Release);
}
