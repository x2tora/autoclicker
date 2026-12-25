<div align="center">
  <img src="assets/icon.png" alt="오토 클리커" width="88" height="88" />

  <h1>AutoClicker v5.2.0</h1>
  <p>ColorOS 17 스타일 Iris UI Kit(Liquid Glass)과 3슬롯 인박스·보딩패스 상세·월별 리포트 UI 구조, SQLite 로컬 DB 백업을 결합한 안드로이드 오토 클리커</p>

  <p>
    <a href="https://github.com/x2tora/autoclicker/releases/latest">
      <img src="https://img.shields.io/badge/Download_for_Android-Latest_Release-1A8CFF?style=for-the-badge&logo=android&logoColor=white" alt="최신 버전 다운로드" />
    </a>
  </p>

  <p>
    <a href="https://github.com/x2tora/autoclicker/releases/latest">
      <img src="https://img.shields.io/github/v/release/x2tora/autoclicker?style=flat-square&label=Version&color=1A8CFF" alt="Latest Version" />
    </a>
    <a href="https://github.com/x2tora/autoclicker/releases">
      <img src="https://img.shields.io/github/downloads/x2tora/autoclicker/total?style=flat-square&label=Downloads&color=64748b" alt="Total Downloads" />
    </a>
  </p>
</div>

---

## 주요 기능 (v5.2.0)

| 기능 | 설명 |
| --- | --- |
| **아이콘 리뉴얼 &amp; Solar Icons 통일** | 135° 블루 그라디언트·아이스화이트·웜 앰버 분위기의 새 런처/스플래시 아이콘을 적용하고(고유 4분할 조준점 실루엣 유지), 앱 내 모든 UI 아이콘 및 내부 Iris 위젯 아이콘을 **Solar Icons**(CC BY 4.0)로 통일했습니다. |
| **하단 내비게이션 &amp; 바텀시트 안정화** | 빠른 탭/화면 전환 후 터치 반짝임이 남던 현상을 해결하고 하단 내비게이션 필 가로 폭을 줄여 중앙 정렬했습니다. 바텀시트를 위로 당길 때 하단 미렌더링 영역이 잘려 보이던 현상도 수정했습니다. |
| **ColorOS 17 스타일 Iris UI Kit** | `Markus-Q/ColorOS-17-Jetpack-Compose` 기반의 Liquid Glass 인터페이스(라이트 / 다크 OLED 순수 블랙 `#000000`), 글래스 블러 하단 필(`IrisBottomNavPill`), 접이식 대형 타이틀(`IrisLargeTitleScaffold`), 스퀴클 카드/시트/다이얼로그/팝업 메뉴, `IrisPageHost` 1:1 손가락 추적 예측 뒤로가기를 적용했습니다. |
| **3슬롯 인박스 퍼스트 UI 구조 복원** | **`매크로`** / **`+ 빠른 등록`**(`IrisRoundPlusButton`) / **`기록·리포트`** 3슬롯 구조로 복원하고, 상단 검색·빠른 도구(`터치 테스트` / `권한 가이드` / `상태 새로고침`)·설정을 배치했습니다. |
| **인박스 홈 &amp; 제스처** | 3칸 KPI 스트립(`활성 매크로` / `주의 필요` / `오늘 실행`), 상태 브리핑 카드, 기본 워크스페이스 빠른 타일(단일/다중/시나리오), 필터/정렬/#태그/상태별 묶기, 카드 좌우 스와이프(고정/보관), 아이콘 한정 원탭 코드 복사, 길게 눌러 **다중 선택 플로팅 툴바**(`IrisFloatingToolbar`)를 제공합니다. |
| **보딩패스 상세 화면 &amp; 공유** | 상단 보딩패스 히어로 카드, 이슈 원터치 해결 배너, 인터랙티브 **준비 단계 트랙**, 타겟·시나리오·최근 실행 이력 **2열 타임라인**, **PNG 요약 카드 / QR 코드 / JSON** 공유를 지원합니다. |
| **기록 · 월별 리포트** | 날짜별 실행 기록 검색·필터·보관 프리셋 복원·**UTF-8 BOM CSV 내보내기**와 **일자 탭 인라인 드릴다운 캘린더**, **클릭 가능한 최근 6개월 막대 차트**, 모드·매크로 인사이트(`IrisProgressBar`)를 제공합니다. |
| **SQLite 로컬 DB &amp; 7-스냅샷 백업** | 기존 JSON 데이터를 무손실 자동 마이그레이션하며, ACID 트랜잭션 기반 SQLite(WAL)와 최근 7개 시점 자동 로컬 스냅샷 백업·복원을 지원합니다. |

## 요구 사항

- **Android 8.0 (API 26) 이상**
- 실시간 글래스 블러 효과는 **Android 12 (API 31)+**에서 동작하며 하위 버전에서는 단색 폴백으로 렌더링됩니다.
- 손가락 추적 예측 뒤로가기 제스처는 **Android 16 (API 36)+**에서 지원됩니다.

## 설치

[최신 릴리즈](https://github.com/x2tora/autoclicker/releases/latest)에서 기기에 맞는 APK를 내려받아 설치하세요.

| ABI | 파일 | 권장 대상 |
| --- | --- | --- |
| `arm64-v8a` | `autoclicker-v5.2.0-arm64-v8a.apk` | 최신 64비트 안드로이드 스마트폰 **(추천)** |
| `armeabi-v7a` | `autoclicker-v5.2.0-armeabi-v7a.apk` | 구형 32비트 기기 |
| `x86` / `x86_64` | `autoclicker-v5.2.0-x86.apk` / `autoclicker-v5.2.0-x86_64.apk` | 에뮬레이터 / 태블릿 |
| `universal` | `autoclicker-v5.2.0-universal.apk` | 통합 설치본 |

## 오픈소스 &amp; 라이선스 고지

- **Iris UI Kit (`Markus-Q/ColorOS-17-Jetpack-Compose`)** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)  
  <sub>ColorOS는 OPPO의 상표이며 본 프로젝트 및 Iris UI Kit은 OPPO 또는 OnePlus와 제휴하거나 승인받은 프로젝트가 아닙니다.</sub>
- **Solar Icons (`480-Design/Solar-Icon-Set`)** — [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)
- **ZXing Core** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **Jetpack Compose &amp; Kotlinx Libraries** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)

## 데이터 처리 및 보안

- 모든 설정, 타겟 좌표, 프리셋, 실행 기록은 외부 서버로 전송되지 않고 기기 내 SQLite 데이터베이스에만 보관됩니다.
- 접근성 서비스 권한은 사용자가 오버레이 패널에서 직접 시작 버튼을 눌렀을 때 화면 터치를 대신 수행하는 용도로만 사용됩니다.
