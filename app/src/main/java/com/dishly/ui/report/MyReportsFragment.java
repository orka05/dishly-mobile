package com.dishly.ui.report;

import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.dishly.R;
import com.dishly.ui.NavigationViewModel;

public final class MyReportsFragment extends Fragment {
    public MyReportsFragment() { super(R.layout.fragment_reports); }

    @Override public void onViewCreated(View view, Bundle state) {
        ViewModelProvider activity = new ViewModelProvider(requireActivity());
        MyReportsViewModel model = activity.get(MyReportsViewModel.class);
        view.findViewById(R.id.report_back).setOnClickListener(v ->
                activity.get(NavigationViewModel.class).back());
        ListView list = view.findViewById(R.id.report_list);
        TextView notice = view.findViewById(R.id.report_notice);
        ReportAdapter adapter = new ReportAdapter(id -> new AlertDialog.Builder(requireContext())
                .setMessage(R.string.report_confirm)
                .setPositiveButton(R.string.report_withdraw, (d, which) -> model.withdraw(id))
                .setNegativeButton(android.R.string.cancel, null).show());
        list.setAdapter(adapter);
        list.setEmptyView(notice);
        model.rows.observe(getViewLifecycleOwner(), rows -> {
            adapter.replace(rows);
            notice.setText(rows == null ? R.string.report_loading : R.string.report_empty);
        });
        model.failed.observe(getViewLifecycleOwner(), failed -> {
            if (failed) notice.setText(R.string.report_load_error);
            else if (model.rows.getValue() == null) notice.setText(R.string.report_loading);
            notice.setOnClickListener(failed ? v -> model.retry() : null);
        });
    }
}
