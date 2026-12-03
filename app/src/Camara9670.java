import java.io.OutputStream;
import javax.microedition.io.Connector;
import javax.microedition.io.file.FileConnection;
import javax.microedition.media.Manager;
import javax.microedition.media.Player;
import javax.microedition.media.control.VideoControl;
import net.rim.device.api.media.MediaActionHandler;
import net.rim.device.api.system.AccelerometerSensor;
import net.rim.device.api.system.Alert;
import net.rim.device.api.system.Bitmap;
import net.rim.device.api.system.LED;
import net.rim.device.api.system.EventLogger;
import net.rim.device.api.system.Sensor;
import net.rim.device.api.system.SensorListener;
import net.rim.device.api.ui.Color;
import net.rim.device.api.ui.Field;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.Keypad;
import net.rim.device.api.ui.UiApplication;
import net.rim.device.api.ui.component.LabelField;
import net.rim.device.api.ui.container.FullScreen;

// Camara 9670: toma fotos con la tapa cerrada y las muestra en la pantalla externa.
// Dispara con el boton de la derecha. Abre y cierra la tapa para tomar otra.
// Solo APIs publicas, sin firma. Todo lo logramos juntos. :)
public class Camara9670 extends UiApplication implements SensorListener, MediaActionHandler {
  static final String DIR = "file:///store/home/user/pictures/";
  static final long GUID = 0x9670CA3E5E5A0010L;
  Player pl; VideoControl vc; Field visor; P p; int fotos; boolean ocupado;
  String encSel;   // encoding chico elegido para que la foto salga rapido; null = resolucion por defecto
  public static void main(String[] a) { new Camara9670().enterEventDispatcher(); }
  Camara9670() {
    EventLogger.register(GUID, "Camara9670", EventLogger.VIEWER_STRING);
    setForSecondaryDisplay(true);
    p = new P(); pushScreen(p);
    Sensor.addListener(this, this, Sensor.FLIP);
    try { if (AccelerometerSensor.isSupported()) acel = AccelerometerSensor.openOrientationDataChannel(this); } catch (Throwable t) { log("acel " + t); }
    log("acelerometro=" + (acel != null));
    // El reloj del sistema tambien dibuja afuera: repintar cada 500 ms, como Sonda8.
    new Thread() { public void run() {
      while (true) {
        try { Thread.sleep(500); } catch (InterruptedException e) { }
        int q = posicion();
        if (q != pos) { pos = q; if (crudo != null) dibujar(); }
        invokeLater(new Runnable() { public void run() { p.invalidate(); } });
      }
    } }.start();
    addMediaActionHandler(this);
    estado("Preparando camara...");
    new Thread() { public void run() {
      try { abrir(); estado("Cierra la tapa y pulsa el boton"); }
      catch (Throwable t) { estado("Error: " + t); log("inicio " + t); }
    } }.start();
  }
  void abrir() throws Exception {
    pl = Manager.createPlayer("capture://video");
    pl.realize();
    vc = (VideoControl) pl.getControl("VideoControl");
    final Field f = (Field) vc.initDisplayMode(VideoControl.USE_GUI_PRIMITIVE, "net.rim.device.api.ui.Field");
    visor = f;
    invokeAndWait(new Runnable() { public void run() { p.insert(f, 0); } });
    pl.start(); vc.setVisible(true);
    if (encSel == null) encSel = elegirEncoding();
    log("camara lista estado=" + pl.getState() + " enc=" + encSel);
  }
  // Elige el tamanio de foto mas pequenio que soporte la camara: capturar menos pixeles es mucho mas rapido.
  String elegirEncoding() {
    try {
      String lista = System.getProperty("video.snapshot.encodings");
      if (lista == null) return null;
      String mejor = null; long area = Long.MAX_VALUE;
      String[] parts = split(lista, ' ');
      for (int i = 0; i < parts.length; i++) {
        String e = parts[i];
        int w = valor(e, "width"), h = valor(e, "height");
        if (w <= 0 || h <= 0) continue;
        long a = (long) w * h;
        if (a < area) { area = a; mejor = e; }
      }
      return mejor;
    } catch (Throwable t) { log("encoding " + t); return null; }
  }
  static int valor(String e, String clave) {
    int i = e.indexOf(clave + "=");
    if (i < 0) return -1;
    i += clave.length() + 1; int j = i;
    while (j < e.length() && e.charAt(j) >= '0' && e.charAt(j) <= '9') j++;
    try { return Integer.parseInt(e.substring(i, j)); } catch (Throwable t) { return -1; }
  }
  static String[] split(String s, char c) {
    java.util.Vector v = new java.util.Vector(); int i = 0;
    for (int j = 0; j < s.length(); j++) if (s.charAt(j) == c) { if (j > i) v.addElement(s.substring(i, j)); i = j + 1; }
    if (i < s.length()) v.addElement(s.substring(i));
    String[] r = new String[v.size()]; v.copyInto(r); return r;
  }
  void cerrar() {
    try { pl.stop(); } catch (Throwable t) { }
    try { pl.close(); } catch (Throwable t) { }
    final Field f = visor;
    if (f != null) invokeAndWait(new Runnable() { public void run() { p.delete(f); } });
    visor = null;
  }
  void disparar() {
    if (ocupado) { log("ocupado"); return; }
    ocupado = true;
    estado("Tomando foto...");
    new Thread() { public void run() {
      try {
        byte[] b = null;
        try { b = vc.getSnapshot(encSel); } catch (Throwable t) { log("snap enc " + t); }
        if (b == null && encSel != null) b = vc.getSnapshot(null);   // si el tamanio chico falla, resolucion por defecto
        if (b == null) {
          estado("No se pudo. Abre la tapa y cierra");
          log("snapshot nula tapa=" + Sensor.getState(Sensor.FLIP));
        } else {
          avisarFoto();
          fotos++;
          String nom = "foto9670_" + System.currentTimeMillis() + ".jpg";
          escribir(nom, b);
          mostrar(b);
          estado("Foto " + fotos + " guardada  (" + (b.length / 1024) + " KB)");
          log("FOTO " + fotos + " bytes=" + b.length + " tapa=" + Sensor.getState(Sensor.FLIP));
        }
      } catch (Throwable t) { estado("Error al tomar: " + t); log("disparar " + t); }
      ocupado = false;
    } }.start();
  }
  // La foto se gira segun como sostienes el telefono (acelerometro) y se ajusta a la pantalla.
  // giro: cuartos de vuelta en sentido horario. Volumen arriba/abajo corrige y se recuerda por posicion.
  AccelerometerSensor.Channel acel;
  int[] giroPorPos = { 1, 2, 2, 3, 1, 1, 1 };   // TOP, LEFT, RIGHT, BOTTOM, FRONT, BACK, desconocida
  int pos = 0;
  int[] crudo; int cw, ch;
  int posicion() {
    try {
      if (acel == null) return pos;
      int o = acel.getOrientation();
      if (o == AccelerometerSensor.ORIENTATION_TOP_UP) return 0;
      if (o == AccelerometerSensor.ORIENTATION_LEFT_UP) return 1;
      if (o == AccelerometerSensor.ORIENTATION_RIGHT_UP) return 2;
      if (o == AccelerometerSensor.ORIENTATION_BOTTOM_UP) return 3;
      return pos;   // de frente, de espaldas o desconocida: conserva la ultima
    } catch (Throwable t) { return pos; }
  }
  void mostrar(byte[] b) {
    try {
      int W = p.getWidth(), H = p.getHeight();
      if (W <= 0 || H <= 0) { W = 240; H = 320; }
      // Si pedimos foto chica, decodificala entera (es barata). Si es la de resolucion por defecto, reducela.
      int esc = (encSel != null) ? 1 : Math.max(1, Math.min(2592 / Math.max(W, H), 1944 / Math.min(W, H)));
      Bitmap src = Bitmap.createBitmapFromBytes(b, 0, b.length, esc);
      int sw = src.getWidth(), sh = src.getHeight();
      int[] in = new int[sw * sh];
      src.getARGB(in, 0, sw, 0, 0, sw, sh);
      synchronized (this) { crudo = in; cw = sw; ch = sh; }
      pos = posicion();
      log("foto origen=" + sw + "x" + sh + " escala=" + esc);
      dibujar();
    } catch (Throwable t) { log("mostrar " + t); }
  }
  synchronized void dibujar() {
    if (crudo == null) return;
    int W = p.getWidth(), H = p.getHeight();
    if (W <= 0 || H <= 0) { W = 240; H = 320; }
    int g = ((giroPorPos[pos] % 4) + 4) % 4;
    int sw = cw, sh = ch;
    int rw = (g % 2 == 1) ? sh : sw, rh = (g % 2 == 1) ? sw : sh;   // medidas ya girada
    int dw = W, dh = rh * W / rw;
    if (dh > H) { dh = H; dw = rw * H / rh; }
    int[] out = new int[dw * dh];
    for (int y = 0; y < dh; y++) {
      int ry = y * rh / dh;
      for (int x = 0; x < dw; x++) {
        int rx = x * rw / dw, sx, sy;
        if (g == 0) { sx = rx; sy = ry; }
        else if (g == 1) { sx = ry; sy = sh - 1 - rx; }
        else if (g == 2) { sx = sw - 1 - rx; sy = sh - 1 - ry; }
        else { sx = sw - 1 - ry; sy = rx; }
        out[y * dw + x] = crudo[sy * sw + sx];
      }
    }
    final Bitmap m = new Bitmap(dw, dh);
    m.setARGB(out, 0, dw, 0, 0, dw, dh);
    log("dibujo posicion=" + pos + " giro=" + g + " pantalla=" + W + "x" + H + " foto=" + dw + "x" + dh);
    invokeLater(new Runnable() { public void run() { p.foto = m; p.invalidate(); } });
  }
  // Aviso al capturar: vibracion corta, un clic del zumbador y un destello del LED. Cada uno solo si existe.
  void avisarFoto() {
    try { if (Alert.isVibrateSupported()) Alert.startVibrate(120); } catch (Throwable t) { }
    try { if (Alert.isBuzzerSupported()) Alert.startBuzzer(new short[] { 2200, 45 }, 1); } catch (Throwable t) { }
    try {
      if (LED.isSupported(LED.LED_TYPE_STATUS)) {
        LED.setState(LED.LED_TYPE_STATUS, LED.STATE_ON);
        new Thread() { public void run() {
          try { Thread.sleep(400); } catch (Throwable x) { }
          try { LED.setState(LED.LED_TYPE_STATUS, LED.STATE_OFF); } catch (Throwable x) { }
        } }.start();
      }
    } catch (Throwable t) { }
  }
  void corregir(final int d) {
    new Thread() { public void run() { giroPorPos[pos] = (giroPorPos[pos] + d + 4) % 4; dibujar(); } }.start();
  }
  void escribir(String nom, byte[] b) throws Exception {
    FileConnection c = (FileConnection) Connector.open(DIR + nom);
    try { c.create(); OutputStream o = c.openOutputStream(); o.write(b); o.close(); } finally { c.close(); }
  }
  // Al abrir la tapa, la camara se reinicia para poder tomar otra foto al cerrar.
  public void onSensorUpdate(int id, int estadoSensor) {
    if (estadoSensor == Sensor.STATE_FLIP_OPEN) {
      new Thread() { public void run() {
        try {
          for (int i = 0; i < 50 && ocupado; i++) Thread.sleep(200);
          if (Sensor.getState(Sensor.FLIP) != Sensor.STATE_FLIP_OPEN) return;
          ocupado = true;
          cerrar(); Thread.sleep(800); abrir();
          estado("Lista. Cierra la tapa y pulsa el boton");
        } catch (Throwable t) { log("rearme " + t); }
        ocupado = false;
      } }.start();
    }
  }
  public boolean mediaAction(int accion, int origen, Object ctx) {
    if (accion == MediaActionHandler.MEDIA_ACTION_PLAYPAUSE_TOGGLE) disparar();
    if (accion == MediaActionHandler.MEDIA_ACTION_VOLUME_UP) corregir(1);
    if (accion == MediaActionHandler.MEDIA_ACTION_VOLUME_DOWN) corregir(-1);
    return true;
  }
  void estado(final String s) { invokeLater(new Runnable() { public void run() { p.txt.setText(s); } }); }
  void log(String s) { EventLogger.logEvent(GUID, ("C9670 " + s).getBytes(), EventLogger.ALWAYS_LOG); }
  final class P extends FullScreen {
    LabelField txt = new LabelField("", LabelField.FIELD_HCENTER) {
      protected void paint(Graphics g) { g.setColor(Color.WHITE); super.paint(g); }
    };
    Bitmap foto;
    P() {
      super(FullScreen.NO_VERTICAL_SCROLL);
      setBackground(net.rim.device.api.ui.decor.BackgroundFactory.createSolidBackground(Color.BLACK));
      txt.setFont(Font.getDefault().derive(Font.BOLD));
      add(txt);
    }
    // La ultima foto se dibuja encima de todo, centrada, con el estado sobre ella.
    protected void paint(Graphics g) {
      super.paint(g);
      Bitmap m = foto;
      if (m == null) return;
      int w = getWidth(), h = getHeight();
      g.setColor(Color.BLACK); g.fillRect(0, 0, w, h);
      g.drawBitmap((w - m.getWidth()) / 2, (h - m.getHeight()) / 2, m.getWidth(), m.getHeight(), m, 0, 0);
      String t = txt.getText();
      Font f = g.getFont(); int y = h - f.getHeight() - 2;
      g.setColor(Color.BLACK); g.drawText(t, 1, y + 1, Graphics.HCENTER, w);
      g.setColor(Color.WHITE); g.drawText(t, 0, y, Graphics.HCENTER, w);
    }
    protected void paintBackground(Graphics g) { g.setColor(Color.BLACK); g.fillRect(0, 0, getWidth(), getHeight()); }
    protected boolean keyDown(int kc, int t) {
      int k = Keypad.key(kc);
      if (k == Keypad.KEY_ESCAPE) { try { acel.close(); } catch (Throwable x) { } cerrar(); System.exit(0); return true; }
      if (k == Keypad.KEY_CONVENIENCE_1 || k == Keypad.KEY_CONVENIENCE_2) { disparar(); return true; }
      return super.keyDown(kc, t);
    }
  }
}
