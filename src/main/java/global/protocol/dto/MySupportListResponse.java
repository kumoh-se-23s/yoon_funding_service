package funding.global.protocol.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * [응답] 후원 내역 조회 성공
 * command: MY_SUPPORT_LIST   방향: 서버 -> 클라이언트
 *
 * 내역이 없으면 items는 빈 목록이다 (실패가 아니다). 정렬은 신청일 최신순.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MySupportListResponse {
    /** 후원 내역 (SupportItem 목록) */
    private List<SupportItem> items = new ArrayList<>();
}
