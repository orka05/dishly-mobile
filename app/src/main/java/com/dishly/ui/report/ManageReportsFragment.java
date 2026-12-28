package com.dishly.ui.report;

import android.os.Bundle;
import android.view.View;
import android.view.ViewStub;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.dishly.R;
import com.dishly.domain.model.Report;
import com.dishly.domain.model.ReportReview;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.common.AdminAccess;
import com.google.android.material.tabs.TabLayout;
import java.util.ArrayList;
import java.util.List;

public final class ManageReportsFragment extends Fragment {
    private ManageReportsViewModel model;
    private ReportReviewPanel panel;
    private TabLayout tabs;
    private TextView back, title, notice;
    private ListView list;
    private final ReportAdapter adapter = new ReportAdapter(null);
    private final List<ReportReview> visible = new ArrayList<>();
    private final OnBackPressedCallback closeReview = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { model.select(null); }
    };

    public ManageReportsFragment() { super(R.layout.fragment_reports); }

    @Override public void onViewCreated(View view, Bundle state) {
        model = new ViewModelProvider(this).get(ManageReportsViewModel.class);
        NavigationViewModel navigation = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), closeReview);
        back = view.findViewById(R.id.report_back);
        title = view.findViewById(R.id.reports_title);
        notice = view.findViewById(R.id.report_notice);
        list = view.findViewById(R.id.report_list);
        tabs = view.findViewById(R.id.report_tabs);
        ViewStub stub = view.findViewById(R.id.review_stub);
        panel = new ReportReviewPanel(stub.inflate(), model);
        back.setOnClickListener(v -> {
            if (model.selected == null) navigation.back();
            else model.select(null);
        });
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, row, position, id) -> model.select(visible.get(position)));
        tabs.addTab(tabs.newTab().setText(getString(R.string.mod_active, 0)));
        tabs.addTab(tabs.newTab().setText(R.string.mod_processed));
        tabs.selectTab(tabs.getTabAt(model.processed ? 1 : 0));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                model.processed = tab.getPosition() == 1;
                list.setSelection(0);
                render();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        notice.setOnClickListener(v -> {
            if (model.failed || model.access.getValue() == AdminAccess.State.ERROR)
                model.access.check(true);
        });
        model.changes.observe(getViewLifecycleOwner(), ignored -> render());
        model.notice.observe(getViewLifecycleOwner(), message -> {
            if (message == null) return;
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            model.notice.setValue(null);
        });
        model.access.observe(getViewLifecycleOwner(), access -> {
            if (access == AdminAccess.State.ALLOWED) model.start();
            else {
                model.stop();
                if (access == AdminAccess.State.DENIED) {
                    Toast.makeText(requireContext(), R.string.catalog_denied, Toast.LENGTH_SHORT).show();
                    navigation.back();
                }
            }
        });
        render();
    }

    private void render() {
        boolean detail = model.selected != null;
        closeReview.setEnabled(detail);
        back.setText(detail ? R.string.mod_back : R.string.reports_back);
        title.setText(detail ? ReportLabels.type(model.selected.report.type) : R.string.mod_title);
        tabs.setVisibility(detail || model.rows == null ? View.GONE : View.VISIBLE);
        panel.render();
        visible.clear();
        List<Report> summaries = new ArrayList<>();
        int active = 0;
        if (model.rows != null) {
            for (ReportReview item : model.rows) {
                if (item.report.status == Report.Status.NEW) active++;
                if (model.processed != item.report.decided()) continue;
                visible.add(item);
                summaries.add(item.report);
            }
        }
        tabs.getTabAt(0).setText(getString(R.string.mod_active, active));
        adapter.replace(summaries);
        list.setVisibility(!detail && !visible.isEmpty() ? View.VISIBLE : View.GONE);
        notice.setVisibility(!detail && visible.isEmpty() ? View.VISIBLE : View.GONE);
        boolean error = model.failed || model.access.getValue() == AdminAccess.State.ERROR;
        notice.setText(error ? R.string.report_load_error :
                model.rows == null ? R.string.report_loading : R.string.mod_empty);
    }

    @Override public void onDestroyView() {
        panel.dismiss();
        list.setAdapter(null);
        panel = null;
        list = null;
        tabs = null;
        title = back = notice = null;
        super.onDestroyView();
    }
}
