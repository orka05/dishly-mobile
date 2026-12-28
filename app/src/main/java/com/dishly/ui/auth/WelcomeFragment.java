package com.dishly.ui.auth;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;

public final class WelcomeFragment extends Fragment {
    public WelcomeFragment() { super(R.layout.fragment_welcome); }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        AuthViewModel model = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        view.findViewById(R.id.get_started_button).setOnClickListener(button -> model.open(true));
        view.findViewById(R.id.login_button).setOnClickListener(button -> model.open(false));
    }
}