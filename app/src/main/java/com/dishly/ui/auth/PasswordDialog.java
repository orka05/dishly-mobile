package com.dishly.ui.auth;

import android.app.Dialog;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.ui.auth.PasswordViewModel.Step;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;

public final class PasswordDialog extends DialogFragment {
    private static final String EMAIL = "email";
    private static final String TAG = "password_dialog";

    public static void open(FragmentManager manager, String resetEmail) {
        if (manager.isStateSaved() || manager.findFragmentByTag(TAG) != null)
            return;
        if (resetEmail == null) {
            new ChangePasswordDialog().showNow(manager, TAG);
            return;
        }
        PasswordDialog dialog = new PasswordDialog();
        Bundle arguments = new Bundle();
        arguments.putString(EMAIL, resetEmail);
        dialog.setArguments(arguments);
        dialog.showNow(manager, TAG);
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        PasswordViewModel model = new ViewModelProvider(this).get(PasswordViewModel.class);
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext());
        View content = View.inflate(builder.getContext(), R.layout.dialog_password, null);
        TextView prompt = content.findViewById(R.id.password_prompt);
        TextInputLayout field = content.findViewById(R.id.password_field);
        EditText input = content.findViewById(R.id.password_input);
        input.setText(requireArguments().getString(EMAIL));
        AlertDialog dialog = builder.setTitle(R.string.reset_password)
                .setView(content).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.auth_continue, null).create();
        dialog.setOnShowListener(ignored -> {
            dialog.setOnShowListener(null);
            TextView action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            View cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            input.setOnEditorActionListener((view, code, event) -> {
                if (code != EditorInfo.IME_ACTION_DONE)
                    return false;
                if (action.isEnabled())
                    action.performClick();
                return true;
            });
            model.step().observe(this, step -> {
                boolean done = step == Step.SENT;
                setCancelable(!model.busy);
                content.findViewById(R.id.password_busy).setVisibility(model.busy ? View.VISIBLE : View.GONE);
                field.setEnabled(!model.busy);
                field.setVisibility(done ? View.GONE : View.VISIBLE);
                action.setEnabled(!model.busy);
                cancel.setEnabled(!model.busy);
                cancel.setVisibility(done ? View.GONE : View.VISIBLE);
                if (done) {
                    prompt.setText(R.string.reset_result);
                    action.setText(R.string.action_close);
                    action.setOnClickListener(view -> dismiss());
                    return;
                }
                prompt.setText(R.string.auth_email);
                action.setText(R.string.reset_send);
                field.setError(model.error == 0 ? null : getString(model.error));
                action.setOnClickListener(view -> {
                    String value = input.getText().toString();
                    model.reset(value,
                            "sr".equals(getResources().getConfiguration().getLocales().get(0).getLanguage()));
                });
            });
        });
        return dialog;
    }

}