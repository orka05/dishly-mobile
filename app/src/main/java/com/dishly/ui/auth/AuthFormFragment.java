package com.dishly.ui.auth;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.domain.validation.AuthValidator;
import com.dishly.ui.auth.AuthViewModel.Screen;
import com.google.android.material.textfield.TextInputLayout;

abstract class AuthFormFragment extends Fragment {
    private final Screen screen;
    private final int title;
    private final int action;

    AuthFormFragment(Screen screen, int title, int action) {
        super(R.layout.fragment_auth);
        this.screen = screen;
        this.title = title;
        this.action = action;
    }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        AuthViewModel model = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        TextView submit = view.findViewById(R.id.auth_submit);
        TextView alternate = view.findViewById(R.id.auth_switch);
        TextView notice = view.findViewById(R.id.auth_notice);
        ((TextView) view.findViewById(R.id.auth_title)).setText(title);
        submit.setText(action);
        alternate.setText(R.string.auth_logout);
        alternate.setOnClickListener(button -> model.logout());
        view.findViewById(R.id.auth_back).setOnClickListener(button -> model.back());
        boolean credentials = screen == Screen.LOGIN || screen == Screen.REGISTER;
        boolean needsName = screen == Screen.REGISTER || screen == Screen.COMPLETE;
        visible(view, credentials, R.id.auth_back, R.id.email_label, R.id.email_box, R.id.password_label, R.id.password_box);
        visible(view, needsName, R.id.name_label, R.id.name_box);
        visible(view, false, R.id.auth_info, R.id.resend);
        EditText name = view.findViewById(R.id.account_name);
        EditText email = view.findViewById(R.id.account_email);
        EditText password = view.findViewById(R.id.account_password);
        if (needsName) name.setText(model.draftName);
        if (credentials) email.setText(model.draftEmail);
        configure(view, model, alternate);
        submit.setOnClickListener(button -> model.submit(value(name), value(email), password.getText().toString(), serbian()));
        password.setOnEditorActionListener((field, code, event) -> {
            if (code != EditorInfo.IME_ACTION_DONE) return false;
            if (submit.isEnabled()) submit.performClick();
            return true;
        });
        Runnable validate = () -> {
            String secret = password.getText().toString();
            boolean nameOk = !needsName || AuthValidator.validName(value(name));
                boolean emailOk = !credentials || (screen == Screen.LOGIN
                    ? AuthViewModel.validLogin(value(email)) : AuthViewModel.validEmail(value(email)));
            boolean passwordOk = !credentials || (screen == Screen.LOGIN ? !secret.isEmpty() : AuthValidator.validPassword(secret));
            error(view, R.id.name_box, !nameOk && name.length() > 0, R.string.auth_invalid_name);
                error(view, R.id.email_box, !emailOk && email.length() > 0,
                    screen == Screen.LOGIN ? R.string.auth_invalid_identifier : R.string.auth_invalid_email);
            error(view, R.id.password_box, !passwordOk && !secret.isEmpty(), R.string.auth_invalid_password);
            submit.setEnabled(!model.busy() && nameOk && emailOk && passwordOk);
        };
        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                if (needsName) model.draftName = name.getText().toString();
                if (credentials) model.draftEmail = email.getText().toString();
                validate.run();
            }
        };
        if (needsName) name.addTextChangedListener(watcher);
        if (credentials) {
            email.addTextChangedListener(watcher);
            password.addTextChangedListener(watcher);
        }
        model.screen().observe(getViewLifecycleOwner(), current -> {
            if (current != screen) return;
            visible(view, model.busy(), R.id.auth_progress);
            visible(view, model.notice() != 0, R.id.auth_notice);
            if (model.notice() != 0) {
                notice.setText(model.notice());
                notice.setTextColor(requireContext().getColor(model.notice() == R.string.auth_sent
                        ? R.color.splash_text : R.color.auth_error));
            }
            for (int id : new int[]{R.id.auth_back, R.id.auth_switch, R.id.forgot_password, R.id.resend,
                    R.id.name_box, R.id.email_box, R.id.password_box}) {
                view.findViewById(id).setEnabled(!model.busy());
            }
            validate.run();
        });
    }

    void configure(View view, AuthViewModel model, TextView alternate) {}

    final boolean serbian() {
        return "sr".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
    }

    static String value(EditText field) { return field.getText().toString().trim(); }

    static void visible(View view, boolean show, int... ids) {
        for (int id : ids) view.findViewById(id).setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private static void error(View view, int id, boolean invalid, int message) {
        TextInputLayout box = view.findViewById(id);
        box.setError(invalid ? view.getResources().getString(message) : null);
    }
}