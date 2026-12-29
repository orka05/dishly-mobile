package com.dishly.ui.requests;

import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.dishly.R;
import com.dishly.domain.model.CategoryRequest;
import com.dishly.domain.model.CategoryRequest.Status;
import com.dishly.ui.NavigationViewModel;
import com.dishly.ui.common.AdminAccess;
import com.google.android.material.tabs.TabLayout;

import java.text.DateFormat;
import java.util.List;

public final class RequestsFragment extends Fragment {
    private RequestsViewModel model;
    private boolean allowed;

    @Override public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup parent, Bundle state) {
        ContextThemeWrapper theme = new ContextThemeWrapper(requireContext(), R.style.Theme_Dishly_Catalog);
        return inflater.cloneInContext(theme).inflate(R.layout.fragment_requests, parent, false);
    }

    @Override public void onViewCreated(@NonNull View root, Bundle state) {
        NavigationViewModel nav = new ViewModelProvider(requireActivity()).get(NavigationViewModel.class);
        model = new ViewModelProvider(this).get(RequestsViewModel.class);
        model.review = requireArguments().getBoolean("review");
        allowed = !model.review;
        root.findViewById(R.id.back).setOnClickListener(v -> nav.back());
        ((TextView) root.findViewById(R.id.request_header)).setText(
                model.review ? R.string.catalog_admin : R.string.home_account);
        ((TextView) root.findViewById(R.id.request_heading)).setText(
                model.review ? R.string.request_title : R.string.request_mine);
        root.findViewById(R.id.request_intro).setVisibility(model.review ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.request_add).setVisibility(model.review ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.request_add).setOnClickListener(v -> open(null));
        root.findViewById(R.id.request_retry).setOnClickListener(v -> {
            if (model.review) model.access.check(true);
            else model.load();
        });
        root.findViewById(R.id.request_enable).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 26) {
                startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName()));
            } else {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + requireContext().getPackageName())));
            }
        });
        root.findViewById(R.id.request_sort).setOnClickListener(v -> {
            model.oldest = !model.oldest;
            render();
        });
        EditText search = root.findViewById(R.id.request_search);
        search.setText(model.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable text) {
                model.search = text.toString();
                render();
            }
        });
        TabLayout tabs = root.findViewById(R.id.request_tabs);
        tabs.setVisibility(model.review ? View.VISIBLE : View.GONE);
        for (Status status : Status.values())
            tabs.addTab(tabs.newTab().setText(label(status)), status == model.filter);
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                model.filter = Status.values()[tab.getPosition()];
                render();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
        model.changes.observe(getViewLifecycleOwner(), ignored -> render());
        if (model.review) {
            model.access.observe(getViewLifecycleOwner(), access -> {
                allowed = access == AdminAccess.State.ALLOWED;
                if (allowed) model.load();
                else {
                    model.stop();
                    model.loading = access == AdminAccess.State.CHECKING;
                    model.failed = access == AdminAccess.State.ERROR;
                    render();
                    if (access == AdminAccess.State.DENIED) {
                        Toast.makeText(requireContext(), R.string.catalog_denied, Toast.LENGTH_SHORT).show();
                        nav.reset();
                    }
                }
            });
        } else model.load();
    }

    @Override public void onResume() {
        super.onResume();
        boolean enabled = requireContext().getSystemService(NotificationManager.class).areNotificationsEnabled();
        requireView().findViewById(R.id.request_enable).setVisibility(enabled ? View.GONE : View.VISIBLE);
    }

    private void open(CategoryRequest request) {
        if (!allowed || model.busy || getChildFragmentManager().isStateSaved()
                || getChildFragmentManager().findFragmentByTag("request") != null) return;
        model.edit(request);
        new RequestDialog().showNow(getChildFragmentManager(), "request");
    }

    private void render() {
        View root = requireView();
        LinearLayout group = root.findViewById(R.id.request_rows);
        group.removeAllViews();
        root.findViewById(R.id.request_progress).setVisibility(model.loading ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.request_retry).setVisibility(model.failed ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.request_add).setEnabled(!model.busy && !model.loading && !model.failed);
        TextView empty = root.findViewById(R.id.request_empty);
        empty.setText(model.failed ? R.string.request_failed : R.string.request_empty);
        empty.setVisibility(model.failed ? View.VISIBLE : View.GONE);
        if (!allowed || model.loading || model.failed) return;
        int count = 0;
        for (CategoryRequest row : model.rows) if (row.status == Status.PENDING) count++;
        TabLayout tabs = root.findViewById(R.id.request_tabs);
        if (model.review)
            tabs.getTabAt(0).setText(getString(R.string.request_count, getString(R.string.request_pending), count));
        ((TextView) root.findViewById(R.id.request_sort)).setText(
                model.oldest ? R.string.request_oldest : R.string.request_newest);
        List<CategoryRequest> rows = model.visible();
        empty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
        LayoutInflater inflater = LayoutInflater.from(root.getContext());
        for (CategoryRequest row : rows) {
            View card = inflater.inflate(R.layout.request_row, group, false);
            ((TextView) card.findViewById(R.id.request_title)).setText(row.name);
            ((TextView) card.findViewById(R.id.request_summary)).setText(summary(row));
            ((TextView) card.findViewById(R.id.request_status)).setText(result(requireContext(), row));
            card.setOnClickListener(v -> open(row));
            group.addView(card);
        }
    }

    String summary(CategoryRequest row) {
        return getString(R.string.request_sub, model.ingredient(row), row.author,
                DateFormat.getDateInstance().format(row.createdAt));
    }

    static String result(Context context, CategoryRequest row) {
        String status = context.getString(label(row.status));
        return row.categoryName == null ? status : context.getString(R.string.request_result, status, row.categoryName);
    }

    private static int label(Status status) {
        switch (status) {
            case ACCEPTED: return R.string.request_accepted;
            case REJECTED: return R.string.request_rejected;
            case RECATEGORIZED: return R.string.request_alternative;
            default: return R.string.request_pending;
        }
    }
}
