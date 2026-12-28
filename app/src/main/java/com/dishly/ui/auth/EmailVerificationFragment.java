package com.dishly.ui.auth;

import android.view.View;
import android.widget.TextView;
import com.dishly.R;

public final class EmailVerificationFragment extends AuthFormFragment {
    public EmailVerificationFragment() { super(AuthViewModel.Screen.VERIFY, R.string.auth_verify, R.string.auth_check); }

    @Override void configure(View view, AuthViewModel model, TextView alternate) {
        visible(view, true, R.id.auth_info, R.id.resend);
        ((TextView) view.findViewById(R.id.auth_info)).setText(getString(R.string.auth_verify_info, model.email()));
        view.findViewById(R.id.resend).setOnClickListener(button -> model.resend(serbian()));
    }
}