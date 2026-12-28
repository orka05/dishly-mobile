package com.dishly.ui.report;

import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.BaseAdapter;
import android.widget.TextView;
import com.dishly.R;
import com.dishly.domain.model.Report;
import java.text.DateFormat;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

final class ReportAdapter extends BaseAdapter {
    private final Consumer<String> withdraw;
    private List<Report> reports = Collections.emptyList();

    ReportAdapter(Consumer<String> withdraw) { this.withdraw = withdraw; }

    void replace(List<Report> data) {
        reports = data == null ? Collections.emptyList() : data;
        notifyDataSetChanged();
    }

    @Override public int getCount() { return reports.size(); }
    @Override public Report getItem(int position) { return reports.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override public View getView(int position, View view, ViewGroup parent) {
        if (view == null) view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report, parent, false);
        Report row = getItem(position);
        TextView type = view.findViewById(R.id.report_type);
        String date = row.created == null ? "" : DateFormat.getDateInstance().format(row.created);
        type.setText(parent.getContext().getString(R.string.report_meta,
                parent.getContext().getString(ReportLabels.type(row.type)), date));
        TextView title = view.findViewById(R.id.report_preview);
        title.setText(row.preview);
        TextView reason = view.findViewById(R.id.report_reason);
        reason.setText(ReportLabels.reason(row.reason));
        TextView rejection = view.findViewById(R.id.report_rejection);
        rejection.setText(row.rejection);
        rejection.setVisibility(row.status == Report.Status.REJECTED && row.rejection != null
                ? View.VISIBLE : View.GONE);
        TextView status = view.findViewById(R.id.report_status);
        status.setText(ReportLabels.status(row.status));
        int color;
        switch (row.status) {
            case NEW: color = 0xffa04300; break;
            case ACCEPTED: color = 0xff20683d; break;
            case REJECTED: color = 0xffad2525; break;
            default: color = 0xff595552;
        }
        status.setTextColor(color);
        GradientDrawable badge = new GradientDrawable();
        badge.setCornerRadius(1000);
        badge.setColor((color & 0xffffff) | 0x19000000);
        status.setBackground(badge);
        View button = view.findViewById(R.id.report_withdraw);
        button.setVisibility(withdraw != null && row.canWithdraw() ? View.VISIBLE : View.GONE);
        if (withdraw != null) button.setOnClickListener(v -> withdraw.accept(row.id));
        return view;
    }
}
