import java.nio.file.*;
import java.util.*;
import java.io.*;
import tools.fmc.companion.*;
import tools.fmc.companion.wire.*;

class RecoveryCheck {
    public static void main(String[] args) throws Exception {
        var assets = Path.of(args[0]);
        var image = Files.readAllBytes(assets.resolve("orbit-wp2.bin"));
        OrbitImage.INSTANCE.read(new ByteArrayInputStream(image));
        var restore = StockRestore.INSTANCE;
        for (int slot=0; slot<24; slot++) {
            try {
                restore.checkPages(new CardList(false,List.of(new Card.View(248+slot))));
                throw new AssertionError("Restore allowed with app page "+slot);
            } catch (IllegalArgumentException expected) {}
        }
        restore.checkPages(new CardList(true,List.of(new Card.Widgets(List.of(new CardWidget(93,0))))));
        try(var prefix=Files.newInputStream(assets.resolve("wp2-restore.bin"))) {
            if (!Arrays.equals(restore.assemble(prefix,new ByteArrayInputStream(image)),
                Files.readAllBytes(Path.of(args[1])))) throw new AssertionError("Stock mismatch");
        }
        System.out.println("Studio OTA validation, 24 restore guards and exact original image passed");
    }
}
