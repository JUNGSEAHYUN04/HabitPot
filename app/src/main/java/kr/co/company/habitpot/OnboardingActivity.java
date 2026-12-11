package kr.co.company.habitpot;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * 처음 실행: 별명으로 계정 만들기.
 * 입력하는 동안 규칙(2~10자)을 바로 검사하고(TextWatcher, 4장), 통과하면 계정을 만들고 홈으로 간다.
 */
public class OnboardingActivity extends AppCompatActivity {
    private EditText etNickname;
    private TextView tvError;
    private Button btnStart;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);
        SystemBars.edgeToEdge(this, false);
        View root = findViewById(R.id.root);
        SystemBars.padTop(root);
        SystemBars.padBottom(root, true);

        ((PlantView) findViewById(R.id.seed)).setPlant(0.12f, PlantView.HEALTH_OK, 0);
        etNickname = findViewById(R.id.etNickname);
        tvError = findViewById(R.id.tvError);
        btnStart = findViewById(R.id.btnStart);
        btnStart.setEnabled(false);

        etNickname.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override
            public void afterTextChanged(Editable s) {
                String err = Account.validate(s.toString());
                btnStart.setEnabled(err == null);
                tvError.setText(err == null || s.length() == 0 ? getString(R.string.onboard_rule) : err);
                tvError.setTextColor(getColor(err == null || s.length() == 0 ? R.color.text_sub : R.color.danger));
            }
        });
        etNickname.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE && btnStart.isEnabled()) {
                    start();
                    return true;
                }
                return false;
            }
        });
        btnStart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                start();
            }
        });
    }

    private void start() {
        String name = etNickname.getText().toString();
        if (Account.validate(name) != null) return;
        Account.create(this, name);
        FriendStore.get(this).publishMyVeranda();   // 친구들이 볼 수 있게 내 베란다 올리기
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
