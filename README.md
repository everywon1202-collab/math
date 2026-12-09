# 오늘의 연산

초등학생이 매일 푸는 눈높이식 사칙연산 학습지 앱이에요.

- **앱 화면:** `web/index.html`, 주소는 https://everywon1202-collab.github.io/math/
- **안드로이드 앱:** `android/` 폴더예요. APK는 앱 화면 주소를 불러오기만 해요.
- **APK 받기:** 이 저장소의 Releases에서 `noonmath.apk`를 받으면 돼요.

## 고치는 방법

- `web/index.html`만 고쳐서 올리면 돼요. 몇 분 안에 Pages가 새로 올라가고, 앱을 다시 열면 새 버전이 나와요. APK는 다시 받을 필요가 없어요.
- `android/` 폴더를 고쳤을 때만 APK가 새로 만들어져요.

## 공부 기록

공부 기록은 휴대폰 안(앱 저장소)에만 저장되고, 이 저장소에는 올라가지 않아요.

---

# 오늘의 사회 (같은 저장소, 따로 된 앱)

초등 3학년 사회(2022 개정, 3-1·3-2 4단원 21차시) 예습용 하루치 문제 앱이에요.

- **화면:** claude.ai 아티팩트 https://claude.ai/artifact/37zpYMRn5MymxjGGDRwH1r 에서 돌아가요. 하루치를 끝내면 보호자 메일로 결과가 가는데, claude.ai에 연결한 Gmail로 보내기 때문이에요.
- **화면 원본:** `social/index.html` (기록용 사본. GitHub Pages에는 올라가지 않아요.)
- **APK:** `social-app/` → Actions "오늘의 사회 APK 만들기" → Releases `social-latest`의 `today-social.apk`
  - 앱 ID가 `kr.noonsocial.app`라서 오늘의 연산(`kr.noonmath.app`)과 따로 설치돼요.
  - 생각 공책 앱과 같은 방식이에요: 아이 모드는 오늘의 사회와 claude.ai 로그인 화면만 열리고, 보호자 모드(보호자 비밀번호, 5분)에서 로그인해요.
  - 서명은 오늘의 연산과 같은 `android/debug.keystore`(비밀 아닌 디버그 키)로 해요. 이 파일을 바꾸면 두 앱 모두 덮어 설치가 안 되니 그대로 두세요.
- **처음 설정:** 앱 → 보호자 → claude.ai 로그인(이메일 로그인, 링크는 길게 눌러 복사 → 로그인 링크 붙여넣기) → 아이 모드로 돌아가기 → 오늘의 사회 안의 "부모님" → 받는 메일 주소 넣고 "시험 메일 보내기"로 Gmail 사용을 허락해요.

---

# 오늘의 과학 (같은 저장소, 따로 된 앱)

초등 3학년 과학(2022 개정, 아이스크림미디어 교과서 단원 순서) 예습용 하루치 문제 앱이에요. 3-1 네 단원(힘과 우리 생활, 동물의 생활, 식물의 생활, 식물의 한살이)과 3-2 네 단원(물체와 물질, 지구와 바다, 소리의 성질, 감염병과 건강한 생활), 모두 41차시가 들어 있어요. 주 3회 목표로 첫 화면에 "이번 주 공부 ○ / 3번"이 나와요.
- **문제집 방식:** 하루에 개념 확인(빈칸·낱말 뜻·낱말 잇기) → 기본 문제 → 실력 문제 12~16문제, 서술형 1문제(채점 기준 낱말로 자동 채점, 모범 답안 표시), 복습 3문제. 단원이 끝나면 다음 날 단원 평가(20문제 + 서술형)가 나와요.

- **화면:** claude.ai 아티팩트 https://claude.ai/artifact/CvQKGnDNRm2KjFU932tDxo (오늘의 사회와 같은 구조, 같은 Gmail 메일 알림)
- **화면 원본:** `science/index.html` (기록용 사본. GitHub Pages에는 올라가지 않아요.)
- **APK:** `science-app/` → Actions "오늘의 과학 APK 만들기" → Releases `science-latest`의 `today-science.apk`
  - 앱 ID `kr.noonscience.app`라서 오늘의 연산·오늘의 사회와 따로 설치돼요. 서명도 같은 `android/debug.keystore`예요.
- **처음 설정:** 오늘의 사회와 같아요(보호자 → claude.ai 로그인 → 오늘의 과학 안의 "부모님"에서 메일 주소와 시험 메일).
