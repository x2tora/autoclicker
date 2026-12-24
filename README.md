<div align="center">
  <img src="assets/icon.png" alt="오토 클리커" width="88" height="88" />

  <h1>AutoClicker v5.0.0</h1>
  <p>ColorOS 17 스타일 Iris UI Kit(Liquid Glass)과 4탭 UI 구성, SQLite 로컬 DB 백업을 결합한 안드로이드 오토 클리커</p>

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

## 주요 기능 (v5.0.0)

| 기능 | 설명 |
| --- | --- |
| **ColorOS 17 스타일 Iris UI Kit** | `Markus-Q/ColorOS-17-Jetpack-Compose` 기반의 Liquid Glass 인터페이스(라이트 / 다크 OLED 순수 블랙 `#000000`)를 적용하고 Material 3 의존성을 완전히 제거했습니다. |
| **글래스 블러 &amp; 네이티브 모션** | `IrisLargeTitleScaffold`, 플로팅 글래스 하단 필 `IrisBottomNavPill`, 스퀴클 카드/시트/다이얼로그/팝업 메뉴, `IrisPageHost` 1:1 손가락 추적 예측 뒤로가기, ColorOS 스프링·오버스크롤·햅틱을 제공합니다. |
| **익숙한 4탭 UI 구성** | `홈` / `프리셋` / `테스트` / `가이드` 4탭과 우측 상단 **설정** 구조로 한 번의 탭으로 모든 핵심 기능에 빠르게 접근합니다. |
| **홈 바로 실행 카드** | 상단 상태/제어 히어로 카드, 좌우 2열 **단일 타겟 · 다중 타겟** 바로 실행 타일, **시나리오 매크로** 카드, **최근 프리셋** 가로 실행 행을 제공합니다. |
| **프리셋 관리 &amp; 공유** | 모드별 필터/검색, 단일·다중·시나리오 개별 저장, **JSON 파일/클립보드 내보내기·가져오기**, 앱 패키지 자동 전환 연결, **PNG 요약 카드** 및 **QR 코드 공유**를 지원합니다. |
| **SQLite 로컬 DB &amp; 7-스냅샷 백업** | 기존 JSON 데이터를 무손실 자동 마이그레이션하며, ACID 트랜잭션 기반 SQLite(WAL)와 최근 7개 시점 자동 로컬 스냅샷 백업·복원을 지원합니다. |
| **단일·다중·시나리오 자동 클릭 엔진** | 접근성 기반 정밀 터치·스크롤·이미지 감지·타겟 잠금·안티봇 랜덤 오프셋·볼륨키 제어·앱별 자동 프리셋 전환 기능을 제공합니다. |

## 요구 사항

- **Android 8.0 (API 26) 이상**
- 실시간 글래스 블러 효과는 **Android 12 (API 31)+**에서 동작하며 하위 버전에서는 단색 폴백으로 렌더링됩니다.
- 손가락 추적 예측 뒤로가기 제스처는 **Android 16 (API 36)+**에서 지원됩니다.

## 설치

[최신 릴리즈](https://github.com/x2tora/autoclicker/releases/latest)에서 기기에 맞는 APK를 내려받아 설치하세요.

| ABI | 파일 | 권장 대상 |
| --- | --- | --- |
| `arm64-v8a` | `app-arm64-v8a-release.apk` | 최신 64비트 안드로이드 스마트폰 **(추천)** |
| `armeabi-v7a` | `app-armeabi-v7a-release.apk` | 구형 32비트 기기 |
| `x86` / `x86_64` | `app-x86-release.apk` / `app-x86_64-release.apk` | 에뮬레이터 / 태블릿 |
| `universal` | `app-universal-release.apk` | 통합 설치본 |

## 오픈소스 &amp; 라이선스 고지

- **Iris UI Kit (`Markus-Q/ColorOS-17-Jetpack-Compose`)** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)  
  <sub>ColorOS는 OPPO의 상표이며 본 프로젝트 및 Iris UI Kit은 OPPO 또는 OnePlus와 제휴하거나 승인받은 프로젝트가 아닙니다.</sub>
- **ZXing Core** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)
- **Jetpack Compose &amp; Kotlinx Libraries** — [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0)

## 데이터 처리 및 보안

- 모든 설정, 타겟 좌표, 프리셋, 실행 기록은 외부 서버로 전송되지 않고 기기 내 SQLite 데이터베이스에만 보관됩니다.
- 접근성 서비스 권한은 사용자가 오버레이 패널에서 직접 시작 버튼을 눌렀을 때 화면 터치를 대신 수행하는 용도로만 사용됩니다.
