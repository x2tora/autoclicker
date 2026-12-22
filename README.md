<div align="center">
  <img src="assets/icon.png" alt="오토 클리커" width="88" height="88" />

  <h1>AutoClicker v4.0</h1>
  <p>ToraDS 2.0 디자인 시스템 기반 · SQLite 로컬 DB · 실행 이력 &amp; 월별 리포트를 지원하는 안드로이드 오토 클리커</p>

  <p>
    <a href="https://github.com/x2tora/autoclicker/releases/latest">
      <img src="https://img.shields.io/badge/Download_for_Android-Latest_Release-2563EB?style=for-the-badge&logo=android&logoColor=white" alt="최신 버전 다운로드" />
    </a>
  </p>

  <p>
    <a href="https://github.com/x2tora/autoclicker/releases/latest">
      <img src="https://img.shields.io/github/v/release/x2tora/autoclicker?style=flat-square&label=Version&color=2563EB" alt="Latest Version" />
    </a>
    <a href="https://github.com/x2tora/autoclicker/releases">
      <img src="https://img.shields.io/github/downloads/x2tora/autoclicker/total?style=flat-square&label=Downloads&color=64748b" alt="Total Downloads" />
    </a>
  </p>
</div>

---

## 주요 기능 (v4.0.0 리뉴얼)

| 기능 | 설명 |
| --- | --- |
| **ToraDS 2.0 독자 디자인 시스템** | 순수 Jetpack Compose Foundation 기반의 고대비 뉴트럴 캔버스(라이트 / 다크 / **AMOLED 순수 블랙**)와 **Wanted Sans** 4굵기 + `tnum` 고정폭 숫자, **Solar Icons (Bold Duotone)** 2레이어 아이콘 엔진을 적용했습니다. |
| **인박스 퍼스트 홈 &amp; 고정형 3슬롯 하단바** | `[매크로] / [+ 빠른 등록] / [기록·리포트]` 구조로 재편하고, 3칸 KPI 스트립·브리핑 카드·필터/태그/상태별 묶기·좌우 스와이프 액션·길게 눌러 다중 선택 플로팅 액션바를 지원합니다. |
| **보딩패스형 상세 &amp; 2열 타임라인** | 준비 단계 시각화 트랙(노드 탭 툴팁), 이상 감지 원터치 해결 배너, 시나리오·실행 이력 2열 타임라인, **PNG 요약 카드** 및 **QR 코드 공유** 기능을 제공합니다. |
| **기록 &amp; 월별 리포트** | 날짜별 실행 기록 검색, 보관된 프리셋 복원, **UTF-8 BOM CSV(엑셀) 내보내기**, 일자 탭 인라인 드릴다운 캘린더, 최근 6개월 막대 차트, 모드·매크로 인사이트를 제공합니다. |
| **SQLite 로컬 DB &amp; 7-스냅샷 백업** | 기존 JSON 데이터를 무손실 자동 마이그레이션하며, ACID 트랜잭션 기반 SQLite(WAL)와 최근 7개 시점 자동 로컬 스냅샷 백업·복원을 지원합니다. |
| **단일·다중·시나리오 자동 클릭 엔진** | 접근성 기반 정밀 터치·스크롤·이미지 감지·타겟 잠금·안티봇 랜덤 오프셋·볼륨키 제어·앱별 자동 프리셋 전환 기능을 그대로 제공합니다. |

## 설치

[최신 릴리즈](https://github.com/x2tora/autoclicker/releases/latest)에서 기기에 맞는 APK를 내려받아 설치하세요.

| ABI | 파일 | 권장 대상 |
| --- | --- | --- |
| `arm64-v8a` | `app-arm64-v8a-release.apk` | 최신 64비트 안드로이드 스마트폰 **(추천)** |
| `armeabi-v7a` | `app-armeabi-v7a-release.apk` | 구형 32비트 기기 |
| `x86` / `x86_64` | `app-x86-release.apk` / `app-x86_64-release.apk` | 에뮬레이터 / 태블릿 |
| `universal` | `app-universal-release.apk` | 통합 설치본 |

## 오픈소스 &amp; 라이선스 고지

- **Solar Icons (Bold Duotone)** — [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
- **Wanted Sans** — Copyright (c) Wanted Lab, Inc. · [SIL Open Font License 1.1](https://openfontlicense.org/)
- **ZXing Core** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **Jetpack Compose &amp; Kotlinx Libraries** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)

## 데이터 처리 및 보안

- 모든 설정, 타겟 좌표, 프리셋, 실행 기록은 외부 서버로 전송되지 않고 기기 내 SQLite 데이터베이스에만 보관됩니다.
- 접근성 서비스 권한은 사용자가 오버레이 패널에서 직접 시작 버튼을 눌렀을 때 화면 터치를 대신 수행하는 용도로만 사용됩니다.
