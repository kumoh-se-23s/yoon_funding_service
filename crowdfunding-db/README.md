# 크라우드펀딩 DB (Docker)

## 최초 실행
```bash
cp .env.example .env     # Windows PowerShell: copy .env.example .env
docker compose up -d
docker compose ps        # STATUS 가 healthy 가 될 때까지 대기
```

## MySQL Workbench 접속
| 항목 | 값 |
|---|---|
| Hostname | 127.0.0.1 |
| Port | .env 의 DB_PORT (기본 3306) |
| Username | .env 의 MYSQL_USER (기본 crowd) |
| Password | .env 의 MYSQL_PASSWORD |
| Default Schema | crowdfunding |

## 자주 쓰는 명령
```bash
docker compose logs -f db     # 초기화 로그/에러 확인
docker compose stop           # 중지 (데이터 유지)
docker compose down           # 컨테이너 삭제 (데이터 유지)
docker compose down -v        # 컨테이너 + 데이터 삭제  ← DB 초기화
```

## 스키마가 바뀌었을 때
`db/init/*.sql` 은 **데이터 볼륨이 비어 있을 때 한 번만** 실행됩니다.
git pull 로 스키마 변경을 받았다면 아래로 DB를 새로 만드세요. (로컬 데이터는 삭제됩니다)
```bash
docker compose down -v && docker compose up -d
```

## 더미 데이터 넣기 / 되돌리기
더미 데이터는 `db/seed/dev_seed.sql` 에 있습니다. (컨테이너 안에서는 `/seed`)
스키마와 달리 **자동 실행되지 않으며**, 아래 명령을 실행하면 모든 테이블을 비우고 더미 데이터로 다시 채웁니다.
(내가 직접 넣어 둔 테스트 데이터도 함께 지워집니다. DB를 초기화(`down -v`)할 필요는 없습니다.)
```bash
docker compose exec -T db sh -c 'mysql -u$MYSQL_USER -p$MYSQL_PASSWORD crowdfunding < /seed/dev_seed.sql'
```
