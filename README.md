# 공책 RPG — 침묵하는 하늘

친구들과 하는 마인크래프트 MMORPG 서버용 모드팩입니다.
**Prism Launcher**로 한 번만 설치하면, 이후에는 게임을 켤 때마다 모드가 자동으로 최신 상태가 됩니다.

## 처음 설치 (5분)

1. **Prism Launcher 설치** — <https://prismlauncher.org/download/> 에서 Windows 설치 파일을 받아 설치합니다.
2. **마이크로소프트 계정 추가** — Prism 오른쪽 위 계정 메뉴 → *Manage Accounts* → *Add Microsoft* → 화면의 코드로 로그인
   (마인크래프트 정품 계정이 필요합니다).
3. **모드팩 추가** — Prism 왼쪽 위 *Add Instance* → 왼쪽 목록의 *Import* → 아래 주소를 그대로 붙여넣고 *OK*

   ```
   https://raw.githubusercontent.com/1003mjin/NoteRPG/main/NoteRPG.zip
   ```

4. **실행** — 생긴 *공책 RPG* 인스턴스를 더블클릭합니다.
   - 처음 실행할 때는 마인크래프트 26.1.2, NeoForge, Java 25, 모드(약 220MB)를 받느라 몇 분 걸립니다.
   - 작은 "공책 RPG 업데이트" 창이 뜨고 진행 막대가 찹니다. 다 차면 게임이 켜집니다.
   - Java를 찾을 수 없다는 창이 뜨면 *Download* / *자동 설치*를 누르면 됩니다.

## 들어 있는 것

| 모드 | 용도 |
|---|---|
| 공책 RPG (silentsky) | 본편: 대검·스태미나·회피·가드·강인도·파티·지도·강화 |
| GeckoLib | 몬스터 모델·애니메이션 |
| Player Animation Library, Bendable Cuboids | 플레이어 애니메이션 |
| Shoulder Surfing Reloaded | 어깨 너머 3인칭 카메라 |
| Sodium + Iris | 최적화·쉐이더 (Noble · BSL · Kappa · Solas · Photon · Reverie · Helian 쉐이더 포함, 기본은 꺼짐) |
| Distant Horizons | 먼 지형 표시 |
| Entity Culling, Better Block Entities | 최적화 |
| Essential | 친구 초대 (ESC → Invite Friends, 포트포워딩 없이 같이 하기) |

쉐이더 켜기: 게임 안에서 *옵션 → 비디오 설정 → Shader Packs* 에서 원하는 것 선택. 쉐이더 파일은 Modrinth 공식 링크에서 받아요.

## 자주 묻는 것

- **메모리**: 기본 6GB로 잡혀 있습니다. 컴퓨터 메모리가 8GB 이하라면 인스턴스 우클릭 → *Edit* → *Settings* → *Java* 에서 최대 메모리를 4096MB 정도로 낮추세요.
- **내 모드를 따로 넣어도 되나요?** `mods` 폴더에 직접 넣은 모드는 업데이트가 지우지 않습니다. 다만 서버와 안 맞는 모드는 접속이 막힐 수 있습니다.
- **인터넷이 끊겼을 때**: 업데이트 확인만 건너뛰고 설치된 모드로 실행됩니다.

---

## 관리자용 — 업데이트 올리는 법

- `manifest.txt` 가 모드 목록입니다(경로, SHA-512, 크기, 다운로드 주소). 친구들 런처는 실행할 때마다 이 파일을 읽어 바뀐 파일만 받습니다.
- 목록에서 빠진 파일은 다음 실행 때 지워집니다(업데이터가 설치한 파일만).
- `keep` 표시가 붙은 파일(설정 파일)은 처음 한 번만 설치하고, 친구가 바꾼 설정은 덮어쓰지 않습니다.
- 공책 RPG 모드는 `files/` 에, 나머지 모드는 Modrinth 공식 다운로드 주소를 가리킵니다.
- 업데이터 소스: `updater-src/Updater.java` (Java 17+, 외부 라이브러리 없음).
