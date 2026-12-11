package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.view.ActionMode;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/**
 * 베란다 탭: 자라는 중인 화분들을 GridView 로 보여준다. (7장 프래그먼트 + 그리드뷰)
 * 화분을 길게 누르면 컨텍스트 액션 모드(5장)가 시작돼 여러 화분을 골라
 * "한꺼번에 물 주기" 하거나 "치우기" 할 수 있다.
 */
public class ShelfFragment extends Fragment {
    private static final int ACTION_WATER = 1;
    private static final int ACTION_DELETE = 2;

    private final List<Habit> items = new ArrayList<>();
    private PotAdapter adapter;
    private HabitDbHelper db;
    private GridView grid;

    public ShelfFragment() { }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_shelf, container, false);
        db = HabitDbHelper.getInstance(requireContext());

        grid = view.findViewById(R.id.gridPots);
        grid.setEmptyView(view.findViewById(R.id.emptyShelf));
        adapter = new PotAdapter(requireContext(), items);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                Intent intent = new Intent(getActivity(), DetailActivity.class);
                intent.putExtra(DetailActivity.EXTRA_HABIT_ID, items.get(position).id);
                startActivity(intent);
            }
        });

        // 5장: 컨텍스트 액션 모드 (길게 누르면 여러 개 선택)
        grid.setChoiceMode(AbsListView.CHOICE_MODE_MULTIPLE_MODAL);
        grid.setMultiChoiceModeListener(new AbsListView.MultiChoiceModeListener() {
            @Override
            public boolean onCreateActionMode(ActionMode mode, Menu menu) {
                menu.add(0, ACTION_WATER, 0, "한꺼번에 물 주기")
                        .setIcon(tinted(R.drawable.ic_drop))
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM | MenuItem.SHOW_AS_ACTION_WITH_TEXT);
                menu.add(0, ACTION_DELETE, 1, "치우기")
                        .setIcon(tinted(R.drawable.ic_trash))
                        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                return true;
            }

            @Override
            public void onItemCheckedStateChanged(ActionMode mode, int position, long id, boolean checked) {
                mode.setTitle(grid.getCheckedItemCount() + "개 선택");
            }

            @Override
            public boolean onPrepareActionMode(ActionMode mode, Menu menu) {
                return false;
            }

            @Override
            public boolean onActionItemClicked(ActionMode mode, MenuItem item) {
                List<Habit> selected = selectedHabits();
                if (item.getItemId() == ACTION_WATER) {
                    waterAll(selected);
                    mode.finish();
                    return true;
                } else if (item.getItemId() == ACTION_DELETE) {
                    confirmDelete(selected, mode);
                    return true;
                }
                return false;
            }

            @Override
            public void onDestroyActionMode(ActionMode mode) { }
        });
        return view;
    }

    private android.graphics.drawable.Drawable tinted(int res) {
        android.graphics.drawable.Drawable d = requireContext().getDrawable(res).mutate();
        d.setTint(requireContext().getColor(R.color.text_main));
        return d;
    }

    private List<Habit> selectedHabits() {
        List<Habit> list = new ArrayList<>();
        android.util.SparseBooleanArray checked = grid.getCheckedItemPositions();
        for (int i = 0; i < checked.size(); i++) {
            if (checked.valueAt(i) && checked.keyAt(i) < items.size()) list.add(items.get(checked.keyAt(i)));
        }
        return list;
    }

    /** 고른 화분 중 오늘 아직 물을 안 받은 것에 물 주기 (만족도·메모 없이) */
    private void waterAll(List<Habit> selected) {
        int watered = 0, xp = 0, bloomed = 0, before = -1, after = -1;
        for (Habit h : selected) {
            Garden.Result r = Garden.water(requireContext(), h.id, 0f, "");
            if (!r.watered) continue;
            watered++;
            xp += r.xpGained;
            if (r.bloomed) bloomed++;
            if (before < 0) before = r.levelBefore;
            after = r.levelAfter;
        }
        reload();
        refreshHeader();
        NotificationHelper.cancelReminderNotification(requireContext());
        if (watered == 0) {
            Toast.makeText(getActivity(), "고른 화분은 오늘 이미 물을 마셨어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        String msg = "화분 " + watered + "개에 물을 줬어요. +" + xp + " XP";
        if (bloomed > 0) msg += "\n" + bloomed + "개가 꽃을 피워 온실로 옮겼어요!";
        Toast.makeText(getActivity(), msg, Toast.LENGTH_LONG).show();
        if (after > before && getActivity() != null) Garden.showLevelUp(getActivity(), before, after);
    }

    private void confirmDelete(final List<Habit> selected, final ActionMode mode) {
        new AlertDialog.Builder(requireContext())
                .setTitle("화분 " + selected.size() + "개를 치울까요?")
                .setMessage("물 주기 기록도 함께 사라져요. 쌓은 경험치는 그대로 남아요.")
                .setPositiveButton("치우기", (d, w) -> {
                    for (Habit h : selected) db.deleteHabit(h.id);
                    mode.finish();
                    reload();
                    refreshHeader();
                })
                .setNegativeButton("취소", null)
                .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    public void reload() {
        if (adapter == null) return;
        items.clear();
        items.addAll(db.getGrowing());
        adapter.notifyDataSetChanged();
    }

    private void refreshHeader() {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshHeader();
    }
}
