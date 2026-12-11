package kr.co.company.habitpot;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.view.ContextMenu;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * 친구 화면.
 * - 내 친구 코드: 복사(클립보드) / 보내기(암시적 인텐트 ACTION_SEND, 8장)
 * - 코드로 친구 추가 → 작업 스레드에서 서버 확인 (11장)
 * - 친구 목록(ListView + 커스텀 어댑터, 7장). 누르면 친구 베란다, 길게 누르면 친구 삭제(컨텍스트 메뉴, 5장)
 * - 받은 응원 목록 (DB 커서, 12장)
 */
public class FriendsActivity extends AppCompatActivity {
    private static final int MENU_REMOVE = 1;

    private final List<String[]> friends = new ArrayList<>();
    private FriendAdapter adapter;
    private HabitDbHelper db;
    private TextView tvInbox, tvFriendsLabel;
    private EditText etCode;
    private Button btnAdd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friends);
        ListView list = findViewById(R.id.listFriends);
        SystemBars.setupSubScreen(this, list);
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(R.string.title_friends);
        db = HabitDbHelper.getInstance(this);

        if (!FriendStore.isEnabled()) {
            list.setVisibility(View.GONE);
            findViewById(R.id.setupCard).setVisibility(View.VISIBLE);
            return;
        }

        View header = LayoutInflater.from(this).inflate(R.layout.friends_header, list, false);
        list.addHeaderView(header, null, false);
        adapter = new FriendAdapter();
        list.setAdapter(adapter);

        final String myCode = Account.friendCode(this);
        ((TextView) header.findViewById(R.id.tvMyCode)).setText(myCode);
        header.findViewById(R.id.btnCopy).setOnClickListener(v -> {
            ClipboardManager cm = getSystemService(ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("친구 코드", myCode));
            Toast.makeText(this, "친구 코드를 복사했어요.", Toast.LENGTH_SHORT).show();
        });
        header.findViewById(R.id.btnShareCode).setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, "습관 화분에서 같이 베란다 키워요! 내 친구 코드는 " + myCode + " 예요.");
            startActivity(Intent.createChooser(send, "친구 코드 보내기"));
        });

        etCode = header.findViewById(R.id.etCode);
        btnAdd = header.findViewById(R.id.btnAddFriend);
        btnAdd.setOnClickListener(v -> addFriend());

        tvInbox = header.findViewById(R.id.tvInbox);
        tvInbox.setOnClickListener(v -> showInbox());
        tvFriendsLabel = header.findViewById(R.id.tvFriendsLabel);

        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                String[] f = (String[]) parent.getItemAtPosition(position);
                Intent intent = new Intent(FriendsActivity.this, FriendVerandaActivity.class);
                intent.putExtra(FriendVerandaActivity.EXTRA_CODE, f[0]);
                intent.putExtra(FriendVerandaActivity.EXTRA_NAME, f[1]);
                startActivity(intent);
            }
        });
        registerForContextMenu(list);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adapter == null) return;
        reload();
        FriendStore.get(this).syncInbox((fresh, error) -> {
            if (fresh != null && fresh > 0) {
                Toast.makeText(this, "새 응원 " + fresh + "개가 도착했어요.", Toast.LENGTH_SHORT).show();
                reload();
            }
        });
    }

    private void reload() {
        friends.clear();
        friends.addAll(db.getFriends());
        adapter.notifyDataSetChanged();
        tvFriendsLabel.setText(friends.isEmpty() ? getString(R.string.friend_list_empty)
                : getString(R.string.friend_list) + " " + friends.size());
        Cursor c = db.inboxCursor();
        int n = c.getCount();
        c.close();
        tvInbox.setText(n == 0 ? "받은 응원이 아직 없어요" : "받은 응원 " + n + "개 보기");
        tvInbox.setEnabled(n > 0);
    }

    private void addFriend() {
        String code = etCode.getText().toString().trim();
        if (code.length() != 6) {
            etCode.setError("코드 6자리를 넣어 주세요");
            return;
        }
        btnAdd.setEnabled(false);
        FriendStore.get(this).addFriend(code, (v, error) -> {
            btnAdd.setEnabled(true);
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                return;
            }
            etCode.setText("");
            reload();
            Toast.makeText(this, v.nickname + "님을 친구로 추가했어요.", Toast.LENGTH_SHORT).show();
        });
    }

    /** 받은 응원: DB 커서를 문자열 목록으로 바꿔 대화상자에 */
    private void showInbox() {
        Cursor c = db.inboxCursor();
        List<String> lines = new ArrayList<>();
        while (c.moveToNext()) {
            String line = FriendStore.describe(c.getString(c.getColumnIndexOrThrow("kind")),
                    c.getString(c.getColumnIndexOrThrow("from_name")),
                    c.getString(c.getColumnIndexOrThrow("pot_name")),
                    c.getString(c.getColumnIndexOrThrow("message")));
            lines.add(line + "\n" + DayUtil.pretty(c.getLong(c.getColumnIndexOrThrow("created_at"))));
        }
        c.close();
        new AlertDialog.Builder(this)
                .setTitle("받은 응원")
                .setItems(lines.toArray(new String[0]), null)
                .setPositiveButton("닫기", null)
                .show();
    }

    // ───────────── 5장: 컨텍스트 메뉴 (친구 삭제) ─────────────
    @Override
    public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
        super.onCreateContextMenu(menu, v, menuInfo);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
        Object item = ((ListView) v).getItemAtPosition(info.position);
        if (!(item instanceof String[])) return;
        menu.setHeaderTitle(((String[]) item)[1]);
        menu.add(0, MENU_REMOVE, 0, "친구 삭제");
    }

    @Override
    public boolean onContextItemSelected(MenuItem item) {
        if (item.getItemId() != MENU_REMOVE) return super.onContextItemSelected(item);
        AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) item.getMenuInfo();
        final String[] f = (String[]) ((ListView) findViewById(R.id.listFriends)).getItemAtPosition(info.position);
        new AlertDialog.Builder(this)
                .setTitle(f[1] + "님을 친구에서 삭제할까요?")
                .setPositiveButton("삭제", (d, w) -> {
                    db.removeFriend(f[0]);
                    reload();
                })
                .setNegativeButton("취소", null)
                .show();
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private class FriendAdapter extends BaseAdapter {
        @Override public int getCount() { return friends.size(); }
        @Override public String[] getItem(int position) { return friends.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(FriendsActivity.this).inflate(R.layout.item_friend, parent, false);
            }
            String[] f = getItem(position);
            TextView initial = convertView.findViewById(R.id.tvInitial);
            initial.setText(f[1].substring(0, 1));
            int[] pastel = {R.color.peach, R.color.sky, R.color.butter, R.color.lilac, R.color.leaf_light};
            initial.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(pastel[position % pastel.length])));
            ((TextView) convertView.findViewById(R.id.tvFriendName)).setText(f[1]);
            ((TextView) convertView.findViewById(R.id.tvFriendCode)).setText(f[0]);
            return convertView;
        }
    }
}
