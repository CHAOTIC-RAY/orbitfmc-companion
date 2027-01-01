import tools.fmc.companion.*;
import tools.fmc.companion.wire.*;
import java.util.*;
class PickerCheck {
    public static void main(String[] args) {
        var m = WidgetsModel.INSTANCE;
        m.show(new CardList(true, List.of()));
        m.placeNative(90);
        m.placeNative(90);
        m.placeNative(0xDEAD);
        m.placeApp(2);
        m.placeNative(206);
        m.step(2,false);
        var expected = new CardList(true,List.of(new Card.View(90),new Card.View(206),new Card.View(250)));
        if (!m.getDraft().equals(expected)) throw new AssertionError(m.getDraft());
        for(int n:new int[]{121,28,129,233,97}) m.placeNative(n);
        if(m.getCards().size()!=7 || m.getHasRoom() || m.getCards().contains(new Card.View(97))) throw new AssertionError();
        m.remove(new Spot(1,null),w->false);
        if(m.getCards().size()!=6 || !m.getHasRoom()) throw new AssertionError();
        m.undo();
        if(m.getChanged() || !m.getCards().isEmpty()) throw new AssertionError();
        System.out.println("Passed direct picker duplicate, invalid, mixed add, reorder, cap, delete, wrap and undo checks");
    }
}
