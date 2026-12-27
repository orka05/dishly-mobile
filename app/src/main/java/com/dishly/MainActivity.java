package com.dishly;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.auth.data.AccountInput;
import com.dishly.auth.data.AdminAccess;
import com.dishly.auth.ui.AuthViewModel;
import com.dishly.auth.ui.AuthViewModel.Screen;
import com.dishly.auth.ui.PasswordDialog;
import com.dishly.catalog.ui.CatalogActivity;
import com.google.android.material.textfield.TextInputLayout;

public class MainActivity extends AppCompatActivity {
        private AuthViewModel model;
        private Screen screen;
        private EditText name, email, password;
        private TextView submit, alternate, primary, secondary;
        private boolean admin;
        private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
                @Override public void handleOnBackPressed() { model.logout(); }
        };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_account);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightNavigationBars(true);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.account_root), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
                model = new ViewModelProvider(this).get(AuthViewModel.class);
                getOnBackPressedDispatcher().addCallback(this, back);
                primary = findViewById(R.id.get_started_button);
                secondary = findViewById(R.id.login_button);
                name = findViewById(R.id.account_name);
                email = findViewById(R.id.account_email);
                password = findViewById(R.id.account_password);
                submit = findViewById(R.id.auth_submit);
                alternate = findViewById(R.id.auth_switch);
                primary.setOnClickListener(view -> {
                        if (screen == Screen.ACCOUNT) model.logout();
                        else model.open(true);
                });
                secondary.setOnClickListener(view -> model.open(false));
                findViewById(R.id.change_password).setOnClickListener(view ->
                        PasswordDialog.open(getSupportFragmentManager(), null));
                findViewById(R.id.forgot_password).setOnClickListener(view ->
                        PasswordDialog.open(getSupportFragmentManager(), value(email)));
                findViewById(R.id.auth_back).setOnClickListener(view -> model.logout());
                alternate.setOnClickListener(view -> {
                        if (screen == Screen.LOGIN || screen == Screen.REGISTER) model.open(screen == Screen.LOGIN);
                        else model.logout();
                });
                findViewById(R.id.resend).setOnClickListener(view -> model.resend(serbian()));
                submit.setOnClickListener(view -> model.submit(value(name), value(email), password.getText().toString(), serbian()));
                password.setOnEditorActionListener((view, action, event) -> {
                        if (action != EditorInfo.IME_ACTION_DONE) return false;
                        if (submit.isEnabled()) submit.performClick();
                        return true;
                });
                TextWatcher watcher = new TextWatcher() {
                        @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
                        @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
                        @Override public void afterTextChanged(Editable text) { validate(); }
                };
                for (EditText field : new EditText[]{name, email, password}) field.addTextChangedListener(watcher);
                findViewById(R.id.open_catalog).setOnClickListener(view -> startActivity(new Intent(this, CatalogActivity.class)));
                new AdminAccess(getApplication()).observe(this, access -> {
                        admin = access == AdminAccess.State.ALLOWED;
                        visible(R.id.open_catalog, admin && screen == Screen.ACCOUNT);
                });
                model.screen().observe(this, this::render);
    }

        private boolean serbian() {
                return "sr".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        }

        private void visible(int id, boolean show) { findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE); }
        private String value(EditText field) { return field.getText().toString().trim(); }

        private void render(Screen next) {
                boolean changed = screen != next;
                screen = next;
                boolean account = next == Screen.ACCOUNT;
                boolean welcome = next == Screen.WELCOME || account;
                boolean credentials = next == Screen.LOGIN || next == Screen.REGISTER;
                boolean needsName = next == Screen.REGISTER || next == Screen.COMPLETE;
                boolean busy = model.busy();
                back.setEnabled(credentials || busy);
                if (changed) {
                        password.setText("");
                        if (welcome) {
                                name.setText("");
                                email.setText("");
                        }
                        View panel = findViewById(R.id.account_panel);
                        panel.clearFocus();
                        panel.post(() -> panel.scrollTo(0, 0));
                }
                if (changed || busy) {
                        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).hide(WindowInsetsCompat.Type.ime());
                }
                visible(R.id.main, welcome);
                visible(R.id.account_panel, !welcome);
                visible(R.id.open_catalog, account && admin);
                primary.setText(account ? R.string.auth_logout : R.string.splash_get_started);
                visible(R.id.change_password, account);
                visible(R.id.forgot_password, next == Screen.LOGIN);
                findViewById(R.id.forgot_password).setEnabled(!busy);
                secondary.setClickable(!account);
                if (account) secondary.setText(getString(R.string.auth_welcome, model.username()));
                else secondary.setText(R.string.splash_login_prompt);
                if (welcome) return;
                visible(R.id.auth_back, credentials);
                visible(R.id.name_label, needsName);
                visible(R.id.name_box, needsName);
                visible(R.id.email_label, credentials);
                visible(R.id.email_box, credentials);
                visible(R.id.password_label, credentials);
                visible(R.id.password_box, credentials);
                visible(R.id.auth_progress, busy);
                visible(R.id.resend, next == Screen.VERIFY);
                visible(R.id.auth_info, next == Screen.VERIFY || next == Screen.COMPLETE);
                visible(R.id.auth_notice, model.notice() != 0);
                if (model.notice() != 0) {
                        TextView notice = findViewById(R.id.auth_notice);
                        notice.setText(model.notice());
                        notice.setTextColor(getColor(model.notice() == R.string.auth_sent ? R.color.splash_text : R.color.auth_error));
                }
                for (int id : new int[]{R.id.auth_back, R.id.auth_switch, R.id.resend, R.id.name_box, R.id.email_box, R.id.password_box}) {
                        findViewById(id).setEnabled(!busy);
                }
                alternate.setText(credentials ? (next == Screen.LOGIN ? R.string.auth_signup_prompt : R.string.splash_login_prompt) : R.string.auth_logout);
                TextView title = findViewById(R.id.auth_title);
                TextView info = findViewById(R.id.auth_info);
                switch (next) {
                        case REGISTER:
                                title.setText(R.string.registration_title);
                                submit.setText(R.string.auth_create);
                                break;
                        case LOGIN:
                                title.setText(R.string.login_title);
                                submit.setText(R.string.auth_login);
                                break;
                        case COMPLETE:
                                title.setText(R.string.auth_complete);
                                info.setText(getString(R.string.auth_complete_info, model.email()));
                                submit.setText(R.string.auth_continue);
                                break;
                        case VERIFY:
                                title.setText(R.string.auth_verify);
                                info.setText(getString(R.string.auth_verify_info, model.email()));
                                submit.setText(R.string.auth_check);
                                break;
                        default:
                                title.setText(R.string.app_name);
                                submit.setText(R.string.auth_retry);
                }
                validate();
        }

        private void validate() {
                boolean needsName = screen == Screen.REGISTER || screen == Screen.COMPLETE;
                boolean credentials = screen == Screen.REGISTER || screen == Screen.LOGIN;
                String secret = password.getText().toString();
                boolean nameOk = !needsName || AccountInput.validName(value(name));
                boolean emailOk = !credentials || AuthViewModel.validEmail(value(email));
                boolean passwordOk = !credentials || (screen == Screen.LOGIN ? !secret.isEmpty() : AccountInput.validPassword(secret));
                error(R.id.name_box, !nameOk && name.length() > 0, R.string.auth_invalid_name);
                error(R.id.email_box, !emailOk && email.length() > 0, R.string.auth_invalid_email);
                error(R.id.password_box, !passwordOk && !secret.isEmpty(), R.string.auth_invalid_password);
                submit.setEnabled(!model.busy() && nameOk && emailOk && passwordOk);
        }

        private void error(int id, boolean invalid, int message) {
                TextInputLayout box = findViewById(id);
                box.setError(invalid ? getString(message) : null);
    }
}