package kr.co.company.habitpot;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.RatingBar;
import android.widget.TextView;

import java.util.List;

/** 온실 ListView 어댑터: 꽃이 핀 화분 목록 */
public class BloomAdapter extends BaseAdapter {
    private final Context context;
    private final List<Habit> items;

    public BloomAdapter(Context context, List<Habit> items) {
        this.context = context;
        this.items = items;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Habit getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return items.get(position).id; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_bloom, parent, false);
            PlantView pv = convertView.findViewById(R.id.plantView);
            pv.setTouchWiggle(false);
        }
        Habit h = items.get(position);
        ((PlantView) convertView.findViewById(R.id.plantView)).setPlant(1f, PlantView.HEALTH_OK, h.plantType);
        ((TextView) convertView.findViewById(R.id.tvName)).setText(h.name);
        long days = DayUtil.daysBetween(DayUtil.dateOf(h.createdAt), DayUtil.dateOf(h.bloomedAt)) + 1;
        ((TextView) convertView.findViewById(R.id.tvMeta)).setText(
                h.category + " · 심은 지 " + days + "일 만에 개화\n" + DayUtil.pretty(h.bloomedAt)
                        + " · 최고 " + h.bestStreak + "일 연속");
        ((RatingBar) convertView.findViewById(R.id.rbAvg)).setRating(h.avgRating);
        return convertView;
    }
}
