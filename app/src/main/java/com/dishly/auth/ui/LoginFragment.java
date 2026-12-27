package com.dishly.auth.ui;

import android.view.View;
import android.widget.TextView;
import com.dishly.R;

public final class LoginFragment extends AuthFormFragment {
    public LoginFragment() { super(AuthViewModel.Screen.LOGIN, R.string.login_title, R.string.auth_login); }

    @Override void configure(View view, AuthViewModel model, TextView alternate) {
        alternate.setText(R.string.auth_signup_prompt);
        alternate.setOnClickListener(button -> model.open(true));
        visible(view, true, R.id.forgot_password);
        view.findViewById(R.id.forgot_password).setOnClickListener(button ->
                PasswordDialog.open(getChildFragmentManager(), value(view.findViewById(R.id.account_email))));
    }
}