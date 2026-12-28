package com.dishly.ui.report;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.dishly.R;
import com.dishly.ui.recipe.RecipePage;
import com.dishly.domain.model.Report;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.bottomsheet.BottomSheetBehavior;

import java.util.ArrayList;
import java.util.List;

public final class ReportBottomSheet extends BottomSheetDialogFragment {
    public ReportBottomSheet() { super(R.layout.sheet_report); }

    public static void open(FragmentManager manager, Report.Target target) {
        if (manager.isStateSaved() || manager.findFragmentByTag("report") != null) return;
        Bundle args = new Bundle();
        args.putString("type", target.type.name());
        args.putString("owner", target.owner);
        args.putString("comment", target.comment);
        args.putString("recipeId", target.recipeId);
        args.putString("preview", target.preview);
        args.putByteArray("photo", target.photo);
        ReportBottomSheet sheet = new ReportBottomSheet();
        sheet.setArguments(args);
        sheet.showNow(manager, "report");
    }

    @Override public void onStart() {
        super.onStart();
        BottomSheetDialog dialog = (BottomSheetDialog) requireDialog();
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    @Override public void onViewCreated(View view, Bundle state) {
        Bundle args = requireArguments();
        Report.Target target = new Report.Target(args.getString("recipeId"), Report.Type.valueOf(args.getString("type")),
                args.getString("owner"), args.getString("comment"), args.getString("preview"),
                args.getByteArray("photo"));
        ReportViewModel model = new ViewModelProvider(this).get(ReportViewModel.class);
        TextView title = view.findViewById(R.id.report_title);
        title.setText(ReportLabels.title(target.type));
        View close = view.findViewById(R.id.report_close);
        close.setOnClickListener(v -> dismiss());
        TextView preview = view.findViewById(R.id.report_preview);
        preview.setText(target.preview);
        ImageView image = view.findViewById(R.id.report_image);
        if (target.photo != null) Glide.with(this).load(target.photo).centerCrop().into(image);
        else if (target.type == Report.Type.COMMENT) image.setVisibility(View.GONE);
        else Glide.with(this).load(RecipePage.coverPhoto(RecipePage.find(requireContext(), target.recipeId))).centerCrop().into(image);

        Spinner reasons = view.findViewById(R.id.report_reasons);
        Report.Reason[] choices = target.type.reasons();
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.report_choose));
        for (Report.Reason reason : choices) labels.add(getString(ReportLabels.reason(reason)));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), R.layout.report_choice, labels);
        reasons.setAdapter(adapter);
        TextView label = view.findViewById(R.id.report_details_label);
        EditText details = view.findViewById(R.id.report_details);
        View submit = view.findViewById(R.id.report_submit);
        Runnable refresh = () -> {
            int index = reasons.getSelectedItemPosition() - 1;
            label.setText(index >= 0 && choices[index] == Report.Reason.OTHER
                    ? R.string.report_required : R.string.report_details);
            submit.setEnabled(!model.busy && index >= 0
                    && choices[index].validDetails(details.getText().toString()));
            reasons.setEnabled(!model.busy);
            details.setEnabled(!model.busy);
            close.setEnabled(!model.busy);
            setCancelable(!model.busy);
            view.findViewById(R.id.report_progress).setVisibility(model.busy ? View.VISIBLE : View.GONE);
        };
        reasons.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int position, long id) { refresh.run(); }
            @Override public void onNothingSelected(AdapterView<?> p) { refresh.run(); }
        });
        details.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable text) { refresh.run(); }
        });
        submit.setOnClickListener(v -> {
            model.submit(target, choices[reasons.getSelectedItemPosition() - 1],
                    details.getText().toString().trim());
            refresh.run();
        });
        refresh.run();
        model.result.observe(getViewLifecycleOwner(), message -> {
            if (message == null) return;
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            model.result.setValue(null);
            if (message == R.string.report_failed) refresh.run();
            else dismissAllowingStateLoss();
        });
    }
}
