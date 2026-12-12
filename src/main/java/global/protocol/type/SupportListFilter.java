package global.protocol.type;

/**
 * 후원 내역 조회 필터 (MySupportListRequest.filter).
 * 네트워크로는 name() 문자열로 보내고, 받는 쪽에서 SupportListFilter.valueOf(문자열)로 복원한다.
 *
 * 서버는 이 값에 따라 WHERE 조건을 붙였다 뗐다 하는 동적 쿼리를 만든다.
 */
public enum SupportListFilter {
    ALL,
    ONGOING,
    CLOSED
}
