package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.List;

/** 온실 탭: 꽃이 핀(목표를 달성한) 습관들을 ListView 로 보여준다. */
public class GreenhouseFragment extends Fragment {
    private static final int GROUP_GREENHOUSE = 2;
    private static final int MENU_SHARE = 1;
    private static final int MENU_DELETE = 2;

    private final List<Habit> items = new ArrayList<>();
    private BloomAdapter adapter;
    private HabitDbHelper db;

    public GreenhouseFragment() { }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_greenhouse, container, false);
        db = HabitDbHelper.getInstance(requireContext());

        ListView list = view.findViewById(R.id.listBloom);
        list.setEmptyView(view.findViewById(R.id.emptyGreenhouse));
        adapter = new BloomAdapter(requireContext(), items);
        list.setAdapter(adapter);
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                Intent intent = new Intent(getActivity(), DetailActivity.class);
                intent.putExtra(DetailActivity.EXTRA_HABIT_ID, items.get(position).id);
                startActivity(intent);
            }
        });
        registerForContextMenu(list);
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
        items.addAll(db.getBloomed());
        adapter.notifyDataSetChanged();
    }

    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        menu.setHeaderTitle("" + items.get(info.position).name);
        menu.add(GROUP_GREENHOUSE, MENU_SHARE, 0, "자랑하기");
        menu.add(GROUP_GREENHOUSE, MENU_DELETE, 1, "온실에서 빼기");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        if (item.getGroupId() != GROUP_GREENHOUSE) return super.onContextItemSelected(item);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        final Habit h = items.get(info.position);
        if (item.getItemId() == MENU_SHARE) {
            startActivity(DetailActivity.shareIntent(h));   // 암시적 인텐트 (8장)
            return true;
        } else if (item.getItemId() == MENU_DELETE) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("온실에서 뺄까요?")
                    .setMessage("「" + h.name + "」과(와) 모든 기록이 삭제돼요.")
                    .setPositiveButton("삭제", (d, w) -> {
                        db.deleteHabit(h.id);
                        reload();
                        if (getActivity() instanceof MainActivity) ((MainActivity) getActivity()).refreshHeader();
                    })
                    .setNegativeButton("취소", null)
                    .show();
            return true;
        }
        return super.onContextItemSelected(item);
    }
}
