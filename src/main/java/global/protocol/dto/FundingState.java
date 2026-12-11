package funding.global.protocol.dto;

/**
 * 펀딩 상태. 네트워크로는 name() 문자열("ONGOING" 등)로 전송하고,
 * 받는 쪽에서 FundingState.valueOf(문자열)로 복원한다.
 *
 * 화면 표기 예시
 *   ONGOING -> "진행"
 *   SUCCESS -> "마감(성공)"
 *   FAILED  -> "마감(실패)"
 *
 * 주의: 프로젝트 상세보기 등 다른 담당자의 DTO에서도 같은 값을 쓸 가능성이 높으므로,
 * 팀에서 합의되면 이 enum 하나를 공용으로 사용한다.
 */
public enum FundingState {
    ONGOING,
    SUCCESS,
    FAILED;

    public boolean isClosed() {
        return this != ONGOING;
    }
}
