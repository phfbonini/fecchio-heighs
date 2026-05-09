package com.example.fecchio_heighs;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.text.DecimalFormat;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements LocationListener, SensorEventListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1001;
    private static final long MIN_TIME_BETWEEN_UPDATES = 1000; // 1 segundo
    private static final float MIN_DISTANCE_CHANGE = 0.5f; // 0.5 metro

    // Pressão ao nível do mar padrão (hPa) - ISA standard atmosphere
    private static final float STANDARD_SEA_LEVEL_PRESSURE = SensorManager.PRESSURE_STANDARD_ATMOSPHERE; // 1013.25

    // Tamanho do buffer para moving average
    private static final int ALTITUDE_BUFFER_SIZE = 5;

    private TextView altitudeValue;
    private TextView altitudeUnit;
    private TextView accuracyText;
    private TextView gpsStatus;
    private TextView coordinatesText;
    private TextView altitudeSourceText;
    private View gpsIndicator;
    private View mainScanLine;

    private LocationManager locationManager;
    private SensorManager sensorManager;
    private Sensor pressureSensor;

    private double currentAltitude = 0.0;
    private double displayedAltitude = 0.0;
    private boolean useMeters = true;
    private Handler handler;
    private DecimalFormat decimalFormat;
    private ObjectAnimator gpsAnimator;

    // Barômetro
    private boolean hasBarometer = false;
    private float lastPressureHpa = 0f;
    private double barometerAltitude = Double.NaN;
    private boolean barometerCalibrated = false;
    private double barometerCalibrationOffset = 0.0; // diferença GPS MSL - barômetro raw

    // GPS
    private double gpsAltitudeMSL = Double.NaN;
    private boolean hasGpsFix = false;
    private float lastVerticalAccuracy = -1f;

    // Moving average buffer para suavização
    private double[] altitudeBuffer = new double[ALTITUDE_BUFFER_SIZE];
    private int bufferIndex = 0;
    private int bufferCount = 0;

    // Fonte atual da altitude
    private String currentSource = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initializeViews();
        initializeManagers();
        checkPermissions();

        handler = new Handler(Looper.getMainLooper());
        decimalFormat = new DecimalFormat("#.#");
        animateHudGrid();
        animateMainScanLine();
    }

    private void initializeViews() {
        altitudeValue = findViewById(R.id.altitudeValue);
        altitudeUnit = findViewById(R.id.altitudeUnit);
        accuracyText = findViewById(R.id.accuracyText);
        gpsStatus = findViewById(R.id.gpsStatus);
        coordinatesText = findViewById(R.id.coordinatesText);
        altitudeSourceText = findViewById(R.id.altitudeSourceText);
        gpsIndicator = findViewById(R.id.gpsIndicator);
        mainScanLine = findViewById(R.id.mainScanLine);
    }

    private void initializeManagers() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);

        if (sensorManager != null) {
            pressureSensor = sensorManager.getDefaultSensor(Sensor.TYPE_PRESSURE);
            hasBarometer = pressureSensor != null;
        }
    }

    // ==================== Animações HUD ====================

    private void animateHudGrid() {
        View hudGrid = findViewById(R.id.hudGrid);
        ObjectAnimator gridPulse = ObjectAnimator.ofFloat(hudGrid, "alpha", 0.3f, 0.6f);
        gridPulse.setDuration(3000);
        gridPulse.setRepeatCount(ValueAnimator.INFINITE);
        gridPulse.setRepeatMode(ValueAnimator.REVERSE);
        gridPulse.setInterpolator(new AccelerateDecelerateInterpolator());
        gridPulse.start();
    }

    private void animateMainScanLine() {
        View contentView = findViewById(R.id.main);
        contentView.getViewTreeObserver().addOnGlobalLayoutListener(
            new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    contentView.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    int height = contentView.getHeight();
                    ObjectAnimator translateY = ObjectAnimator.ofFloat(
                        mainScanLine, "translationY", 0, height);
                    translateY.setDuration(4000);
                    translateY.setRepeatCount(ValueAnimator.INFINITE);
                    translateY.setInterpolator(new LinearInterpolator());
                    translateY.start();
                }
            });
    }

    // ==================== Permissões ====================

    private void checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            startLocationUpdates();
            startSensorUpdates();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startLocationUpdates();
                startSensorUpdates();
            } else {
                Toast.makeText(this, getString(R.string.location_permission_required),
                        Toast.LENGTH_LONG).show();
                updateGPSStatus(false);
                // Mesmo sem GPS, tenta barômetro
                startSensorUpdates();
            }
        }
    }

    // ==================== Location Updates ====================

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        boolean gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        // Escuta GPS e Network simultaneamente — usa o melhor disponível
        if (gpsEnabled) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER,
                    MIN_TIME_BETWEEN_UPDATES, MIN_DISTANCE_CHANGE, this);
        }
        if (networkEnabled) {
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER,
                    MIN_TIME_BETWEEN_UPDATES, MIN_DISTANCE_CHANGE, this);
        }

        if (gpsEnabled || networkEnabled) {
            updateGPSStatus(true);
        } else {
            updateGPSStatus(false);
            // Tenta obter última localização conhecida
            Location lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            if (lastKnown == null) {
                lastKnown = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            }
            if (lastKnown != null) {
                onLocationChanged(lastKnown);
            }
        }
    }

    // ==================== Sensor Updates ====================

    private void startSensorUpdates() {
        if (hasBarometer) {
            sensorManager.registerListener(this, pressureSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    // ==================== GPS Callback ====================

    @Override
    public void onLocationChanged(@NonNull Location location) {
        if (location.hasAltitude()) {
            // Converter altitude WGS84 → MSL (nível do mar)
            double wgs84Altitude = location.getAltitude();
            double geoidCorrection = estimateGeoidHeight(location.getLatitude(), location.getLongitude());
            gpsAltitudeMSL = wgs84Altitude - geoidCorrection;
            hasGpsFix = true;

            // Precisão vertical real (API 26+) ou estimativa
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && location.hasVerticalAccuracy()) {
                lastVerticalAccuracy = location.getVerticalAccuracyMeters();
            } else {
                // Precisão vertical é ~1.5-2x a horizontal no GPS
                lastVerticalAccuracy = location.getAccuracy() * 1.8f;
            }

            // Calibrar barômetro com o GPS corrigido
            if (hasBarometer && !Double.isNaN(barometerAltitude)) {
                double rawBaroAlt = pressureToAltitude(lastPressureHpa, STANDARD_SEA_LEVEL_PRESSURE);
                barometerCalibrationOffset = gpsAltitudeMSL - rawBaroAlt;
                barometerCalibrated = true;
            }

            updateCoordinates(location.getLatitude(), location.getLongitude());
            updateGPSStatus(true);

            // Decidir melhor altitude e atualizar display
            computeBestAltitude();
        }
    }

    // ==================== Sensor Callback ====================

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event.sensor.getType() == Sensor.TYPE_PRESSURE) {
            lastPressureHpa = event.values[0];

            // Altitude raw pela fórmula barométrica
            double rawBaroAlt = pressureToAltitude(lastPressureHpa, STANDARD_SEA_LEVEL_PRESSURE);

            if (barometerCalibrated) {
                // Usar offset calibrado pelo GPS
                barometerAltitude = rawBaroAlt + barometerCalibrationOffset;
            } else {
                // Sem calibração — altitude ISA (pode ter erro de ±50m+ dependendo do clima)
                barometerAltitude = rawBaroAlt;
            }

            computeBestAltitude();
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Não utilizado
    }

    // ==================== Cálculo de Altitude ====================

    /**
     * Converte pressão atmosférica em altitude usando a fórmula barométrica internacional.
     * Fórmula ISA: altitude = 44330 * (1 - (P / P0)^0.1903)
     */
    private double pressureToAltitude(float pressureHpa, float seaLevelPressureHpa) {
        return 44330.0 * (1.0 - Math.pow(pressureHpa / seaLevelPressureHpa, 0.1903));
    }

    /**
     * Estimativa simplificada da ondulação geoidal (diferença entre WGS84 e nível do mar).
     * Modelo simplificado baseado em latitude — precisão de ±5-10m.
     * Para o Brasil, a ondulação varia de ~-5m (nordeste) a ~-25m (sul).
     * Um modelo completo usaria EGM96/EGM2008, mas isso requer tabelas grandes.
     */
    private double estimateGeoidHeight(double latitude, double longitude) {
        // Aproximação por harmônicos esféricos simplificados
        // Baseado nos coeficientes dominantes do EGM96
        double latRad = Math.toRadians(latitude);
        double lonRad = Math.toRadians(longitude);

        // Termos dominantes da ondulação geoidal global
        double geoid = -29.53 * Math.sin(latRad) * Math.sin(latRad)
                      + 30.0 * Math.sin(latRad) * Math.sin(latRad) * Math.cos(2 * lonRad)
                      - 1.0 * Math.cos(latRad) * Math.cos(latRad) * Math.cos(2 * lonRad)
                      + 7.0;

        return geoid;
    }

    /**
     * Decide a melhor fonte de altitude e atualiza o display.
     * Prioridade: barômetro calibrado > GPS corrigido > barômetro ISA
     */
    private void computeBestAltitude() {
        double bestAltitude;
        String source;
        float accuracy;

        if (hasBarometer && barometerCalibrated && !Double.isNaN(barometerAltitude)) {
            // Melhor caso: barômetro calibrado pelo GPS — precisão ~1-3m
            bestAltitude = barometerAltitude;
            source = getString(R.string.source_barometer_calibrated);
            accuracy = 2.0f; // ~2m de precisão típica
        } else if (hasGpsFix && !Double.isNaN(gpsAltitudeMSL)) {
            // GPS corrigido — precisão ~10-30m vertical
            bestAltitude = gpsAltitudeMSL;
            source = getString(R.string.source_gps);
            accuracy = lastVerticalAccuracy;
        } else if (hasBarometer && !Double.isNaN(barometerAltitude)) {
            // Barômetro sem calibração — altitude ISA, pode ter erro grande
            bestAltitude = barometerAltitude;
            source = getString(R.string.source_barometer_uncalibrated);
            accuracy = 50.0f; // sem calibração, erro pode ser grande
        } else {
            // Nenhuma fonte disponível
            return;
        }

        // Aplicar moving average para suavizar
        currentAltitude = addToBufferAndAverage(bestAltitude);
        currentSource = source;

        updateAltitudeDisplay();
        updateAccuracy(accuracy);
        updateSourceDisplay();
    }

    /**
     * Moving average para suavizar leituras ruidosas.
     */
    private double addToBufferAndAverage(double value) {
        altitudeBuffer[bufferIndex] = value;
        bufferIndex = (bufferIndex + 1) % ALTITUDE_BUFFER_SIZE;
        if (bufferCount < ALTITUDE_BUFFER_SIZE) {
            bufferCount++;
        }

        double sum = 0;
        for (int i = 0; i < bufferCount; i++) {
            sum += altitudeBuffer[i];
        }
        return sum / bufferCount;
    }

    // ==================== UI Updates ====================

    private void updateGPSStatus(boolean connected) {
        runOnUiThread(() -> {
            if (connected) {
                gpsStatus.setText(getString(R.string.gps_connected));
                gpsIndicator.setAlpha(1.0f);
                animateGPSIndicator(true);
            } else {
                gpsStatus.setText(getString(R.string.gps_disconnected));
                gpsIndicator.setAlpha(0.3f);
                animateGPSIndicator(false);
            }
        });
    }

    private void animateGPSIndicator(boolean connected) {
        if (gpsAnimator != null) {
            gpsAnimator.cancel();
        }
        gpsAnimator = ObjectAnimator.ofFloat(gpsIndicator, "alpha",
            connected ? 0.4f : 0.2f,
            connected ? 1.0f : 0.4f);
        gpsAnimator.setDuration(connected ? 800 : 1500);
        gpsAnimator.setRepeatMode(ValueAnimator.REVERSE);
        gpsAnimator.setRepeatCount(ValueAnimator.INFINITE);
        gpsAnimator.setInterpolator(new AccelerateDecelerateInterpolator());
        gpsAnimator.start();
    }

    private void updateAltitudeDisplay() {
        runOnUiThread(() -> {
            double targetAltitude = useMeters ? currentAltitude : currentAltitude * 3.28084;
            String unit = useMeters ? getString(R.string.meters_unit) : getString(R.string.feet_unit);
            altitudeUnit.setText(unit);

            ValueAnimator counter = ValueAnimator.ofFloat(
                (float) displayedAltitude, (float) targetAltitude);
            counter.setDuration(600);
            counter.setInterpolator(new DecelerateInterpolator(2.0f));
            counter.addUpdateListener(anim -> {
                float val = (float) anim.getAnimatedValue();
                altitudeValue.setText(decimalFormat.format(val));
            });
            counter.start();

            ObjectAnimator scaleX = ObjectAnimator.ofFloat(altitudeValue, "scaleX", 1f, 1.05f, 1f);
            ObjectAnimator scaleY = ObjectAnimator.ofFloat(altitudeValue, "scaleY", 1f, 1.05f, 1f);
            AnimatorSet pulseSet = new AnimatorSet();
            pulseSet.playTogether(scaleX, scaleY);
            pulseSet.setDuration(400);
            pulseSet.start();

            displayedAltitude = targetAltitude;
        });
    }

    private void updateAccuracy(float accuracy) {
        runOnUiThread(() -> {
            if (accuracy > 0) {
                accuracyText.setText(String.format(Locale.getDefault(),
                        getString(R.string.accuracy_format), accuracy));
            } else {
                accuracyText.setText(getString(R.string.accuracy_unknown));
            }
        });
    }

    private void updateCoordinates(double latitude, double longitude) {
        runOnUiThread(() -> {
            coordinatesText.setText(String.format(Locale.getDefault(),
                    "Lat: %.6f, Lon: %.6f", latitude, longitude));
        });
    }

    private void updateSourceDisplay() {
        runOnUiThread(() -> {
            if (altitudeSourceText != null) {
                altitudeSourceText.setText(currentSource);
            }
        });
    }

    // ==================== Lifecycle ====================

    @Override
    protected void onResume() {
        super.onResume();
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            startLocationUpdates();
        }
        startSensorUpdates();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
        if (sensorManager != null) {
            sensorManager.unregisterListener(this);
        }
    }
}
