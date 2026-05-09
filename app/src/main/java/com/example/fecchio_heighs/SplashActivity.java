package com.example.fecchio_heighs;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class SplashActivity extends AppCompatActivity {

    private TextView appTitle;
    private TextView welcomeText;
    private TextView statusText;
    private ProgressBar loadingIndicator;
    private View scanLine;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        
        View rootView = findViewById(R.id.splashRoot);
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        initializeViews();
        startJarvisAnimation();
    }

    private void initializeViews() {
        appTitle = findViewById(R.id.appTitle);
        welcomeText = findViewById(R.id.welcomeText);
        statusText = findViewById(R.id.statusText);
        loadingIndicator = findViewById(R.id.loadingIndicator);
        scanLine = findViewById(R.id.scanLine);
    }

    private void startJarvisAnimation() {
        // Animação do grid pulsante
        animateHudGrid();

        // Animação da linha de varredura
        animateScanLine();

        // Sequência de animações estilo Jarvis
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            animateTitle();
        }, 300);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            animateWelcome();
        }, 800);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            animateLoading();
            updateStatus("Carregando sistemas...");
        }, 1500);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            updateStatus("Inicializando sensores...");
        }, 2500);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            updateStatus("Conectando GPS...");
        }, 3500);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            updateStatus("Sistema pronto");
            navigateToMain();
        }, 4500);
    }

    private void animateScanLine() {
        View contentView = findViewById(android.R.id.content);
        contentView.getViewTreeObserver().addOnGlobalLayoutListener(
            new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    contentView.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    int height = contentView.getHeight();
                    ObjectAnimator translateY = ObjectAnimator.ofFloat(scanLine, "translationY", 0, height);
                    translateY.setDuration(2000);
                    translateY.setRepeatCount(ValueAnimator.INFINITE);
                    translateY.setInterpolator(new LinearInterpolator());
                    translateY.start();
                }
            });
    }

    private void animateHudGrid() {
        View hudGrid = findViewById(R.id.hudGrid);
        ObjectAnimator gridPulse = ObjectAnimator.ofFloat(hudGrid, "alpha", 0.3f, 0.6f);
        gridPulse.setDuration(3000);
        gridPulse.setRepeatCount(ValueAnimator.INFINITE);
        gridPulse.setRepeatMode(ValueAnimator.REVERSE);
        gridPulse.setInterpolator(new AccelerateDecelerateInterpolator());
        gridPulse.start();
    }

    private void animateTitle() {
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(appTitle, "alpha", 0f, 1f);
        ObjectAnimator scaleX = ObjectAnimator.ofFloat(appTitle, "scaleX", 0.8f, 1f);
        ObjectAnimator scaleY = ObjectAnimator.ofFloat(appTitle, "scaleY", 0.8f, 1f);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(fadeIn, scaleX, scaleY);
        set.setDuration(600);
        set.setInterpolator(new OvershootInterpolator(1.2f));
        set.start();
    }

    private void animateWelcome() {
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(welcomeText, "alpha", 0f, 1f);
        ObjectAnimator slideUp = ObjectAnimator.ofFloat(welcomeText, "translationY", 30f, 0f);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(fadeIn, slideUp);
        set.setDuration(800);
        set.setInterpolator(new DecelerateInterpolator(2.0f));
        set.start();
    }

    private void animateLoading() {
        ObjectAnimator fadeIn = ObjectAnimator.ofFloat(loadingIndicator, "alpha", 0f, 1f);
        ObjectAnimator fadeInStatus = ObjectAnimator.ofFloat(statusText, "alpha", 0f, 1f);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(fadeIn, fadeInStatus);
        set.setDuration(500);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        set.start();
    }

    private void updateStatus(String message) {
        if (statusText != null) {
            ObjectAnimator fadeOut = ObjectAnimator.ofFloat(statusText, "alpha", 1f, 0f);
            fadeOut.setDuration(150);
            fadeOut.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    statusText.setText(message);
                    ObjectAnimator fadeIn = ObjectAnimator.ofFloat(statusText, "alpha", 0f, 1f);
                    fadeIn.setDuration(200);
                    fadeIn.start();
                }
            });
            fadeOut.start();
        }
    }

    private void navigateToMain() {
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        finish();
    }
}

