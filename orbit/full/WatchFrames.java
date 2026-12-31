import app.vela.device.DeviceNavFrame;
import app.vela.device.watch.WatchDrive;
import app.vela.device.watch.WatchNav;
import java.nio.file.*;

// JVM fixture for the patched watch emulator. Uses the release compiler output.
class WatchFrames {
    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args[0]);
        Files.createDirectories(dir);
        String[] roads = {"Majeedhee Magu", "Boduthakurufaanu", "Airport Road"};
        for (int i=0; i<3; ++i) {
            DeviceNavFrame f = new DeviceNavFrame(true, new int[]{6, 2, 1}[i],
                new int[]{230, 85, 12}[i], roads[i], 0, 0, 540, 100, null);
            var snapshot = WatchDrive.INSTANCE.state(f,false,false,true,false,0,null,0f,0,true);
            byte[] state = WatchNav.INSTANCE.state(2*i+1,snapshot);
            state[4] |= (byte)128;
            Files.write(dir.resolve("nav90-"+(2*i)),WatchNav.INSTANCE.text(2*i, WatchDrive.INSTANCE.line(f,"Terminal")));
            Files.write(dir.resolve("nav90-"+(2*i+1)),state);
        }
    }
}
