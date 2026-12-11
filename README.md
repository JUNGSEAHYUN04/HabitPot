# 습관 화분 (HabitPot)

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
| 메인 (베란다) | `MainActivity` | 인사말·날짜, **나의 베란다 카드**(꾸민 장면 + 레벨·경험치 바 + 다음 해금 안내), **오늘 물 준 화분 n/m + 진행바**, **자정까지 남은 시간(1초마다 갱신)**, 베란다/온실 탭, 옵션 메뉴. 가로 화면은 왼쪽 베란다 / 오른쪽 목록 2단 |
| 베란다 꾸미기 | `DecorateActivity` | 레벨이 오르면 해금되는 **오브젝트 13종**을 원형 버튼 그리드로. 누르면 팝업 메뉴로 놓기/치우기, 잠긴 것은 미리보기 |
| 성장 기록 | `GrowthLogActivity` | 경험치를 받은 내역(SimpleCursorAdapter), 종류별 필터(Spinner), 종류별 합계(TableLayout) |
| 베란다 탭 | `ShelfFragment` | 자라는 화분을 **GridView 2열(태블릿 3열)**로. 칸마다 직접 그린 식물 + 연속 일수 + 상태. 길게 누르면 여러 개 골라 **한꺼번에 물 주기/치우기** |
| 온실 탭 | `GreenhouseFragment` | 꽃이 핀 화분을 **ListView**로. 개화일, 최고 연속, 평균 만족도 별점 |
| 새 화분 심기 | `AddHabitActivity` | 습관 이름, 분류(Spinner), 꽃 종류(RadioGroup → **미리보기가 바로 바뀜**), 목표 횟수(SeekBar 7~66 + 빠른 버튼), **꽃 피울 목표일(DatePicker)**. 다른 앱에서 글을 공유해서도 열 수 있음 |
| 화분 상세 | `DetailActivity` | 큰 화분(터치하면 흔들림), 상태, 성장 바, **최근 7일 스트립**, 통계 3칸, **물 주기**(만족도 별점 + 메모) → 물방울 애니메이션 후 식물이 자람, 자랑하기, 물 준 기록 목록, **D-day 알약**, 툴바 더보기 **팝업 메뉴**(이름·목표일·오늘 기록 취소·치우기), 물을 주면 **경험치 + 레벨 업 대화상자** |
| 설정 | `SettingsActivity` | 닉네임, 물 주기 알림 on/off, 알림 시각(TimePicker), 새 화분 기본 목표(단일 선택 대화상자), 전체 삭제 |

핵심 클래스: `Level`(경험치·레벨 계산), `Garden`(물 주기 → 경험치 → 개화 → 레벨 업 흐름), `Decor`(꾸미기 오브젝트 목록·배치 저장·Canvas 그림), `VerandaView`(베란다 장면을 그리는 커스텀 뷰그룹), `DecorView`(오브젝트 아이콘 커스텀 뷰), `PlantView`(Canvas로 화분·식물을 그리는 **커스텀 뷰**), `HabitDbHelper`(SQLite 2개 테이블), `Habit`·`CheckIn`(모델), `PotAdapter`·`BloomAdapter`·`RecordAdapter`(커스텀 어댑터), `NotificationHelper`·`ReminderReceiver`(매일 알림), `DayUtil`(날짜 계산), `Prefs`

---

## 3. 강의 내용 ↔ 앱 기능 매핑 (보고서용)

| 장 | 배운 내용 | 앱에서 사용한 곳 |
|---|---|---|
| **3장** UI 기초 | 레이아웃, weight, margin/padding, drawable, 스타일, **테이블 레이아웃** | **(v2)** 성장 기록 합계 TableLayout, 레이아웃 재사용(`<include>`). **(v1)** 모든 화면. 탭·통계 3칸·빠른 목표 버튼은 `layout_weight`로 분할. shape/selector/gradient/layer-list drawable로 버튼·카드·진행바·나무 선반 제작. 반복 속성은 `themes.xml` 스타일 |
| **4장** 이벤트 처리 | 리스너(무명 클래스), SeekBar·RadioGroup·Switch, **뷰의 이벤트 메소드 재정의(커스텀 뷰)** | `PlantView.onTouchEvent()` 재정의 → 화분을 터치하면 식물이 흔들림. SeekBar로 목표 횟수, RadioGroup 선택 시 미리보기 갱신, Switch로 알림 시각 버튼 활성/비활성, 빠른 목표 버튼 3개가 리스너 하나 공유 |
| **5장** 메뉴와 대화상자 | 옵션 메뉴, 컨텍스트 메뉴, **컨텍스트 액션 모드**, **팝업 메뉴**, AlertDialog, **DatePickerDialog**, TimePickerDialog, 커스텀 대화상자, 알림 + **액션 버튼** | **(v2)** 베란다 길게 누르기 → 컨텍스트 액션 모드로 여러 화분 한꺼번에 물 주기/치우기, 상세·꾸미기 화면 팝업 메뉴, 목표일 DatePickerDialog, 레벨 업 커스텀 대화상자, 알림에 "물 주러 가기"·"1시간 뒤에" 버튼. **(v1)** 옵션 메뉴(일지 내보내기/보기/설정/정보), 화분 길게 누르기 → 이름 바꾸기·오늘 기록 취소·치우기, **커스텀 레이아웃 대화상자**(물 주기: RatingBar+메모), EditText를 넣은 이름 변경 대화상자, 단일 선택 목록 대화상자, TimePickerDialog, 매일 알림 |
| **7장** 고급 위젯·프래그먼트 | ListView·GridView·커스텀 어댑터, Spinner, RatingBar, ProgressBar, 프래그먼트, **태블릿/가로 화면 다르게** | **(v2)** 꾸미기 오브젝트 GridView, 성장 기록 필터 Spinner, 경험치 ProgressBar, `layout-land/activity_main.xml`(가로 2단), `values-sw600dp`·`values-land`(그리드 열 수·베란다 높이). **(v1)** 베란다 **GridView**, 온실 **ListView**, 상세의 기록 **ListView + addHeaderView/addFooterView**, 분류 Spinner, 만족도 RatingBar(입력/표시), 성장·오늘 진행 ProgressBar, FragmentTransaction으로 탭 전환 |
| **8장** 액티비티와 인텐트 | 명시적·암시적 인텐트, extra, startActivityForResult, 생명주기, **인텐트 필터**, **상태 저장** | **(v2)** 꾸미기 화면을 startActivityForResult로 열고 놓은 개수를 돌려받음, `AddHabitActivity`에 ACTION_SEND 인텐트 필터(다른 앱 글 공유 → 습관 이름), onSaveInstanceState/onRestoreInstanceState(꾸미기 미리보기, 목표일). **(v1)** 심기 화면을 startActivityForResult로 열고 결과(이름·목표)를 받아 Toast. 목록 → 상세 extra로 id 전달. ACTION_SEND로 "자랑하기". `MainActivity` 생명주기 `Log.i("LifeCycle", …)` |
| **11장** 스레드 | Thread, Runnable, Handler(Message), View.post, AsyncTask | ① 메인: 작업 스레드 + `View.post()`로 **자정 카운트다운**, 날짜가 바뀌면 화분 상태 재계산 ② 상세: 작업 스레드가 `Handler.sendMessage()`로 60프레임 **물 주기 애니메이션** ③ `PlantView`: Handler.postDelayed로 흔들림 애니메이션 ④ **AsyncTask**로 일지 내보내기(진행률 대화상자) |
| **12장** 데이터 저장 | SharedPreferences, 파일(내부·**외부**), SQLite, **onUpgrade**, **SimpleCursorAdapter** | **(v2)** DB 버전 2: `onUpgrade`로 기존 데이터를 지우지 않고 목표일 열·`xp_log` 테이블 추가 후 기존 기록으로 경험치 채움, 성장 기록을 커서 + SimpleCursorAdapter로 표시, 꾸미기 배치를 SharedPreferences에 저장, 일지를 외부 저장소(미디어 장착 검사 후 앱 전용 Documents 폴더)에도 저장. **(v1)** **SQLite 2개 테이블**(habits, checkins / UNIQUE·외래키 CASCADE / NOT EXISTS 서브쿼리), SharedPreferences(닉네임·알림·기본 목표), 내부 저장소 파일 `habitpot_journal.txt` 쓰기·읽기 |
| (확장) | BroadcastReceiver, AlarmManager, 런타임 권한 | 매일 정한 시각에 **물을 못 받은 화분이 있을 때만** 알림. 재부팅(BOOT_COMPLETED) 시 알람 재등록 |

---

### (v3) 별명 계정 · 친구 베란다 · 디자인 정리

| 강의 내용 | 앱에서 쓰인 곳 |
|---|---|
| 4장 이벤트 처리 (TextWatcher, OnEditorActionListener) | 별명 만들기 화면: 입력하는 동안 2~10자 규칙을 바로 검사, 키보드 완료로 시작 |
| 12장 SharedPreferences | 별명 계정과 6자리 친구 코드 저장 (`Account`) |
| 11장 스레드·Handler (ExecutorService) | 친구 베란다 읽기·응원 보내기·받은 응원 내려받기를 작업 스레드에서 하고 Handler 로 화면에 반영 (`FriendStore`) |
| 네트워크 (HttpURLConnection + JSON) | Firebase 익명 로그인과 Firestore 를 SDK 없이 REST 로 호출 (`FirebaseRest`) |
| 12장 SQLite (DB v3, onUpgrade) | `friends`(친구 목록), `inbox`(받은 응원) 테이블 추가, 기존 데이터 유지 |
| 7장 ListView + 헤더 뷰 + 커스텀 어댑터 | 친구 화면: 내 코드 카드·친구 추가를 헤더로, 친구 목록을 BaseAdapter 로 |
| 5장 컨텍스트 메뉴 / 목록 대화상자 | 친구 길게 눌러 삭제, 응원 문구 고르기·직접 쓰기, 콕 찌를 화분 고르기 |
| 8장 암시적 인텐트 ACTION_SEND, 클립보드 | 내 친구 코드 보내기·복사 |
| 7장 프래그먼트 교체 | 화분 목록을 별도 화면(`PotsActivity`)으로 옮기고 탭으로 두 프래그먼트 교체 |
| 커스텀 뷰 재사용 | 내 베란다와 친구 베란다를 같은 `VerandaView` 로 그림, 장면 속 화분을 눌러 상호작용 |
| 4장 커스텀 뷰 (Canvas) | 게임풍 홈: 물 게이지 `GaugeView`, 외곽선 있는 베란다 장면(세로 정면 투시) |
| 5장 PopupMenu | 홈 더보기 버튼(성장 기록, 일지, 설정, 앱 정보) |
| 7장 방향별 레이아웃 | 가로 화면에서는 아이템 슬롯 바가 오른쪽에 세로로 선다 (`layout-land/activity_main.xml`) |
| 8장 상태 저장 | 오늘 할 일 보드를 접었는지 화면을 돌려도 유지 |

친구 기능 설정 방법은 [FRIENDS_SETUP.md](FRIENDS_SETUP.md), 디자인 규칙은 [DESIGN.md](DESIGN.md) 참고.

## 4. 참신한 포인트

- **키울수록 꾸며지는 베란다 (v2)**: 물을 줄 때마다 경험치(물 +10, 메모 +2, 7일 연속 +20, 개화 +50)가 쌓이고, 레벨이 오를 때마다 전구 줄·아치 창문·나무 벽등·아이비 걸이 화분 같은 벽걸이 오브젝트가 해금된다. 오브젝트도 이미지 파일 없이 Canvas로 직접 그린다. 화분을 치워도 쌓은 경험치와 해금은 남는다.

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
