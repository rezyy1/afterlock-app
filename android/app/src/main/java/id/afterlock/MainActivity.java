package id.afterlock;

import android.app.Activity;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.InputType;
import android.widget.*;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    private EditText hook, secret;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = getSharedPreferences("afterlock", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 96, 48, 48);
        hook = field(root, "URL webhook Discord", p.getString("hook", ""));
        secret = field(root, "Kode rahasia (CHECKIN_SECRET)", p.getString("secret", ""));
        Button button = new Button(this);
        button.setText("Check-in dengan sidik jari");
        button.setOnClickListener(v -> auth());
        root.addView(button);
        status = new TextView(this);
        root.addView(status);
        setContentView(root);
    }

    private EditText field(LinearLayout root, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        root.addView(e);
        return e;
    }

    private void auth() {
        new BiometricPrompt.Builder(this)
            .setTitle("Check-in AFTERLOCK")
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG | Authenticators.DEVICE_CREDENTIAL)
            .build()
            .authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { send(); }
                @Override
                public void onAuthenticationError(int code, CharSequence msg) { status.setText(msg); }
            });
    }

    private void send() {
        String url = hook.getText().toString().trim();
        String key = secret.getText().toString().trim();
        if (!url.startsWith("https://discord.com/api/webhooks/") || !key.matches("[A-Za-z0-9]+")) {
            status.setText("URL webhook atau kode rahasia salah.");
            return;
        }
        getSharedPreferences("afterlock", MODE_PRIVATE).edit().putString("hook", url).putString("secret", key).apply();
        status.setText("Mengirim...");
        new Thread(() -> {
            String result;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(15000);
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json");
                c.setRequestProperty("User-Agent", "afterlock");
                c.setDoOutput(true);
                try (OutputStream o = c.getOutputStream()) {
                    o.write(("{\"content\":\"AFTERLOCK " + key + "\"}").getBytes("UTF-8"));
                }
                int code = c.getResponseCode();
                result = code < 300 ? "Terkirim. Tunggu DM balasan bot; kalau tidak ada, check-in belum masuk." : "Gagal: " + code;
            } catch (Exception e) {
                result = "Gagal: " + e.getMessage();
            }
            String text = result;
            runOnUiThread(() -> status.setText(text));
        }).start();
    }
}
