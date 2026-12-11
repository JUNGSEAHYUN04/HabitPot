# 🪴 습관 화분 (HabitPot)

> 습관 하나 = 화분 하나.
> 하루에 한 번 습관을 지키면 **물을 줄 수 있고**, 물을 줄수록 식물이 **씨앗 → 새싹 → 떡잎 → 줄기 → 꽃봉오리 → 꽃**으로 자란다.
> 이틀 동안 물을 못 받으면 **목이 마르고**, 사흘이 지나면 **시든다**. 목표 횟수를 채우면 꽃이 피어 **온실**로 옮겨진다.

---

## 1. 실행 방법

1. 압축을 풀고 Android Studio → **File › Open** → `HabitPot` 폴더 선택
2. Gradle Sync 완료까지 대기 (처음엔 Gradle 8.11.1 / AGP 8.7.3 / AppCompat 1.7.0 다운로드)
   - AGP 업그레이드 안내가 뜨면 Upgrade Assistant를 따라도 됨
3. 에뮬레이터(API 26 이상, **API 33 이상 권장**)에서 ▶ Run → 알림 권한 **허용**

| 항목 | 값 |
|---|---|
| 언어 | Java 17 |
| minSdk / targetSdk / compileSdk | 26 / 35 / 35 |
| 패키지 | `kr.co.company.habitpot` |
| 외부 라이브러리 | `androidx.appcompat:appcompat` 하나 |

---

## 2. 화면 구성

| 화면 | 클래스 | 하는 일 |
|---|---|---|
| 메인 (베란다) | `MainActivity` | 인사말, **오늘 물 준 화분 n/m + 진행바**, **자정까지 남은 시간(1초마다 갱신)**, 베란다/온실 탭, 옵션 메뉴 |
| 베란다 탭 | `ShelfFragment` | 자라는 화분을 **GridView 2열**로. 칸마다 직접 그린 식물 + 연속 일수 + 상태(완료/목마름/시듦) |
| 온실 탭 | `GreenhouseFragment` | 꽃이 핀 화분을 **ListView**로. 개화일, 최고 연속, 평균 만족도 별점 |
| 새 화분 심기 | `AddHabitActivity` | 습관 이름, 분류(Spinner), 꽃 종류(RadioGroup → **미리보기가 바로 바뀜**), 목표 횟수(SeekBar 7~66 + 빠른 버튼) |
| 화분 상세 | `DetailActivity` | 큰 화분(터치하면 흔들림), 상태, 성장 바, **최근 7일 스트립**, 통계 3칸, **물 주기**(만족도 별점 + 메모) → 물방울 애니메이션 후 식물이 자람, 자랑하기, 물 준 기록 목록 |
| 설정 | `SettingsActivity` | 닉네임, 물 주기 알림 on/off, 알림 시각(TimePicker), 새 화분 기본 목표(단일 선택 대화상자), 전체 삭제 |

핵심 클래스: `PlantView`(Canvas로 화분·식물을 그리는 **커스텀 뷰**), `HabitDbHelper`(SQLite 2개 테이블), `Habit`·`CheckIn`(모델), `PotAdapter`·`BloomAdapter`·`RecordAdapter`(커스텀 어댑터), `NotificationHelper`·`ReminderReceiver`(매일 알림), `DayUtil`(날짜 계산), `Prefs`

---

## 3. 강의 내용 ↔ 앱 기능 매핑 (보고서용)

| 장 | 배운 내용 | 앱에서 사용한 곳 |
|---|---|---|
| **3장** UI 기초 | 레이아웃, weight, margin/padding, drawable, 스타일 | 모든 화면. 탭·통계 3칸·빠른 목표 버튼은 `layout_weight`로 분할. shape/selector/gradient/layer-list drawable로 버튼·카드·진행바·나무 선반 제작. 반복 속성은 `themes.xml` 스타일 |
| **4장** 이벤트 처리 | 리스너(무명 클래스), SeekBar·RadioGroup·Switch, **뷰의 이벤트 메소드 재정의(커스텀 뷰)** | `PlantView.onTouchEvent()` 재정의 → 화분을 터치하면 식물이 흔들림. SeekBar로 목표 횟수, RadioGroup 선택 시 미리보기 갱신, Switch로 알림 시각 버튼 활성/비활성, 빠른 목표 버튼 3개가 리스너 하나 공유 |
| **5장** 메뉴와 대화상자 | 옵션 메뉴, 컨텍스트 메뉴, AlertDialog, TimePickerDialog, 알림 | 옵션 메뉴(일지 내보내기/보기/설정/정보), 화분 길게 누르기 → 이름 바꾸기·오늘 기록 취소·치우기, **커스텀 레이아웃 대화상자**(물 주기: RatingBar+메모), EditText를 넣은 이름 변경 대화상자, 단일 선택 목록 대화상자, TimePickerDialog, 매일 알림 |
| **7장** 고급 위젯·프래그먼트 | ListView·GridView·커스텀 어댑터, Spinner, RatingBar, ProgressBar, 프래그먼트 | 베란다 **GridView**, 온실 **ListView**, 상세의 기록 **ListView + addHeaderView/addFooterView**, 분류 Spinner, 만족도 RatingBar(입력/표시), 성장·오늘 진행 ProgressBar, FragmentTransaction으로 탭 전환 |
| **8장** 액티비티와 인텐트 | 명시적·암시적 인텐트, extra, startActivityForResult, 생명주기 | 심기 화면을 startActivityForResult로 열고 결과(이름·목표)를 받아 Toast. 목록 → 상세 extra로 id 전달. ACTION_SEND로 "자랑하기". `MainActivity` 생명주기 `Log.i("LifeCycle", …)` |
| **11장** 스레드 | Thread, Runnable, Handler(Message), View.post, AsyncTask | ① 메인: 작업 스레드 + `View.post()`로 **자정 카운트다운**, 날짜가 바뀌면 화분 상태 재계산 ② 상세: 작업 스레드가 `Handler.sendMessage()`로 60프레임 **물 주기 애니메이션** ③ `PlantView`: Handler.postDelayed로 흔들림 애니메이션 ④ **AsyncTask**로 일지 내보내기(진행률 대화상자) |
| **12장** 데이터 저장 | SharedPreferences, 파일, SQLite | **SQLite 2개 테이블**(habits, checkins / UNIQUE·외래키 CASCADE / NOT EXISTS 서브쿼리), SharedPreferences(닉네임·알림·기본 목표), 내부 저장소 파일 `habitpot_journal.txt` 쓰기·읽기 |
| (확장) | BroadcastReceiver, AlarmManager, 런타임 권한 | 매일 정한 시각에 **물을 못 받은 화분이 있을 때만** 알림. 재부팅(BOOT_COMPLETED) 시 알람 재등록 |

---

## 4. 참신한 포인트

- **눈에 보이는 습관**: 숫자 체크리스트 대신, 지킨 횟수가 식물의 키·잎 수·꽃으로 표현된다. `PlantView`가 Canvas로 6단계 × 3가지 건강 상태 × 5가지 꽃을 직접 그린다.
- **벌 대신 시듦**: 빼먹으면 식물이 처지고 색이 바랠 뿐, 쌓은 성장은 사라지지 않는다. 다시 물을 주면 살아난다(연속 기록만 끊김). 실패에 관대한 습관 앱.
- **오늘의 마감 시간**: 상단에 자정까지 남은 시간이 흘러가서 "오늘 안에 물 주기"를 자연스럽게 재촉한다.
- **물 주는 손맛**: 버튼을 누르면 물방울이 떨어지고, 흙에 닿는 순간 식물이 자라나는 애니메이션.
- **똑똑한 알림**: 매일 알림이지만 그날 물을 다 줬으면 울리지 않는다.

---

## 5. 시연 시나리오 (스크린샷 순서)

> 💡 기록이 하루 단위라 시연하기 어려우면, 목표를 **7번**으로 심고 에뮬레이터 날짜를 하루씩 바꿔가며 물을 주면 성장 단계를 모두 보여줄 수 있다. (설정 › 시스템 › 날짜 및 시간 › 자동 날짜 끄기)

1. 설정에서 닉네임 입력 → 메인 인사말 확인
2. **새 화분 심기**: 꽃 종류를 바꾸며 미리보기 변화 캡처 → 목표 7번으로 심기 → 결과 Toast
3. 화분 2~3개를 심은 베란다(GridView) 캡처
4. 화분 상세 → **오늘 물 주기** → 별점·메모 대화상자 → 물방울 애니메이션 → 새싹으로 성장
5. 화분을 터치해 흔들림 확인 / 화분 길게 눌러 컨텍스트 메뉴
6. 날짜를 3일 뒤로 바꾸면 화분이 **시든** 모습 → 물을 주면 되살아남
7. 날짜를 바꿔가며 7번 채우면 **꽃이 핀 대화상자** → 온실 탭에서 확인 → 자랑하기
8. 옵션 메뉴 → 일지 내보내기(진행 대화상자) → 저장된 일지 보기
9. 설정에서 알림 시각을 1~2분 뒤로 → 앱을 나가 두면 "목마른 화분" 알림
10. Logcat `LifeCycle` 필터로 생명주기 로그 캡처

---

## 6. 참고 / 한계

- `AsyncTask`, `startActivityForResult`는 최신 API에서 deprecated지만 강의 구조를 보여주기 위해 사용했다. (대안: `ExecutorService`+`Handler`, `registerForActivityResult`)
- 매일 알림은 배터리 절약형 `setInexactRepeating`이라 정한 시각보다 몇 분 늦을 수 있다.
- 물 주기는 기기 날짜 기준 하루 1번이다. (DB의 `UNIQUE(habit_id, day)`로 보장)
