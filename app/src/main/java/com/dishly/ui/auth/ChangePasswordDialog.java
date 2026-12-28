package com.dishly.ui.auth;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import com.dishly.R;
import com.dishly.ui.common.FormDialog;

public final class ChangePasswordDialog extends FormDialog {
    public ChangePasswordDialog() { super(R.layout.dialog_change_password); }

    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        PasswordViewModel model = new ViewModelProvider(this).get(PasswordViewModel.class);
        EditText current = view.findViewById(R.id.current_password);
        EditText next = view.findViewById(R.id.new_password);
        EditText confirm = view.findViewById(R.id.confirm_password);
        setup(view, R.string.change_password, R.string.password_update, () -> model.change(
                current.getText().toString(), next.getText().toString(), confirm.getText().toString()));
        confirm.setOnEditorActionListener((input, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            view.findViewById(R.id.dialog_submit).performClick();
            return true;
        });
        model.step().observe(getViewLifecycleOwner(), step -> {
            showState(model.busy, model.error);
            if (step == PasswordViewModel.Step.CHANGED) {
                Toast.makeText(requireContext(), R.string.password_changed, Toast.LENGTH_SHORT).show();
                dismiss();
            }
        });
    }
}