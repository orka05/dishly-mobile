package com.dishly.ui.common;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.fragment.app.DialogFragment;
import com.dishly.R;

public abstract class FormDialog extends DialogFragment {
    protected FormDialog(int layout) { super(layout); }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setStyle(STYLE_NO_TITLE, 0);
    }

    @Override public void onStart() {
        super.onStart();
        Window window = requireDialog().getWindow();
        if (window == null) return;
        float density = getResources().getDisplayMetrics().density;
        int width = Math.min(480, getResources().getConfiguration().screenWidthDp - 32);
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setLayout(Math.round(width * density), ViewGroup.LayoutParams.WRAP_CONTENT);
        window.setDimAmount(0.45f);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    protected void setup(View view, int title, int submit, Runnable save) {
        ((TextView) view.findViewById(R.id.dialog_title)).setText(title);
        TextView action = view.findViewById(R.id.dialog_submit);
        action.setText(submit);
        action.setOnClickListener(button -> save.run());
        view.findViewById(R.id.dialog_close).setOnClickListener(button -> dismiss());
        view.findViewById(R.id.dialog_cancel).setOnClickListener(button -> dismiss());
    }

    protected void showState(boolean busy, int error) {
        setCancelable(!busy);
        View root = requireView();
        enable(root, !busy);
        root.findViewById(R.id.dialog_progress).setVisibility(busy ? View.VISIBLE : View.GONE);
        TextView message = root.findViewById(R.id.dialog_error);
        message.setVisibility(error == 0 ? View.GONE : View.VISIBLE);
        if (error != 0) message.setText(error);
    }

    private static void enable(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int index = 0; index < group.getChildCount(); index++) enable(group.getChildAt(index), enabled);
        }
    }
}