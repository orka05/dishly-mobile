package com.dishly.ui.auth;

import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import com.dishly.R;

public final class LoginFragment extends AuthFormFragment {
    public LoginFragment() { super(AuthViewModel.Screen.LOGIN, R.string.login_title, R.string.auth_login); }

    @Override void configure(View view, AuthViewModel model, TextView alternate) {
        ((TextView) view.findViewById(R.id.email_label)).setText(R.string.auth_identifier);
        EditText identifier = view.findViewById(R.id.account_email);
        if (android.os.Build.VERSION.SDK_INT >= 26) identifier.setAutofillHints(View.AUTOFILL_HINT_USERNAME);
        alternate.setText(R.string.auth_signup_prompt);
        alternate.setOnClickListener(button -> model.open(true));
        visible(view, true, R.id.forgot_password);
        view.findViewById(R.id.forgot_password).setOnClickListener(button -> {
            String input = value(identifier);
            PasswordDialog.open(getChildFragmentManager(), AuthViewModel.validEmail(input) ? input : "");
        });
    }
}