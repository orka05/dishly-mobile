package com.dishly.auth.ui;

import android.view.View;
import android.widget.TextView;
import com.dishly.R;

public final class RegisterFragment extends AuthFormFragment {
    public RegisterFragment() { super(AuthViewModel.Screen.REGISTER, R.string.registration_title, R.string.auth_create); }

    @Override void configure(View view, AuthViewModel model, TextView alternate) {
        alternate.setText(R.string.splash_login_prompt);
        alternate.setOnClickListener(button -> model.open(false));
    }
}