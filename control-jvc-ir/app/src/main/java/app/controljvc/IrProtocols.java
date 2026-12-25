package app.controljvc;

import java.util.ArrayList;
import java.util.List;

final class IrProtocols {
    static final String[] NAMES = {"JVC", "NEC", "Samsung", "Sony12", "RC5"};

    static final int[][] COMMON_ADDR = {
        {3, 1, 2, 4, 5, 6, 7, 8, 0, 9, 10, 11, 12, 16, 17, 32, 64, 128},
        {0, 4, 1, 2, 8, 16, 32, 64, 128, 3, 5, 6, 7, 10, 12, 20, 24, 28, 40, 48, 127},
        {7, 0, 1, 2, 4, 8, 16, 32},
        {1, 0, 2, 3, 4, 16},
        {0, 1, 2, 3, 5, 16}
    };

    private IrProtocols() {}

    static int carrier(String p) {
        switch (p) {
            case "Sony12": return 40000;
            case "RC5": return 36000;
            default: return 38000;
        }
    }

    static int maxAddr(String p) {
        switch (p) {
            case "Sony12":
            case "RC5": return 31;
            default: return 255;
        }
    }

    static int maxCmd(String p) {
        switch (p) {
            case "Sony12": return 127;
            case "RC5": return 63;
            default: return 255;
        }
    }

    static int[] encode(String p, int addr, int cmd) {
        List<Integer> l = new ArrayList<>();
        switch (p) {
            case "JVC":
                l.add(8400); l.add(4200);
                bytesLsb(l, new int[]{addr & 255, cmd & 255}, 525, 1575, 525);
                l.add(525);
                break;
            case "Samsung":
                l.add(4500); l.add(4500);
                bytesLsb(l, new int[]{addr & 255, addr & 255, cmd & 255, (~cmd) & 255}, 560, 1690, 560);
                l.add(560);
                break;
            case "Sony12":
                for (int i = 0; i < 3; i++) {
                    int start = l.size();
                    l.add(2400); l.add(600);
                    for (int b = 0; b < 7; b++) { l.add(((cmd >> b) & 1) == 1 ? 1200 : 600); l.add(600); }
                    for (int b = 0; b < 5; b++) { l.add(((addr >> b) & 1) == 1 ? 1200 : 600); l.add(600); }
                    int dur = 0;
                    for (int j = start; j < l.size(); j++) dur += l.get(j);
                    if (i < 2) {
                        l.set(l.size() - 1, l.get(l.size() - 1) + Math.max(0, 45000 - dur));
                    } else {
                        l.remove(l.size() - 1);
                    }
                }
                break;
            case "RC5":
                return rc5(addr, cmd);
            case "NEC":
            default:
                l.add(9000); l.add(4500);
                bytesLsb(l, new int[]{addr & 255, (~addr) & 255, cmd & 255, (~cmd) & 255}, 560, 1690, 560);
                l.add(560);
                break;
        }
        if (l.size() % 2 == 1) l.add(40000);
        return toArray(l);
    }

    private static void bytesLsb(List<Integer> l, int[] bytes, int mark, int oneSpace, int zeroSpace) {
        for (int b : bytes) {
            for (int i = 0; i < 8; i++) {
                l.add(mark);
                l.add(((b >> i) & 1) == 1 ? oneSpace : zeroSpace);
            }
        }
    }

    private static int[] rc5(int addr, int cmd) {
        List<Boolean> bits = new ArrayList<>();
        bits.add(true);
        bits.add(((cmd >> 6) & 1) == 0);
        bits.add(false);
        for (int i = 4; i >= 0; i--) bits.add(((addr >> i) & 1) == 1);
        for (int i = 5; i >= 0; i--) bits.add(((cmd >> i) & 1) == 1);
        List<Boolean> slots = new ArrayList<>();
        for (boolean b : bits) {
            slots.add(!b);
            slots.add(b);
        }
        List<Integer> l = new ArrayList<>();
        int i = 0;
        while (i < slots.size() && !slots.get(i)) i++;
        while (i < slots.size()) {
            boolean level = slots.get(i);
            int n = 0;
            while (i < slots.size() && slots.get(i) == level) { n++; i++; }
            l.add(n * 889);
        }
        if (l.size() % 2 == 1) l.add(40000);
        return toArray(l);
    }

    private static int[] toArray(List<Integer> l) {
        int[] a = new int[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i);
        return a;
    }
}
