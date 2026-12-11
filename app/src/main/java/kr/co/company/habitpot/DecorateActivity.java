package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/**
 * 베란다 꾸미기 화면.
 * - 위: 지금 베란다 모습(VerandaView). 아래: 오브젝트 그리드(GridView + BaseAdapter, 7장)
 * - 해금된 오브젝트를 누르면 팝업 메뉴(놓기/치우기/설명, 5장)
 * - 잠긴 오브젝트를 누르면 해금 레벨을 알려주고 장면에 미리 보여준다
 * - 옵션 메뉴 "모두 치우기"
 * - 놓은 개수를 setResult 로 메인 화면에 돌려준다 (8장 액티비티에서 결과 받기)
 * - 화면을 돌려도 미리보기 중인 오브젝트가 유지되도록 onSaveInstanceState / onRestoreInstanceState (8장)
 */
public class DecorateActivity extends AppCompatActivity {
    public static final String RESULT_PLACED = "result_placed";
    private static final String STATE_PREVIEW = "preview";

    private VerandaView veranda;
    private DecorAdapter adapter;
    private TextView tvUnlocked;
    private int level;
    private Decor previewing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_decorate);
        SystemBars.setupSubScreen(this, findViewById(R.id.content));
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(R.string.title_decorate);

        HabitDbHelper db = HabitDbHelper.getInstance(this);
        Level lv = Level.of(db.totalXp());
        level = lv.level;
        Prefs.get(this).edit().putInt(Prefs.SEEN_LEVEL, level).apply();   // 새 오브젝트 알림 점 끄기

        veranda = findViewById(R.id.veranda);
        veranda.setPlants(db.getGrowing());
        veranda.reloadDecor();

        ((TextView) findViewById(R.id.tvLevel)).setText("Lv." + lv.level);
        ((TextView) findViewById(R.id.tvLevelTitle)).setText(lv.title());
        tvUnlocked = findViewById(R.id.tvUnlocked);
        int unlocked = 0;
        for (Decor d : Decor.ALL) if (d.unlocked(level)) unlocked++;
        tvUnlocked.setText("해금 " + unlocked + " / " + Decor.ALL.size());

        GridView grid = findViewById(R.id.gridDecor);
        adapter = new DecorAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View v, int position, long id) {
                onDecorClick(v, Decor.ALL.get(position));
            }
        });

        setResultPlaced();
    }

    private void onDecorClick(View anchor, final Decor d) {
        if (!d.unlocked(level)) {
            previewing = d;
            veranda.setPreview(d);
            Toast.makeText(this, "Lv." + d.level + "이 되면 쓸 수 있어요. 미리 보여드릴게요!",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        clearPreview();

        // 5장: 팝업 메뉴
        PopupMenu popup = new PopupMenu(this, anchor);
        final boolean placed = Decor.isPlaced(this, d);
        popup.getMenu().add(0, 1, 0, placed ? "베란다에서 치우기" : "베란다에 놓기");
        popup.getMenu().add(0, 2, 1, "설명 보기");
        popup.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                if (item.getItemId() == 1) {
                    if (placed) {
                        Decor.remove(DecorateActivity.this, d.slot);
                    } else {
                        Decor old = Decor.placed(DecorateActivity.this, d.slot);
                        Decor.place(DecorateActivity.this, d);
                        if (old != null) {
                            Toast.makeText(DecorateActivity.this, "「" + old.name + "」 대신 「" + d.name + "」을(를) 놓았어요.",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                    refresh();
                } else {
                    new AlertDialog.Builder(DecorateActivity.this)
                            .setTitle(d.name)
                            .setMessage(d.desc + "\n\nLv." + d.level + "에 해금 · 자리: " + slotName(d.slot))
                            .setPositiveButton("확인", null)
                            .show();
                }
                return true;
            }
        });
        popup.show();
    }

    private void clearPreview() {
        previewing = null;
        veranda.setPreview(null);
    }

    private void refresh() {
        veranda.reloadDecor();
        adapter.notifyDataSetChanged();
        setResultPlaced();
    }

    private void setResultPlaced() {
        Intent data = new Intent();
        data.putExtra(RESULT_PLACED, Decor.placedCount(this));
        setResult(RESULT_OK, data);
    }

    static String slotName(String slot) {
        switch (slot) {
            case Decor.SLOT_WALL: return "벽";
            case Decor.SLOT_HANG: return "천장";
            case Decor.SLOT_RUG: return "바닥 러그";
            case Decor.SLOT_LEFT: return "왼쪽 바닥";
            case Decor.SLOT_RIGHT: return "오른쪽 바닥";
            default: return "친구";
        }
    }

    // ───────────── 8장: 상태 저장 / 복원 ─────────────
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (previewing != null) outState.putString(STATE_PREVIEW, previewing.id);
    }

    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        Decor d = Decor.byId(savedInstanceState.getString(STATE_PREVIEW, ""));
        if (d != null) {
            previewing = d;
            veranda.setPreview(d);
        }
    }

    // ───────────── 5장: 옵션 메뉴 ─────────────
    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        menu.add(0, 1, 0, R.string.menu_clear_decor);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        } else if (item.getItemId() == 1) {
            new AlertDialog.Builder(this)
                    .setTitle("베란다를 비울까요?")
                    .setMessage("놓아 둔 오브젝트를 모두 치워요. 해금은 그대로 남아 있어요.")
                    .setPositiveButton("모두 치우기", (d, w) -> {
                        Decor.clearAll(this);
                        clearPreview();
                        refresh();
                    })
                    .setNegativeButton("취소", null)
                    .show();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    /** 오브젝트 그리드 어댑터 */
    private class DecorAdapter extends BaseAdapter {
        @Override public int getCount() { return Decor.ALL.size(); }
        @Override public Decor getItem(int position) { return Decor.ALL.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(DecorateActivity.this).inflate(R.layout.item_decor, parent, false);
            }
            Decor d = getItem(position);
            boolean unlocked = d.unlocked(level);
            boolean placed = Decor.isPlaced(DecorateActivity.this, d);
            ((DecorView) convertView.findViewById(R.id.decorIcon)).setDecor(d, !unlocked);
            convertView.findViewById(R.id.circle).setSelected(placed);
            convertView.findViewById(R.id.ivLock).setVisibility(unlocked ? View.GONE : View.VISIBLE);
            convertView.findViewById(R.id.ivPlaced).setVisibility(placed ? View.VISIBLE : View.GONE);
            TextView name = convertView.findViewById(R.id.tvName);
            TextView sub = convertView.findViewById(R.id.tvSub);
            name.setText(d.name);
            name.setTextColor(getColor(unlocked ? R.color.text_main : R.color.text_hint));
            sub.setText(unlocked ? (placed ? "놓는 중" : slotName(d.slot)) : "Lv." + d.level);
            sub.setTextColor(getColor(placed ? R.color.leaf : R.color.text_hint));
            convertView.setContentDescription(d.name + (unlocked ? "" : ", 레벨 " + d.level + "에 해금"));
            return convertView;
        }
    }
}
