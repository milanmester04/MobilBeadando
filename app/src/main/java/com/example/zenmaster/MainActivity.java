package com.example.zenmaster;

import android.content.Context;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.Chronometer;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private SensorManager sensorManager;
    private Sensor accelerometer;

    // Felületi elemek
    private RelativeLayout mainLayout;
    private TextView statusText;
    private Chronometer zenTimer;
    private Button startStopButton;
    private ImageView customMenuIcon;

    // Adatbázis és állapot
    private DatabaseHelper dbHelper;
    private boolean isZenModeActive = false;

    // Érzékenység
    private final float MOVEMENT_THRESHOLD = 0.5f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Elemek összekötése az XML-lel
        mainLayout = findViewById(R.id.main_layout);
        statusText = findViewById(R.id.statusText);
        zenTimer = findViewById(R.id.zenTimer);
        startStopButton = findViewById(R.id.startStopButton);
        customMenuIcon = findViewById(R.id.customMenuIcon); // Az új menü ikonunk!

        dbHelper = new DatabaseHelper(this);

        // Szenzor inicializálása (LINEAR_ACCELERATION = gravitáció nélkül!)
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION);
        }

        // Főgomb kattintása
        startStopButton.setOnClickListener(v -> {
            if (!isZenModeActive) {
                startZenMode();
            } else {
                stopZenMode(true); // true = sikeres befejezés (elmentjük)
            }
        });

        // Menü ikon kattintása -> Lebegő menü megnyitása
        customMenuIcon.setOnClickListener(v -> showCustomMenu(v));
    }

    // --- LEBEGŐ MENÜ KEZELÉSE ---
    private void showCustomMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenuInflater().inflate(R.menu.main_menu, popup.getMenu());

        popup.setOnMenuItemClickListener(item -> {
            int id = item.getItemId();
            if (id == R.id.action_success) {
                showDialog("✅ Sikeres Fókuszok", dbHelper.getSessions(true));
                return true;
            } else if (id == R.id.action_failed) {
                showDialog("❌ Megszakítottak", dbHelper.getSessions(false));
                return true;
            } else if (id == R.id.action_clear) {
                dbHelper.clearAllData();
                Toast.makeText(this, "Minden napló törölve!", Toast.LENGTH_SHORT).show();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showDialog(String title, String message) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(title);
        builder.setMessage(message);
        builder.setPositiveButton("OK", null);
        builder.show();
    }

    // --- ZEN MÓD LOGIKA ---
    private void startZenMode() {
        isZenModeActive = true;
        mainLayout.setBackgroundColor(Color.parseColor("#2C3E50")); // Sötétkék
        statusText.setText("Fókuszálás folyamatban...");
        startStopButton.setText("STOP ÉS MENTÉS");

        // Stopper nullázása és indítása
        zenTimer.setBase(SystemClock.elapsedRealtime());
        zenTimer.start();
    }

    private void stopZenMode(boolean isSuccess) {
        isZenModeActive = false;
        zenTimer.stop();
        startStopButton.setText("START ZEN MODE");

        // Eltelt idő kiszámítása másodpercben
        long elapsedMillis = SystemClock.elapsedRealtime() - zenTimer.getBase();
        long seconds = elapsedMillis / 1000;

        if (seconds > 0) {
            // Adatbázisba mentés (A státusszal együtt!)
            dbHelper.insertSession(seconds, isSuccess);

            if (isSuccess) {
                statusText.setText("Szép munka! " + seconds + " mp elmentve.");
                Toast.makeText(this, "Sikeres fókusz mentve!", Toast.LENGTH_SHORT).show();
            } else {
                statusText.setText("Fókusz megszakítva! " + seconds + " mp elmentve.");
                Toast.makeText(this, "Megszakítás mentve!", Toast.LENGTH_SHORT).show();
            }
        } else {
            statusText.setText("Túl rövid volt a fókusz.");
        }


        //3 másodperc várakozás, majd alaphelyzetbe állítás ---
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            // Csak akkor állítjuk vissza, ha közben nem nyomott rá újra a START-ra
            if (!isZenModeActive) {
                zenTimer.setBase(SystemClock.elapsedRealtime()); // Belső számláló nullázása
                zenTimer.setText("00:00"); // Kijelző KIKÉNYSZERÍTETT nullázása!
                mainLayout.setBackgroundColor(Color.parseColor("#2C3E50")); // Eredeti sötétkék háttér
                statusText.setText("Tedd le a telefont vízszintesen!"); // Eredeti szöveg
            }
        }, 3000); // 3000 milliszekundum = 3 másodperc
    }

    private void failZenMode() {
        stopZenMode(false); // false = sikertelen mentés
        mainLayout.setBackgroundColor(Color.parseColor("#C0392B")); // Piros háttér

        //Rezgés indítása (500 milliszekundum) ---
        android.os.Vibrator v = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        // Ellenőrizzük, hogy a telefonban van-e egyáltalán rezgőmotor
        if (v != null && v.hasVibrator()) {
            v.vibrate(500); // 500 ms = fél másodperc
        }
    }

    // --- SZENZOR FIGYELÉSE ---
    @Override
    public void onSensorChanged(SensorEvent event) {
        if (isZenModeActive && event.sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

            // Tiszta elmozdulás kiszámítása
            double movement = Math.sqrt(x * x + y * y + z * z);

            if (movement > MOVEMENT_THRESHOLD) {
                failZenMode();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    // --- ÉLETCIKLUS ---
    @Override
    protected void onResume() {
        super.onResume();
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
        // Ha tálcára teszi az appot, megszakítjuk a fókuszt
        if (isZenModeActive) {
            failZenMode();
        }
    }
}