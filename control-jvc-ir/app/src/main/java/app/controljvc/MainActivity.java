package app.controljvc;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {

    static final String[][] FUNCS = {
        {"POWER", "Encender / Apagar"}, {"VOLUP", "Volumen +"}, {"VOLDN", "Volumen -"},
        {"MUTE", "Silencio"}, {"CHUP", "Canal +"}, {"CHDN", "Canal -"},
        {"MENU", "Menu"}, {"INPUT", "Entrada TV/AV"}, {"OK", "OK"},
        {"UP", "Arriba"}, {"DOWN", "Abajo"}, {"LEFT", "Izquierda"}, {"RIGHT", "Derecha"},
        {"EXIT", "Salir"},
        {"N0", "0"}, {"N1", "1"}, {"N2", "2"}, {"N3", "3"}, {"N4", "4"},
        {"N5", "5"}, {"N6", "6"}, {"N7", "7"}, {"N8", "8"}, {"N9", "9"}
    };

    static final String[][] LAYOUT = {
        {"POWER", "MUTE", "INPUT"},
        {"VOLUP", "UP", "CHUP"},
        {"LEFT", "OK", "RIGHT"},
        {"VOLDN", "DOWN", "CHDN"},
        {"MENU", null, "EXIT"},
        {"N1", "N2", "N3"},
        {"N4", "N5", "N6"},
        {"N7", "N8", "N9"},
        {null, "N0", null}
    };

    static final Map<String, String> LABELS = new HashMap<>();
    static {
        LABELS.put("POWER", "ENCENDER");
        LABELS.put("MUTE", "SILENCIO");
        LABELS.put("INPUT", "TV/AV");
        LABELS.put("VOLUP", "VOL +");
        LABELS.put("VOLDN", "VOL -");
        LABELS.put("CHUP", "CANAL +");
        LABELS.put("CHDN", "CANAL -");
        LABELS.put("UP", "\u25B2");
        LABELS.put("DOWN", "\u25BC");
        LABELS.put("LEFT", "\u25C4");
        LABELS.put("RIGHT", "\u25BA");
        LABELS.put("OK", "OK");
        LABELS.put("MENU", "MENU");
        LABELS.put("EXIT", "SALIR");
        for (int i = 0; i <= 9; i++) LABELS.put("N" + i, String.valueOf(i));
    }

    ConsumerIrManager ir;
    SharedPreferences prefs;
    final Handler handler = new Handler(Looper.getMainLooper());
    final Map<String, Button> remoteButtons = new HashMap<>();

    View remoteView;
    View searchView;

    Spinner protoSpinner;
    Spinner funcSpinner;
    EditText addrEt;
    EditText cmdEt;
    EditText limitEt;
    TextView status;
    TextView speedLabel;
    SeekBar speedBar;
    CheckBox sweepAll;
    Button autoBtn;

    boolean auto = false;
    int intervalMs = 300;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        prefs = getSharedPreferences("codes", MODE_PRIVATE);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF101418);
        root.setPadding(dp(10), dp(24), dp(10), dp(10));

        TextView banner = new TextView(this);
        banner.setTextSize(13);
        banner.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (ir != null && ir.hasIrEmitter()) {
            banner.setText("Emisor infrarrojo detectado" + freqInfo() + ". Apunta la parte de arriba del celular a la TV.");
            banner.setTextColor(0xFF9EE6B0);
        } else {
            banner.setText("Este celular NO tiene emisor infrarrojo. La app no podra controlar la TV.");
            banner.setTextColor(0xFFFF8A80);
        }
        root.addView(banner);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        Button tabRemote = button("CONTROL", 0xFF2D6A4F);
        Button tabSearch = button("BUSCAR CODIGO", 0xFF3A506B);
        tabs.addView(tabRemote, weight(1, 0));
        tabs.addView(tabSearch, weight(1, 0));
        root.addView(tabs);

        FrameLayout content = new FrameLayout(this);
        remoteView = buildRemote();
        searchView = buildSearch();
        content.addView(remoteView);
        content.addView(searchView);
        searchView.setVisibility(View.GONE);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1f));

        tabRemote.setOnClickListener(v -> { stopAuto(false); remoteView.setVisibility(View.VISIBLE); searchView.setVisibility(View.GONE); });
        tabSearch.setOnClickListener(v -> { remoteView.setVisibility(View.GONE); searchView.setVisibility(View.VISIBLE); });

        setContentView(root);
        refreshRemoteColors();
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopAuto(false);
    }

    View buildRemote() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(8), 0, dp(8));

        TextView hint = new TextView(this);
        hint.setText("Verde = tiene codigo guardado. Gris = sin codigo: ve a BUSCAR CODIGO. Mantener pulsado muestra el codigo.");
        hint.setTextColor(0xFFB0BEC5);
        hint.setTextSize(12);
        hint.setPadding(dp(6), 0, dp(6), dp(8));
        col.addView(hint);

        for (String[] row : LAYOUT) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            for (String key : row) {
                if (key == null) {
                    View blank = new View(this);
                    r.addView(blank, weight(1, 6));
                    continue;
                }
                Button b = button(LABELS.get(key), 0xFF455A64);
                b.setTextSize(key.startsWith("N") ? 22 : 15);
                final String k = key;
                b.setOnClickListener(v -> pressRemote(k));
                b.setOnLongClickListener(v -> {
                    String s = prefs.getString(k, null);
                    toast(s == null ? "Sin codigo guardado" : "Codigo: " + s.replace(':', ' '));
                    return true;
                });
                remoteButtons.put(key, b);
                LinearLayout.LayoutParams lp = weight(1, 6);
                lp.height = dp(key.startsWith("N") ? 54 : 62);
                r.addView(b, lp);
            }
            col.addView(r);
        }
        sv.addView(col);
        return sv;
    }

    View buildSearch() {
        ScrollView sv = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(4), dp(8), dp(4), dp(16));

        TextView help = text(
            "Como funciona:\n"
          + "1) Con la TV en espera (lucecita roja), pulsa INICIAR BUSQUEDA.\n"
          + "2) La app prueba codigos uno tras otro apuntando a la TV.\n"
          + "3) Cuando la TV reaccione (se prende, cambia el volumen o sale un menu), pulsa DETENER.\n"
          + "4) Usa ANTERIOR / ENVIAR hasta encontrar el codigo exacto que reacciona.\n"
          + "5) Elige que boton es y pulsa GUARDAR. Repite para cada boton.", 13, 0xFFCFD8DC);
        col.addView(help);

        Button emitTest = button("PRUEBA DEL EMISOR (4 segundos)", 0xFF8D6E63);
        emitTest.setOnClickListener(v -> emitterTest());
        LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(-1, dp(52));
        etlp.setMargins(0, dp(6), 0, dp(6));
        col.addView(emitTest, etlp);
        col.addView(text("Para ver si emite: mira el borde de arriba de tu celular con la camara FRONTAL (selfie) de otro celular, a 10 cm. Debes ver un destello morado o blanco parpadeando.", 12, 0xFFB0BEC5));

        col.addView(text("Protocolo", 13, 0xFF90A4AE));
        protoSpinner = new Spinner(this);
        protoSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, IrProtocols.NAMES));
        col.addView(protoSpinner);

        LinearLayout fields = new LinearLayout(this);
        fields.setOrientation(LinearLayout.HORIZONTAL);
        addrEt = number("0");
        cmdEt = number("0");
        LinearLayout a = labeled("Direccion", addrEt);
        LinearLayout c = labeled("Comando", cmdEt);
        fields.addView(a, weight(1, 4));
        fields.addView(c, weight(1, 4));
        col.addView(fields);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        Button prev = button("\u25C4 ANTERIOR", 0xFF3A506B);
        Button send = button("ENVIAR", 0xFF8D6E63);
        Button next = button("SIGUIENTE \u25BA", 0xFF3A506B);
        nav.addView(prev, weight(1, 4));
        nav.addView(send, weight(1, 4));
        nav.addView(next, weight(1, 4));
        col.addView(nav);
        prev.setOnClickListener(v -> { stopAuto(false); step(-1); sendCurrent(); });
        next.setOnClickListener(v -> { stopAuto(false); step(1); sendCurrent(); });
        send.setOnClickListener(v -> { stopAuto(false); sendCurrent(); });

        sweepAll = new CheckBox(this);
        sweepAll.setText("Probar tambien otras direcciones y protocolos");
        sweepAll.setTextColor(0xFFCFD8DC);
        sweepAll.setChecked(true);
        col.addView(sweepAll);

        speedLabel = text("Velocidad: " + intervalMs + " ms por codigo", 13, 0xFF90A4AE);
        col.addView(speedLabel);
        speedBar = new SeekBar(this);
        speedBar.setMax(20);
        speedBar.setProgress((intervalMs - 150) / 50);
        speedBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                intervalMs = 150 + p * 50;
                speedLabel.setText("Velocidad: " + intervalMs + " ms por codigo");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        col.addView(speedBar);

        limitEt = number("127");
        LinearLayout skipRow = new LinearLayout(this);
        skipRow.setOrientation(LinearLayout.HORIZONTAL);
        skipRow.addView(labeled("Comando maximo (0 a este)", limitEt), weight(1, 4));
        Button skipAddr = button("SALTAR\nDIRECCION \u25B6|", 0xFF3A506B);
        Button skipProto = button("SALTAR\nPROTOCOLO \u25B6\u25B6|", 0xFF3A506B);
        skipRow.addView(skipAddr, weight(1, 4));
        skipRow.addView(skipProto, weight(1, 4));
        col.addView(skipRow);
        skipAddr.setOnClickListener(v -> { cmdEt.setText(String.valueOf(cmdLimit())); if (!auto) { advance(); sendCurrent(); } });
        skipProto.setOnClickListener(v -> skipProtocol());

        autoBtn = button("\u25B6 INICIAR BUSQUEDA", 0xFF2D6A4F);
        autoBtn.setOnClickListener(v -> { if (auto) stopAuto(true); else startAuto(); });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, dp(58));
        alp.setMargins(0, dp(8), 0, dp(8));
        col.addView(autoBtn, alp);

        status = text("Listo.", 14, 0xFFFFE082);
        col.addView(status);

        col.addView(text("Guardar el codigo actual como:", 13, 0xFF90A4AE));
        String[] names = new String[FUNCS.length];
        for (int i = 0; i < FUNCS.length; i++) names[i] = FUNCS[i][1];
        funcSpinner = new Spinner(this);
        funcSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
        col.addView(funcSpinner);
        Button save = button("GUARDAR ESTE CODIGO", 0xFF2D6A4F);
        save.setOnClickListener(v -> saveCurrent());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, dp(54));
        slp.setMargins(0, dp(6), 0, dp(6));
        col.addView(save, slp);

        Button clear = button("BORRAR TODOS LOS CODIGOS", 0xFF7B2D2D);
        clear.setOnClickListener(v -> { prefs.edit().clear().apply(); refreshRemoteColors(); toast("Codigos borrados"); });
        col.addView(clear, new LinearLayout.LayoutParams(-1, dp(48)));

        sv.addView(col);
        return sv;
    }

    String freqInfo() {
        try {
            ConsumerIrManager.CarrierFrequencyRange[] r = ir.getCarrierFrequencies();
            if (r == null || r.length == 0) return "";
            StringBuilder sb = new StringBuilder(" (");
            for (int i = 0; i < r.length; i++) {
                if (i > 0) sb.append(", ");
                sb.append(r[i].getMinFrequency() / 1000).append("-").append(r[i].getMaxFrequency() / 1000).append(" kHz");
            }
            return sb.append(")").toString();
        } catch (Exception e) {
            return "";
        }
    }

    int nearestCarrier(int wanted) {
        try {
            ConsumerIrManager.CarrierFrequencyRange[] r = ir.getCarrierFrequencies();
            if (r == null || r.length == 0) return wanted;
            int best = wanted;
            int bestDist = Integer.MAX_VALUE;
            for (ConsumerIrManager.CarrierFrequencyRange x : r) {
                int f = Math.max(x.getMinFrequency(), Math.min(x.getMaxFrequency(), wanted));
                int d = Math.abs(f - wanted);
                if (d < bestDist) { bestDist = d; best = f; }
            }
            return best;
        } catch (Exception e) {
            return wanted;
        }
    }

    String proto() { return IrProtocols.NAMES[protoSpinner.getSelectedItemPosition()]; }

    int readInt(EditText e, int max) {
        try {
            int v = Integer.parseInt(e.getText().toString().trim());
            return Math.max(0, Math.min(max, v));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    int addr() { return readInt(addrEt, IrProtocols.maxAddr(proto())); }
    int cmd() { return readInt(cmdEt, IrProtocols.maxCmd(proto())); }

    void step(int d) {
        int max = IrProtocols.maxCmd(proto());
        int c = cmd() + d;
        if (c < 0) c = max;
        if (c > max) c = 0;
        cmdEt.setText(String.valueOf(c));
    }

    boolean transmit(String p, int a, int c) {
        if (ir == null || !ir.hasIrEmitter()) {
            toast("Este celular no tiene emisor infrarrojo");
            return false;
        }
        try {
            ir.transmit(nearestCarrier(IrProtocols.carrier(p)), IrProtocols.encode(p, a, c));
            return true;
        } catch (Exception e) {
            toast("Error al enviar: " + e.getMessage());
            return false;
        }
    }

    void sendCurrent() {
        String p = proto();
        int a = addr(), c = cmd();
        if (transmit(p, a, c)) {
            status.setText("Enviado: " + p + "  direccion " + a + "  comando " + c + " (max " + IrProtocols.maxCmd(p) + ")");
        }
    }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!auto) return;
            sendCurrent();
            if (!advance()) return;
            handler.postDelayed(this, intervalMs);
        }
    };

    void startAuto() {
        auto = true;
        autoBtn.setText("\u25A0 DETENER (la TV reacciono)");
        autoBtn.setBackground(rounded(0xFFB23B3B, dp(12)));
        handler.post(tick);
    }

    void stopAuto(boolean stepBack) {
        if (!auto) return;
        auto = false;
        handler.removeCallbacks(tick);
        if (autoBtn != null) {
            autoBtn.setText("\u25B6 INICIAR BUSQUEDA");
            autoBtn.setBackground(rounded(0xFF2D6A4F, dp(12)));
        }
        if (stepBack) {
            int back = 1 + (int) Math.ceil(1200.0 / intervalMs);
            for (int i = 0; i < back; i++) step(-1);
            status.setText("Detenido. Retrocedi " + back + " codigos. Pulsa ENVIAR / SIGUIENTE para encontrar el exacto.");
        }
    }

    boolean advance() {
        String p = proto();
        int max = cmdLimit();
        int c = cmd() + 1;
        if (c <= max) {
            cmdEt.setText(String.valueOf(c));
            return true;
        }
        cmdEt.setText("0");
        if (!sweepAll.isChecked()) {
            stopAuto(false);
            status.setText("Termino el barrido de esta direccion sin respuesta.");
            return false;
        }
        int pi = protoSpinner.getSelectedItemPosition();
        int[] list = IrProtocols.COMMON_ADDR[pi];
        int cur = addr();
        int idx = -1;
        for (int i = 0; i < list.length; i++) if (list[i] == cur) { idx = i; break; }
        if (idx >= 0 && idx + 1 < list.length) {
            addrEt.setText(String.valueOf(list[idx + 1]));
            return true;
        }
        if (idx < 0) {
            addrEt.setText(String.valueOf(list[0]));
            return true;
        }
        int np = pi + 1;
        if (np >= IrProtocols.NAMES.length) {
            stopAuto(false);
            status.setText("Se probaron todos los protocolos y direcciones comunes sin respuesta.");
            return false;
        }
        protoSpinner.setSelection(np);
        addrEt.setText(String.valueOf(IrProtocols.COMMON_ADDR[np][0]));
        return true;
    }

    int emitCount = 0;

    void emitterTest() {
        if (ir == null || !ir.hasIrEmitter()) {
            toast("Este celular no tiene emisor infrarrojo");
            return;
        }
        stopAuto(false);
        emitCount = 0;
        status.setText("Emitiendo luz infrarroja de prueba... mira con la camara frontal de otro celular.");
        handler.post(new Runnable() {
            @Override public void run() {
                if (emitCount >= 40) {
                    status.setText("Prueba terminada. Si viste destellos, el emisor funciona.");
                    return;
                }
                emitCount++;
                try {
                    ir.transmit(nearestCarrier(38000), new int[]{60000, 40000});
                } catch (Exception e) {
                    status.setText("Error al emitir: " + e.getMessage());
                    return;
                }
                handler.postDelayed(this, 100);
            }
        });
    }

    int cmdLimit() {
        return Math.max(1, Math.min(IrProtocols.maxCmd(proto()), readInt(limitEt, 255)));
    }

    void skipProtocol() {
        int np = protoSpinner.getSelectedItemPosition() + 1;
        if (np >= IrProtocols.NAMES.length) {
            toast("Ya es el ultimo protocolo");
            return;
        }
        protoSpinner.setSelection(np);
        addrEt.setText(String.valueOf(IrProtocols.COMMON_ADDR[np][0]));
        cmdEt.setText("0");
        status.setText("Saltado a " + IrProtocols.NAMES[np] + ", direccion " + IrProtocols.COMMON_ADDR[np][0] + ".");
    }

    void saveCurrent() {
        int fi = funcSpinner.getSelectedItemPosition();
        String key = FUNCS[fi][0];
        String value = proto() + ":" + addr() + ":" + cmd();
        prefs.edit().putString(key, value).apply();
        refreshRemoteColors();
        toast("Guardado: " + FUNCS[fi][1] + " = " + value.replace(':', ' '));
    }

    void pressRemote(String key) {
        String s = prefs.getString(key, null);
        if (s == null) {
            toast("Sin codigo. Ve a BUSCAR CODIGO y guardalo.");
            return;
        }
        String[] parts = s.split(":");
        transmit(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    void refreshRemoteColors() {
        for (Map.Entry<String, Button> e : remoteButtons.entrySet()) {
            boolean has = prefs.getString(e.getKey(), null) != null;
            int color = has ? (e.getKey().equals("POWER") ? 0xFFC62828 : 0xFF2D6A4F) : 0xFF455A64;
            e.getValue().setBackground(rounded(color, dp(12)));
        }
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    Button button(String t, int color) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(rounded(color, dp(12)));
        return b;
    }

    TextView text(String t, int size, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setPadding(dp(4), dp(6), dp(4), dp(4));
        return v;
    }

    EditText number(String init) {
        EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setText(init);
        e.setTextColor(Color.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setSelectAllOnFocus(true);
        return e;
    }

    LinearLayout labeled(String label, View field) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.addView(text(label, 12, 0xFF90A4AE));
        l.addView(field);
        return l;
    }

    LinearLayout.LayoutParams weight(float w, int marginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, w);
        lp.setMargins(dp(marginDp), dp(marginDp), dp(marginDp), dp(marginDp));
        return lp;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
