import tools.fmc.companion.StockRestore;
import tools.fmc.companion.wire.*;
import java.util.*;

class NativeCheck {
    public static void main(String[] args) {
        int[] ids = {90,206,129,97,205,121,106,232,178,115,155,125,124,233,28,140,144};
        int checked=0;
        for (int id:ids) {
            var stock = new Card.View(id);
            try {
                StockRestore.INSTANCE.checkPages(new CardList(false,List.of(stock)));
                throw new AssertionError("Unclean restore with "+id);
            } catch (IllegalArgumentException expected) {}
            for(int slot=0; slot<24; slot++) {
                for(int at=0; at<7; at++) {
                    List<Card> pages=new ArrayList<>();
                    pages.add(new Card.View(248+slot));
                    for(int j=0; j<5; j++) pages.add(new Card.Widgets(List.of(new CardWidget(93,j))));
                    pages.add(at,stock);
                    for(boolean wrap:new boolean[]{false,true}){
                        var layout=new CardList(wrap,pages);
                        var fmt=CardFormat.PRO2;
                        if (!layout.equals(fmt.decode(fmt.encode(layout)))) throw new AssertionError(layout);
                        checked++;
                    }
                }
            }
        }
        System.out.println("Passed "+checked+" stock and installed app layouts and "+ids.length+" stock restore guards");
    }
}
