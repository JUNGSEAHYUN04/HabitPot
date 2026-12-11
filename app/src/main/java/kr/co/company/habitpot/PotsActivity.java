package kr.co.company.habitpot;

import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.FragmentTransaction;

/**
 * 내 화분 목록: "키우는 중"(ShelfFragment, GridView) / "꽃 핀 화분"(GreenhouseFragment, ListView)
 * 두 탭을 FragmentTransaction 으로 바꿔 끼운다 (7장 프래그먼트). 고른 탭은 화면을 돌려도 유지 (8장 상태 저장).
 */
public class PotsActivity extends AppCompatActivity {
    private static final String STATE_TAB = "showingShelf";
    private View tabShelf, tabGreenhouse;
    private boolean showingShelf = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pots);
        SystemBars.setupSubScreen(this, findViewById(R.id.fragmentContainer));
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(R.string.title_pots);

        tabShelf = findViewById(R.id.btnTabShelf);
        tabGreenhouse = findViewById(R.id.btnTabGreenhouse);
        tabShelf.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(true);
            }
        });
        tabGreenhouse.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTab(false);
            }
        });
        if (savedInstanceState != null) showingShelf = savedInstanceState.getBoolean(STATE_TAB, true);
        showTab(showingShelf);
    }

    private void showTab(boolean shelf) {
        showingShelf = shelf;
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        ft.replace(R.id.fragmentContainer, shelf ? new ShelfFragment() : new GreenhouseFragment());
        ft.commit();
        tabShelf.setSelected(shelf);
        tabGreenhouse.setSelected(!shelf);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_TAB, showingShelf);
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
