package kr.co.company.habitpot;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.List;

/** 베란다 GridView 어댑터: 칸마다 PlantView(커스텀 뷰) + 이름 + 연속 일수 + 성장 바 (7장) */
public class PotAdapter extends BaseAdapter {
    private final Context context;
    private final List<Habit> items;

    public PotAdapter(Context context, List<Habit> items) {
        this.context = context;
        this.items = items;
    }

    @Override public int getCount() { return items.size(); }
    @Override public Habit getItem(int position) { return items.get(position); }
    @Override public long getItemId(int position) { return items.get(position).id; }

    static class ViewHolder {
        PlantView plant;
        TextView name, streak, status;
        ProgressBar growth;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        ViewHolder vh;
        if (convertView == null) {
            convertView = LayoutInflater.from(context).inflate(R.layout.item_pot, parent, false);
            vh = new ViewHolder();
            vh.plant = convertView.findViewById(R.id.plantView);
            vh.name = convertView.findViewById(R.id.tvName);
            vh.streak = convertView.findViewById(R.id.tvStreak);
            vh.status = convertView.findViewById(R.id.tvStatus);
            vh.growth = convertView.findViewById(R.id.pbGrowth);
            // 그리드 안에서는 칸 전체가 클릭되도록 PlantView 터치를 끈다
            vh.plant.setTouchWiggle(false);
            convertView.setTag(vh);
        } else {
            vh = (ViewHolder) convertView.getTag();
        }

        Habit h = items.get(position);
        vh.plant.setPlant(h.growth(), h.health(), h.plantType);
        vh.name.setText(h.name);
        vh.streak.setText(h.streak > 0 ? h.streak + "일 연속" : "연속 기록 없음");
        SystemBars.iconStart(vh.streak, h.streak > 0 ? R.drawable.ic_flame : 0, 13, context.getColor(R.color.pot));
        vh.growth.setMax(h.goalDays);
        vh.growth.setProgress(h.total);

        if (h.checkedToday) {
            setStatus(vh.status, "오늘 완료", R.drawable.ic_check_circle, R.color.leaf);
        } else if (h.health() == PlantView.HEALTH_WILTED) {
            setStatus(vh.status, "시듦", R.drawable.ic_wilt, R.color.wilt);
        } else if (h.health() == PlantView.HEALTH_THIRSTY) {
            setStatus(vh.status, "목마름", R.drawable.ic_alert, R.color.warn);
        } else {
            setStatus(vh.status, "물 주기 전", R.drawable.ic_drop, R.color.text_sub);
        }
        return convertView;
    }

    /** 상태 글자 + 같은 색 선 아이콘 */
    private void setStatus(TextView tv, String text, int icon, int colorRes) {
        int color = context.getColor(colorRes);
        tv.setText(text);
        tv.setTextColor(color);
        SystemBars.iconStart(tv, icon, 14, color);
    }
}
