package com.dishly.ui.auth;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.common.AdminAccess;

public final class AccountFragment extends Fragment {
    public AccountFragment() {
        super(R.layout.fragment_welcome);
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle state) {
        AuthViewModel model = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        TextView logout = view.findViewById(R.id.get_started_button);
        logout.setText(R.string.auth_logout);
        logout.setOnClickListener(button -> model.logout());
        TextView greeting = view.findViewById(R.id.login_button);
        greeting.setText(getString(R.string.auth_welcome, model.username()));
        greeting.setClickable(false);
        View change = view.findViewById(R.id.change_password);
        change.setVisibility(View.VISIBLE);
        change.setOnClickListener(button -> PasswordDialog.open(getChildFragmentManager(), null));
        View catalog = view.findViewById(R.id.open_catalog);
        NavigationViewModel navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        catalog.setOnClickListener(button -> navigation.openCatalog());
        model.access.observe(getViewLifecycleOwner(),
                access -> catalog.setVisibility(access == AdminAccess.State.ALLOWED ? View.VISIBLE : View.GONE));
    }
}