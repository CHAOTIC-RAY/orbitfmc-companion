import java.util.*;
import tools.fmc.companion.wire.*;

class PageCheck {
    public static void main(String[] args) {
        var format = CardFormat.PRO2;
        if (format.getShown()!=7) throw new AssertionError("WP2 display limit");
        int count = 0;
        for (int first = 0; first < 24; first++) {
            for (int second = 0; second < 24; second++) {
                if (first == second) continue;
                for (boolean wrap : new boolean[]{false,true}) {
                    var list = new CardList(wrap, List.of(new Card.View(248+first),
                        new Card.View(248+second), new Card.Widgets(List.of(new CardWidget(93,0)))));
                    var packet = format.encode(list);
                    if (!format.decode(packet).equals(list) || packet[3]!=2 || packet[6]!=2 ||
                        ((packet[4]&255) + 256*packet[5])!=248+first ||
                        ((packet[7]&255) + 256*packet[8])!=248+second)
                        throw new AssertionError(list);
                    count++;
                }
            }
        }
        System.out.println("Passed "+count+" ordered pairs with stock widget and wrap on/off");
    }
}
