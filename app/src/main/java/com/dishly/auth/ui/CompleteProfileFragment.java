package com.dishly.auth.ui;

import android.view.View;
import android.widget.TextView;
import com.dishly.R;

public final class CompleteProfileFragment extends AuthFormFragment {
    public CompleteProfileFragment() { super(AuthViewModel.Screen.COMPLETE, R.string.auth_complete, R.string.auth_continue); }

    @Override void configure(View view, AuthViewModel model, TextView alternate) {
        visible(view, true, R.id.auth_info);
        ((TextView) view.findViewById(R.id.auth_info)).setText(getString(R.string.auth_complete_info, model.email()));
    }
}