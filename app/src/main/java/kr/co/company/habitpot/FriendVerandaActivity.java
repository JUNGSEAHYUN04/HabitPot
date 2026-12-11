package kr.co.company.habitpot;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.List;

/**
 * 친구 베란다에 놀러 가기.
 * - 친구가 올린 베란다(화분 + 꾸미기 + 레벨)를 홈과 같은 VerandaView 로 보여준다
 * - 화분을 누르면 응원 물방울 주기 (화분마다 하루 한 번). 친구는 받을 때 경험치 +3
 * - 응원 남기기: 미리 준비한 말 고르기 또는 직접 쓰기 (목록 대화상자, 5장)
 * - 콕 찌르기: 오늘 아직 물을 못 받은 화분을 골라 알려주기
 */
public class FriendVerandaActivity extends AppCompatActivity {
    public static final String EXTRA_CODE = "friend_code";
    public static final String EXTRA_NAME = "friend_name";
    private static final String[] CHEERS = {
            "오늘도 화이팅!", "베란다가 점점 예뻐져요", "꾸준함이 멋져요", "같이 꽃 피워요", "직접 쓰기"};

    private String code, name;
    private FriendStore.FriendVeranda data;
    private VerandaView veranda;
    private View stateCard, pbLoading;
    private TextView tvState, tvHeadline, tvLevelTitle, tvPercent, tvNudgeDesc;
    private ProgressBar pbXp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_veranda);
        SystemBars.setupSubScreen(this, findViewById(R.id.bottomCard));
        code = getIntent().getStringExtra(EXTRA_CODE);
        name = getIntent().getStringExtra(EXTRA_NAME);
        if (getSupportActionBar() != null) getSupportActionBar().setTitle("");

        veranda = findViewById(R.id.veranda);
        stateCard = findViewById(R.id.stateCard);
        pbLoading = findViewById(R.id.pbLoading);
        tvState = findViewById(R.id.tvState);
        tvHeadline = findViewById(R.id.tvHeadline);
        tvLevelTitle = findViewById(R.id.tvLevelTitle);
        tvPercent = findViewById(R.id.tvPercent);
        tvNudgeDesc = findViewById(R.id.tvNudgeDesc);
        pbXp = findViewById(R.id.pbXp);
        tvHeadline.setText(name + "님의\n베란다");

        // 제목·바텀 카드가 장면 위에 겹친다 → 가려지는 높이를 장면에 알려 준다
        final View header = findViewById(R.id.header), bottom = findViewById(R.id.bottomCard);
        View.OnLayoutChangeListener sync = (v, l, t, r, b, ol, ot, or, ob) -> {
            int top = header.getBottom() - header.getPaddingBottom() / 2;
            int covered = veranda.getHeight() - bottom.getTop();
            veranda.setSceneInsets(top, covered);
            stateCard.setTranslationY((top - covered) / 2f);
        };
        header.addOnLayoutChangeListener(sync);
        bottom.addOnLayoutChangeListener(sync);

        veranda.setOnPotClickListener(this::waterPot);
        findViewById(R.id.tileCheer).setOnClickListener(v -> cheer());
        findViewById(R.id.tileNudge).setOnClickListener(v -> nudge());
        load();
    }

    private void load() {
        stateCard.setVisibility(View.VISIBLE);
        pbLoading.setVisibility(View.VISIBLE);
        tvState.setText(R.string.loading_veranda);
        FriendStore.get(this).loadVeranda(code, (v, error) -> {
            pbLoading.setVisibility(View.GONE);
            if (error != null) {
                tvState.setText(error);
                return;
            }
            data = v;
            bind();
        });
    }

    private void bind() {
        name = data.nickname;
        Level lv = data.level();
        int thirsty = thirstyPots().size();
        tvHeadline.setText(name + "님의 베란다\n" + (data.pots.isEmpty() ? "아직 화분이 없어요"
                : thirsty == 0 ? "오늘 물을 다 줬어요" : "물 줄 화분이 " + thirsty + "개 남았어요"));
        tvLevelTitle.setText("레벨 " + lv.level + " " + lv.title());
        tvPercent.setText((lv.into * 100 / lv.need) + "%");
        pbXp.setMax(lv.need);
        pbXp.setProgress(lv.into);
        tvNudgeDesc.setText(thirsty == 0 ? "모두 물을 마셨어요" : "목마른 화분 " + thirsty + "개");

        veranda.setPlants(data.pots);
        veranda.setDecor(data.decor);
        if (data.pots.isEmpty()) {
            stateCard.setVisibility(View.VISIBLE);
            tvState.setText("아직 심은 화분이 없어요.\n응원 한마디를 남겨 보세요.");
        } else {
            stateCard.setVisibility(View.GONE);
        }
    }

    private List<Habit> thirstyPots() {
        List<Habit> list = new ArrayList<>();
        if (data != null) for (Habit h : data.pots) if (!h.checkedToday) list.add(h);
        return list;
    }

    /** 화분 누르기 → 응원 물방울 */
    private void waterPot(final Habit pot) {
        final FriendStore store = FriendStore.get(this);
        if (store.sentWaterToday(code, pot.id)) {
            Toast.makeText(this, "오늘은 이 화분에 이미 물방울을 줬어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("「" + pot.name + "」에 응원 물방울을 줄까요?")
                .setMessage(name + "님에게 응원이 전해지고, 받으면 경험치가 조금 올라요.\n화분마다 하루에 한 번 줄 수 있어요.")
                .setPositiveButton("물방울 주기", (d, w) -> store.send(code, FriendStore.KIND_WATER, pot.name, "",
                        (ok, error) -> {
                            if (error != null) {
                                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
                                return;
                            }
                            store.markWaterSent(code, pot.id);
                            Toast.makeText(this, "「" + pot.name + "」에 응원 물방울을 줬어요.", Toast.LENGTH_SHORT).show();
                        }))
                .setNegativeButton("취소", null)
                .show();
    }

    /** 응원 남기기: 목록 대화상자 → "직접 쓰기"면 입력 대화상자 */
    private void cheer() {
        new AlertDialog.Builder(this)
                .setTitle(name + "님에게 응원 남기기")
                .setItems(CHEERS, (d, which) -> {
                    if (which == CHEERS.length - 1) writeCheer();
                    else sendCheer(CHEERS[which]);
                })
                .show();
    }

    private void writeCheer() {
        final EditText input = new EditText(this);
        input.setHint("응원 한마디 (30자)");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(30)});
        new AlertDialog.Builder(this)
                .setTitle("응원 한마디")
                .setView(input)
                .setPositiveButton("보내기", (d, w) -> {
                    String text = input.getText().toString().trim();
                    if (!text.isEmpty()) sendCheer(text);
                })
                .setNegativeButton("취소", null)
                .show();
    }

    private void sendCheer(String text) {
        FriendStore.get(this).send(code, FriendStore.KIND_CHEER, "", text, (ok, error) ->
                Toast.makeText(this, error != null ? error : name + "님에게 응원을 보냈어요.", Toast.LENGTH_SHORT).show());
    }

    /** 콕 찌르기: 목마른 화분 고르기 */
    private void nudge() {
        final List<Habit> thirsty = thirstyPots();
        if (thirsty.isEmpty()) {
            Toast.makeText(this, "오늘은 모든 화분이 물을 마셨어요.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[thirsty.size()];
        for (int i = 0; i < names.length; i++) names[i] = thirsty.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle("어떤 화분이 목마른지 알려 줄까요?")
                .setItems(names, (d, which) -> FriendStore.get(this).send(code, FriendStore.KIND_NUDGE,
                        thirsty.get(which).name, "", (ok, error) ->
                                Toast.makeText(this, error != null ? error : name + "님을 콕 찔렀어요.",
                                        Toast.LENGTH_SHORT).show()))
                .show();
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
