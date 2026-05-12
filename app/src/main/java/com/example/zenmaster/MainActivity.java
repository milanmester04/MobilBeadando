package com.example.zenmaster;

import android.content.Context;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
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
import java.util.Locale;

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
    private TextToSpeech tts;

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

        // TTS inicializálása
        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.ERROR) {
                tts.setLanguage(new Locale("hu", "HU"));
            }
        });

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

        // TTS bemondás
        if (tts != null) {
            tts.speak("Zen mód elindítva", TextToSpeech.QUEUE_FLUSH, null, null);
        }

        // Stopper nullázása és indítása
        zenTimer.setBase(SystemClock.elapsedRealtime());
        zenTimer.start();
    }

    private void stopZenMode(boolean isSuccess) {
        if (!isZenModeActive && isSuccess) return; // Ha már nem aktív, ne állítsuk le újra kézzel

        boolean wasActive = isZenModeActive;
        isZenModeActive = false;
        zenTimer.stop();
        startStopButton.setText("START ZEN MODE");

        // Eltelt idő kiszámítása másodpercben
        long elapsedMillis = SystemClock.elapsedRealtime() - zenTimer.getBase();
        long seconds = elapsedMillis / 1000;

        String speechMessage = "";

        if (seconds > 0) {
            // Adatbázisba mentés
            dbHelper.insertSession(seconds, isSuccess);

            if (isSuccess) {
                speechMessage = "Szép munka! " + seconds + " másodperc elmentve.";
                statusText.setText("Szép munka! " + seconds + " mp elmentve.");
                Toast.makeText(this, "Sikeres fókusz mentve!", Toast.LENGTH_SHORT).show();
            } else {
                speechMessage = "Fókusz megszakítva! " + seconds + " másodperc elmentve.";
                statusText.setText("Fókusz megszakítva! " + seconds + " mp elmentve.");
                Toast.makeText(this, "Megszakítás mentve!", Toast.LENGTH_SHORT).show();
            }
        } else {
            speechMessage = "Túl rövid volt a fókusz.";
            statusText.setText(speechMessage);
        }

        // TTS bemondás - QUEUE_ADD, hogy a failZenMode "megszakadt" üzenete után jöjjön
        if (tts != null && wasActive) {
            tts.speak(speechMessage, TextToSpeech.QUEUE_ADD, null, null);
        }


        // 3 másodperc várakozás, majd alaphelyzetbe állítás ---
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
            if (!isZenModeActive) {
                zenTimer.setBase(SystemClock.elapsedRealtime());
                zenTimer.setText("00:00");
                mainLayout.setBackgroundColor(Color.parseColor("#2C3E50"));
                statusText.setText("Tedd le a telefont vízszintesen!");
            }
        }, 3000);
    }

    private void failZenMode() {
        if (!isZenModeActive) return;

        // TTS "Megszakadt" bemondása azonnal (flush)
        if (tts != null) {
            tts.speak("Zen mód megszakadt.", TextToSpeech.QUEUE_FLUSH, null, null);
        }

        mainLayout.setBackgroundColor(Color.parseColor("#C0392B")); // Piros háttér
        stopZenMode(false); // Ez hozzáadja a többi infót a beszéd-sorhoz

        // Rezgés
        android.os.Vibrator v = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v != null && v.hasVibrator()) {
            v.vibrate(500);
        }
    }

    // --- SZENZOR FIGYELÉSE ---
    @Override
    public void onSensorChanged(SensorEvent event) {
        if (isZenModeActive && event.sensor.getType() == Sensor.TYPE_LINEAR_ACCELERATION) {
            float x = event.values[0];
            float y = event.values[1];
            float z = event.values[2];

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
        if (isZenModeActive) {
            failZenMode();
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}