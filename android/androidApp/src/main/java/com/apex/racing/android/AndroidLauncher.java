package com.apex.racing.android;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.apex.racing.game.ApexRacingGame;
import com.apex.racing.platform.AccountUi;

public final class AndroidLauncher extends AndroidApplication implements AccountUi {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AndroidApplicationConfiguration configuration = new AndroidApplicationConfiguration();
        configuration.useImmersiveMode = true;
        configuration.useWakelock = true;
        configuration.useAccelerometer = false;
        configuration.useCompass = false;
        configuration.numSamples = 2;
        initialize(new ApexRacingGame(this), configuration);
    }

    @Override public void promptName(String title, String currentName, NameCallback callback) {
        runOnUiThread(() -> {
            EditText name = field(currentName, "3–18 characters", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            new AlertDialog.Builder(this).setTitle(title).setView(padded(name))
                    .setPositiveButton("Continue", (dialog, which) -> callback.onName(name.getText().toString()))
                    .setNegativeButton("Cancel", null).show();
        });
    }

    @Override public void promptRegister(RegisterCallback callback) {
        runOnUiThread(() -> {
            LinearLayout form = form();
            EditText email = field("", "E-mail", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText username = field("", "Driver tag (3–18 chars)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            EditText password = field("", "Password (10+ characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            form.addView(label("Create a persistent driver account")); form.addView(email); form.addView(username); form.addView(password);
            new AlertDialog.Builder(this).setTitle("Register driver").setView(padded(form))
                    .setPositiveButton("Create account", (dialog, which) -> callback.onRegister(
                            email.getText().toString(), username.getText().toString(), password.getText().toString()))
                    .setNegativeButton("Cancel", null).show();
        });
    }

    @Override public void promptLogin(LoginCallback callback) {
        runOnUiThread(() -> {
            LinearLayout form = form();
            EditText email = field("", "E-mail", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
            EditText password = field("", "Password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            form.addView(email); form.addView(password);
            new AlertDialog.Builder(this).setTitle("Sign in").setView(padded(form))
                    .setPositiveButton("Sign in", (dialog, which) -> callback.onLogin(email.getText().toString(), password.getText().toString()))
                    .setNegativeButton("Cancel", null).show();
        });
    }

    private LinearLayout form() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        return form;
    }
    private TextView label(String text) {
        TextView view = new TextView(this); view.setText(text); view.setPadding(12, 12, 12, 18); return view;
    }
    private EditText field(String value, String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setText(value); edit.setHint(hint); edit.setSingleLine(true); edit.setInputType(inputType);
        edit.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return edit;
    }
    private android.view.View padded(android.view.View view) {
        int pad = (int)(18 * getResources().getDisplayMetrics().density);
        view.setPadding(pad,pad,pad,pad); return view;
    }
}
