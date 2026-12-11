package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/** 베란다 탭: 자라는 중인 화분들을 GridView 로 보여준다. (7장 프래그먼트 + 그리드뷰) */
public class ShelfFragment extends Fragment {
    private static final int GROUP_SHELF = 1;
    private static final int MENU_RENAME = 1;
    private static final int MENU_CANCEL_TODAY = 2;
    private static final int MENU_DELETE = 3;

    private final List<Habit> items = new ArrayList<>();
    private PotAdapter adapter;
    private HabitDbHelper db;

    public ShelfFragment() { }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_shelf, container, false);
        db = HabitDbHelper.getInstance(requireContext());

        GridView grid = view.findViewById(R.id.gridPots);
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
        registerForContextMenu(grid);   // 길게 누르면 컨텍스트 메뉴 (5장)
        return view;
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

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        Habit h = items.get(info.position);
        menu.setHeaderTitle("🪴 " + h.name);
        menu.add(GROUP_SHELF, MENU_RENAME, 0, "✏️ 이름 바꾸기");
        if (h.checkedToday) menu.add(GROUP_SHELF, MENU_CANCEL_TODAY, 1, "↩️ 오늘 물 준 기록 취소");
        menu.add(GROUP_SHELF, MENU_DELETE, 2, "🗑 화분 치우기");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        if (item.getGroupId() != GROUP_SHELF) return super.onContextItemSelected(item);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        final Habit h = items.get(info.position);

        if (item.getItemId() == MENU_RENAME) {
            final EditText input = new EditText(requireContext());
            input.setText(h.name);
            input.setSelection(h.name.length());
            new AlertDialog.Builder(requireContext())
                    .setTitle("화분 이름 바꾸기")
                    .setView(input)
                    .setPositiveButton("바꾸기", (d, w) -> {
                        String name = input.getText().toString().trim();
                        if (!name.isEmpty()) {
                            db.rename(h.id, name);
                            reload();
                        }
                    })
                    .setNegativeButton("취소", null)
                    .show();
            return true;
        } else if (item.getItemId() == MENU_CANCEL_TODAY) {
            db.cancelToday(h.id);
            reload();
            refreshHeader();
            Toast.makeText(getActivity(), "오늘 기록을 취소했어요.", Toast.LENGTH_SHORT).show();
            return true;
        } else if (item.getItemId() == MENU_DELETE) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("화분을 치울까요?")
                    .setMessage("「" + h.name + "」의 물 주기 기록 " + h.total + "개도 함께 사라져요.")
                    .setPositiveButton("치우기", (d, w) -> {
                        db.deleteHabit(h.id);
                        reload();
                        refreshHeader();
                    })
                    .setNegativeButton("취소", null)
                    .show();
            return true;
        }
        return super.onContextItemSelected(item);
    }

    private void refreshHeader() {
        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshHeader();
    }
}
