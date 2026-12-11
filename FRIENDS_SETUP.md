# 친구 기능(Firebase) 설정하기

친구 베란다 방문, 응원 물방울, 응원 한마디, 콕 찌르기는 무료 Firebase 프로젝트 하나로 동작합니다.
앱은 Firebase SDK 없이 REST API를 쓰기 때문에 `google-services.json` 파일은 필요 없고, **프로젝트 ID와 웹 API 키 두 개만** 넣으면 됩니다.
설정 전에는 앱이 친구 기능 없이 정상 동작하고, 친구 화면에 안내 카드가 나옵니다.

## 1. Firebase 프로젝트 만들기 (약 5분)
1. https://console.firebase.google.com 에서 **프로젝트 추가** → 이름 아무거나(예: habitpot) → Google 애널리틱스는 꺼도 됩니다.
2. 왼쪽 메뉴 **빌드 → Authentication → 시작하기 → 로그인 방법** 에서 **익명**을 사용 설정합니다.
3. 왼쪽 메뉴 **빌드 → Firestore Database → 데이터베이스 만들기** → 위치 `asia-northeast3 (서울)` → **프로덕션 모드**로 만듭니다.
4. Firestore의 **규칙** 탭에 아래 규칙을 붙여 넣고 **게시**합니다.

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    // 베란다: 로그인한 사람은 누구나 볼 수 있고, 쓰는 건 처음 만든 본인만
    match /users/{code} {
      allow read: if request.auth != null;
      allow create: if request.auth != null && request.resource.data.uid == request.auth.uid;
      allow update: if request.auth != null && resource.data.uid == request.auth.uid
                    && request.resource.data.uid == request.auth.uid;
      // 받은 편지함: 누구나 넣을 수 있고, 읽고 지우는 건 주인만
      match /inbox/{msg} {
        allow create: if request.auth != null;
        allow read, delete: if request.auth != null
          && get(/databases/$(database)/documents/users/$(code)).data.uid == request.auth.uid;
      }
    }
  }
}
```

## 2. 값 두 개 복사하기
**프로젝트 설정(톱니바퀴) → 일반** 탭에서
- **프로젝트 ID** (예: `habitpot-1a2b3`)
- **웹 API 키** (예: `AIzaSy...`) — 안 보이면 같은 화면 아래 "내 앱"에서 웹 앱(</>)을 하나 등록하면 나타납니다.

## 3. local.properties 에 넣기
프로젝트 맨 위 폴더의 `local.properties` 파일(git 에 올라가지 않는 파일) 끝에 두 줄을 추가합니다.

```
FIREBASE_PROJECT_ID=habitpot-1a2b3
FIREBASE_API_KEY=AIzaSy...
```

Android Studio에서 **Sync → Rebuild** 하면 친구 기능이 켜집니다.

## 시연 방법
에뮬레이터 두 대(또는 폰 + 에뮬레이터)에 앱을 깔고 각각 다른 별명으로 시작한 뒤,
한쪽의 **친구 화면 → 내 친구 코드**를 다른 쪽에 입력하면 서로의 베란다에 놀러 갈 수 있습니다.
