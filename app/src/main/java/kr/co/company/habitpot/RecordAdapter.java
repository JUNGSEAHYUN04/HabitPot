package kr.co.company.habitpot;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.RatingBar;
import android.widget.TextView;

import java.util.List;

/** 상세 화면 하단의 물 주기 기록 ListView 어댑터 */
public class RecordAdapter extends BaseAdapter {
    private final Context context;
    private final List<CheckIn> items;

    public RecordAdapter(Context context, List<CheckIn> items) {
        this.context = context;
        this.items = items;
    }

    @Override public int getCount() { return items.size(); }
    @Override public CheckIn getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return items.get(position).id; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_record, parent, false);
        }
        CheckIn c = items.get(position);
        ((TextView) convertView.findViewById(R.id.tvDay)).setText(DayUtil.pretty(c.day));
        ((RatingBar) convertView.findViewById(R.id.rbRating)).setRating(c.rating);
        TextView memo = convertView.findViewById(R.id.tvMemo);
        if (c.memo == null || c.memo.isEmpty()) {
            memo.setVisibility(View.GONE);
        } else {
            memo.setVisibility(View.VISIBLE);
            memo.setText(c.memo);
        }
        return convertView;
    }
}
